package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import java.time.Clock;
import java.time.ZoneOffset;
import org.springframework.dao.DataAccessResourceFailureException;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.DotGopCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.HangChoCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.IpTrongDot;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.common.email.EmailSender;

/** Nội dung thư gộp cảnh báo IP (spec 0041, AC-8, AC-9). */
@ExtendWith(OutputCaptureExtension.class)
class EmailGopCanhBaoIpTest {

	private static final Instant MO = Instant.parse("2026-12-09T01:00:00Z");

	private static final Instant HET = MO.plus(Duration.ofMinutes(5));

	private static final Instant MOC = MO.plus(Duration.ofMinutes(20));

	// AC-8, AC-9: mức sắp chặn, hai dòng IP với link riêng, giờ theo múi giờ
	@Test
	void sapChanCoTieuDeDongIpVaLink() {
		EmailGui thu = mau("https://chungcu.vn").dung(suKien(MucCanhBaoIp.SAP_CHAN, 2), "a@chungcu.test");

		assertThat(thu.nguoiNhan()).isEqualTo("a@chungcu.test");
		assertThat(thu.tieuDe()).isEqualTo("Cảnh báo: thêm 2 IP sắp bị chặn");
		assertThat(thu.chuThuong()).contains(
				"Từ 08:00 09/12/2026 tới 08:05 09/12/2026, có thêm 2 IP chạm mức sắp bị chặn.",
				"Các IP này được gộp vào một thư để hộp thư của bạn không bị dồn.",
				"• 198.51.100.1 (Đăng nhập sai, 15/%d lần, bộ đếm tự về 0 lúc 08:20 09/12/2026)"
					.formatted(GioiHanTheoLoai.nguong(LoaiChanIp.DANG_NHAP)),
				"https://chungcu.vn/chan-ip?che-do=dang-dem&q=198.51.100.1",
				"https://chungcu.vn/chan-ip?che-do=dang-dem&q=198.51.100.2",
				"bạn có thể xóa bộ đếm trên trang IP bị chặn", "Bạn nhận thư này vì đang bật cảnh báo IP sắp bị chặn.");
		assertThat(thu.html())
			.contains("<ul>", "<li><a href=\"https://chungcu.vn/chan-ip?che-do=dang-dem&amp;q=198.51.100.1\">")
			.contains("<p>Từ 08:00 09/12/2026");
	}

	// AC-8, AC-9: mức đã chặn dùng dòng "bị chặn tới" và link /chan-ip?q=
	@Test
	void daChanCoDongBiChanToi() {
		EmailGui thu = mau("https://chungcu.vn").dung(suKien(MucCanhBaoIp.DA_CHAN, 1), "a@chungcu.test");

		assertThat(thu.tieuDe()).isEqualTo("Cảnh báo: thêm 1 IP đã bị chặn");
		assertThat(thu.chuThuong()).contains("có thêm 1 IP bị chặn.",
				"• 198.51.100.1 (Quên mật khẩu, bị chặn tới 08:20 09/12/2026)",
				"https://chungcu.vn/chan-ip?q=198.51.100.1", "bạn có thể gỡ chặn sớm trên trang IP bị chặn",
				"cảnh báo IP đã bị chặn");
	}

	// AC-8, AC-9: hơn 20 IP thì cắt còn 20 dòng, thêm dòng "và n IP khác" có link cả danh
	// sách
	@Test
	void hon20IpThiCatVaCoLinkCaDanhSach() {
		EmailGui thu = mau("https://chungcu.vn").dung(suKien(MucCanhBaoIp.SAP_CHAN, 23), "a@chungcu.test");

		assertThat(thu.tieuDe()).isEqualTo("Cảnh báo: thêm 23 IP sắp bị chặn");
		assertThat(thu.chuThuong().lines().filter((dong) -> dong.startsWith("• "))).hasSize(20);
		assertThat(thu.chuThuong()).contains("... và 3 IP khác", "https://chungcu.vn/chan-ip?che-do=dang-dem\n")
			.contains("• 198.51.100.20 (")
			.doesNotContain("198.51.100.21 (");
	}

	// AC-9: app.public-url rỗng thì bỏ mọi link nhưng vẫn có thư
	@Test
	void publicUrlRongThiBoLink() {
		EmailGui thu = mau("").dung(suKien(MucCanhBaoIp.SAP_CHAN, 23), "a@chungcu.test");

		assertThat(thu.chuThuong()).doesNotContain("http").contains("• 198.51.100.1 (", "... và 3 IP khác");
		assertThat(thu.html()).doesNotContain("href=\"http");
	}

	// AC-8: mọi giá trị chèn vào HTML đều được escape
	@Test
	void htmlEscapeKhoaIp() {
		DotGopCanhBaoIpDaXep suKien = new DotGopCanhBaoIpDaXep("DGIP00000001", MucCanhBaoIp.SAP_CHAN, MO, HET,
				List.of(new IpTrongDot(LoaiChanIp.DANG_NHAP, "<b>1.2.3.4", 15, MOC)), List.of("a@chungcu.test"));

		EmailGui thu = mau("").dung(suKien, "a@chungcu.test");

		assertThat(thu.html()).doesNotContain("<b>1.2.3.4").contains("&lt;b&gt;1.2.3.4");
	}

	// AC-10: một người hỏng không chặn người còn lại; log không có địa chỉ
	@Test
	void guiHongKhongChanNguoiConLai(CapturedOutput output) {
		EmailSender sender = mock(EmailSender.class);
		doThrow(new IllegalStateException("smtp a@chungcu.test")).when(sender)
			.gui(org.mockito.ArgumentMatchers.argThat((g) -> g != null && g.nguoiNhan().equals("a@chungcu.test")));

		listener(sender, Runnable::run).khiGop(suKienHaiNguoi());

		verify(sender, times(2)).gui(any());
		assertThat(output.getAll())
			.contains("Gửi thư gộp cảnh báo IP thất bại: maDot=DGIP00000001, loi=java.lang.IllegalStateException",
					"Đã gửi thư gộp cảnh báo IP: maDot=DGIP00000001")
			.doesNotContain("a@chungcu.test", "b@chungcu.test");
	}

	// AC-10: hàng đợi đầy thì log ERROR, không gửi lại
	@Test
	void hangDoiDayThiLogErrorKhongGuiLai(CapturedOutput output) {
		EmailSender sender = mock(EmailSender.class);

		listener(sender, (viec) -> {
			throw new TaskRejectedException("đầy");
		}).khiGop(suKienHaiNguoi());

		verifyNoInteractions(sender);
		assertThat(output.getAll()).contains("Gửi thư gộp cảnh báo IP thất bại: maDot=DGIP00000001");
	}

	// AC-11: lỗi trong dongDot bị job bắt, chỉ log tên lớp lỗi
	@Test
	void jobBatLoiDongDot(CapturedOutput output) {
		GopCanhBaoIpGhi ghi = mock(GopCanhBaoIpGhi.class);
		doThrow(new DataAccessResourceFailureException("mất kết nối")).when(ghi).dongDot(any());

		new GopCanhBaoIpJob(ghi, Clock.fixed(MO, ZoneOffset.UTC)).chay();

		assertThat(output.getAll())
			.contains(
					"Đóng đợt gộp cảnh báo IP thất bại: loi=org.springframework.dao.DataAccessResourceFailureException")
			.doesNotContain("mất kết nối");
	}

	// AC-8: đúng 20 IP thì hiển thị đủ 20 dòng và không có dòng "và n IP khác"
	@Test
	void dung20IpThiKhongCoDongConLai() {
		EmailGui thu = mau("https://chungcu.vn").dung(suKien(MucCanhBaoIp.SAP_CHAN, 20), "a@chungcu.test");

		assertThat(thu.tieuDe()).isEqualTo("Cảnh báo: thêm 20 IP sắp bị chặn");
		assertThat(thu.chuThuong().lines().filter((dong) -> dong.startsWith("• "))).hasSize(20);
		assertThat(thu.chuThuong()).doesNotContain("... và ");
		assertThat(thu.html()).doesNotContain("... và ");
	}

	// AC-8, AC-9: IPv6 /64 được hiển thị gọn và URL encode đúng trong link
	@Test
	void ipv6DuocHienThiVaEncodeDungTrongLink() {
		DotGopCanhBaoIpDaXep suKien = new DotGopCanhBaoIpDaXep("DGIP00000001", MucCanhBaoIp.SAP_CHAN, MO, HET,
				List.of(new IpTrongDot(LoaiChanIp.DANG_NHAP, "2001:db8:0:0:0:0:0:0/64", 15, MOC)),
				List.of("a@chungcu.test"));

		EmailGui thu = mau("https://chungcu.vn").dung(suKien, "a@chungcu.test");

		assertThat(thu.chuThuong()).contains("• 2001:db8::/64 (Đăng nhập sai,",
				"https://chungcu.vn/chan-ip?che-do=dang-dem&q=2001%3Adb8%3A0%3A0%3A0%3A0%3A0%3A0%2F64");
	}

	// AC-12: lỗi khi dọn đợt gộp được cô lập, không ảnh hưởng các bước dọn trước đó
	@Test
	void cleanupJobCoLapLoiKhiDonDot(CapturedOutput output) {
		CanhBaoIpRepository canhBaoRepo = mock(CanhBaoIpRepository.class);
		HangChoCanhBaoIpRepository hangChoRepo = mock(HangChoCanhBaoIpRepository.class);
		DotGopCanhBaoIpRepository dotRepo = mock(DotGopCanhBaoIpRepository.class);
		when(dotRepo.xoaTruoc(any())).thenThrow(new DataAccessResourceFailureException("lỗi db"));

		new CanhBaoIpCleanupJob(canhBaoRepo, hangChoRepo, dotRepo, Clock.fixed(MO, ZoneOffset.UTC)).chay();

		verify(canhBaoRepo).xoaTruoc(any());
		verify(hangChoRepo).xoaTomTatTruoc(any());
		verify(hangChoRepo).xoaChoTruoc(any());
		assertThat(output.getAll())
			.contains("Dọn đợt gộp cảnh báo IP thất bại: org.springframework.dao.DataAccessResourceFailureException");
	}

	private static DotGopCanhBaoIpDaXep suKienHaiNguoi() {
		DotGopCanhBaoIpDaXep mot = suKien(MucCanhBaoIp.SAP_CHAN, 1);
		return new DotGopCanhBaoIpDaXep(mot.maDot(), mot.muc(), mot.moLuc(), mot.hetLuc(), mot.ip(),
				List.of("a@chungcu.test", "b@chungcu.test"));
	}

	private static EmailCanhBaoIpListener listener(EmailSender sender, TaskExecutor executor) {
		AppProperties properties = properties("https://chungcu.vn");
		ChanThuCanhBaoIp chanThu = new ChanThuCanhBaoIp(properties);
		return new EmailCanhBaoIpListener(sender, new EmailCanhBaoIp(properties, chanThu),
				new EmailCanhBaoIpDaChan(properties, chanThu), new EmailTomTatCanhBaoIp(properties, chanThu),
				new EmailGopCanhBaoIp(properties, chanThu), executor);
	}

	private static DotGopCanhBaoIpDaXep suKien(MucCanhBaoIp muc, int soIp) {
		List<IpTrongDot> ip = new ArrayList<>();
		for (int i = 1; i <= soIp; i++) {
			boolean sapChan = muc == MucCanhBaoIp.SAP_CHAN;
			ip.add(new IpTrongDot(sapChan ? LoaiChanIp.DANG_NHAP : LoaiChanIp.QUEN_MAT_KHAU, "198.51.100." + i,
					sapChan ? 15 : null, MOC));
		}
		return new DotGopCanhBaoIpDaXep("DGIP00000001", muc, MO, HET, ip, List.of("a@chungcu.test"));
	}

	private static EmailGopCanhBaoIp mau(String publicUrl) {
		AppProperties properties = properties(publicUrl);
		return new EmailGopCanhBaoIp(properties, new ChanThuCanhBaoIp(properties));
	}

	private static AppProperties properties(String publicUrl) {
		return new AppProperties(ZoneId.of("Asia/Ho_Chi_Minh"),
				new AppProperties.Security("k".repeat(32), Duration.ofMinutes(15), Duration.ofDays(7), 4, true,
						Duration.ofDays(30), Duration.ofSeconds(30), Duration.ofDays(30), "0 0 3 * * *",
						Duration.ofMinutes(30)),
				publicUrl, new AppProperties.Mail("x@chungcu.vn"), new AppProperties.Tep("tep", "-"), null);
	}

}
