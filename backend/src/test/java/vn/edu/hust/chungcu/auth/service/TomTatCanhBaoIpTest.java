package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessResourceFailureException;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.HangChoCanhBaoIpRepository.DongCho;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.common.email.EmailSender;

/** Unit test của phần thư tóm tắt cảnh báo IP vượt trần (spec 0037). */
@ExtendWith(OutputCaptureExtension.class)
class TomTatCanhBaoIpTest {

	private static final Instant CUOI = Instant.parse("2026-12-09T01:00:00Z");

	// AC-7: đếm theo loại, tổng, min và max thời gian, thứ tự tiêu biểu, số IP khác
	@Test
	void phanTomTatSapXepVaDem() {
		List<DongCho> dong = new ArrayList<>();
		dong.add(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, "198.51.100.1", 3,
				CUOI.minus(Duration.ofMinutes(9))));
		dong.add(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.QUEN_MAT_KHAU, "198.51.100.1", 3, CUOI));
		dong.add(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, "198.51.100.2", 3, CUOI));
		dong.add(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, "198.51.100.3", 9,
				CUOI.minus(Duration.ofMinutes(1))));
		dong.add(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, "198.51.100.4", 1, CUOI));
		dong.add(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.QUEN_MAT_KHAU, "198.51.100.5", 1, CUOI));
		dong.add(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, "198.51.100.6", 1, CUOI));
		dong.add(dong(MucCanhBaoIp.DA_CHAN, LoaiChanIp.DANG_NHAP, "192.0.2.9", 2, CUOI));

		PhanTomTatIp phan = PhanTomTatIp.tu(MucCanhBaoIp.SAP_CHAN, dong);

		assertThat(phan.soIpDangNhap()).isEqualTo(5);
		assertThat(phan.soIpQuenMatKhau()).isEqualTo(2);
		assertThat(phan.tongLanBo()).isEqualTo(21);
		assertThat(phan.tu()).isEqualTo(CUOI.minus(Duration.ofMinutes(9)));
		assertThat(phan.den()).isEqualTo(CUOI);
		// so_lan_bo giảm dần, rồi bo_cuoi_luc giảm dần, rồi khóa IP tăng dần, rồi loại
		// tăng dần
		assertThat(phan.tieuBieu()).extracting((ip) -> ip.khoaIp() + "/" + ip.loai())
			.containsExactly("198.51.100.3/DANG_NHAP", "198.51.100.1/QUEN_MAT_KHAU", "198.51.100.2/DANG_NHAP",
					"198.51.100.1/DANG_NHAP", "198.51.100.4/DANG_NHAP");
		assertThat(phan.soIpKhac()).isEqualTo(2);
		assertThat(PhanTomTatIp.tu(MucCanhBaoIp.DA_CHAN, dong).soIpKhac()).isZero();
	}

	@Test
	void khongCoDongCuaMucThiKhongCoPhan() {
		assertThat(PhanTomTatIp.tu(MucCanhBaoIp.DA_CHAN,
				List.of(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, "198.51.100.1", 1, CUOI))))
			.isNull();
	}

	// AC-8: app.public-url rỗng thì bỏ mọi link và vẫn có thư; giá trị chèn vào HTML được
	// escape
	@Test
	void publicUrlRongBoLinkVaHtmlDuocEscape() {
		PhanTomTatIp phan = PhanTomTatIp.tu(MucCanhBaoIp.SAP_CHAN,
				List.of(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, "<b>1.2.3.4", 2, CUOI)));
		AppProperties properties = properties("");
		EmailGui thu = new EmailTomTatCanhBaoIp(properties, new ChanThuCanhBaoIp(properties)).dung(
				new TomTatCanhBaoIpDaXep("TTIP00000001", phan, null,
						List.of(new ThuTomTat("a@chungcu.test", true, false))),
				new ThuTomTat("a@chungcu.test", true, false));

		assertThat(thu.tieuDe()).isEqualTo("Cảnh báo: đang bị dò từ nhiều IP (1 IP chưa được báo)");
		assertThat(thu.chuThuong()).doesNotContain("http").contains("Lúc 08:00 09/12/2026");
		assertThat(thu.html()).doesNotContain("href", "<b>1.2.3.4").contains("&lt;b&gt;1.2.3.4");
	}

	// AC-8: chân thư theo tập mức
	@Test
	void chanThuTheoTapMuc() {
		ChanThuCanhBaoIp chanThu = new ChanThuCanhBaoIp(properties("https://chungcu.vn"));
		assertThat(chanThu.chuThuongTomTat(Set.of(MucCanhBaoIp.SAP_CHAN, MucCanhBaoIp.DA_CHAN)))
			.contains("Bạn nhận thư này vì đang bật thư tóm tắt khi cảnh báo vượt trần, cảnh báo IP sắp bị chặn "
					+ "và cảnh báo IP đã bị chặn.", "https://chungcu.vn/ho-so#ho-so-canh-bao-ip");
		assertThat(chanThu.chuThuongTomTat(Set.of(MucCanhBaoIp.SAP_CHAN)))
			.contains("Bạn nhận thư này vì đang bật thư tóm tắt khi cảnh báo vượt trần và cảnh báo IP sắp bị chặn.");
		assertThat(chanThu.chuThuongTomTat(Set.of(MucCanhBaoIp.DA_CHAN)))
			.contains("Bạn nhận thư này vì đang bật thư tóm tắt khi cảnh báo vượt trần và cảnh báo IP đã bị chặn.");
		assertThat(chanThu.htmlTomTat(Set.of(MucCanhBaoIp.DA_CHAN))).contains("thư tóm tắt", "<a href=");
		// thư từng IP giữ nguyên từng chữ (AC-8, AC-13)
		assertThat(chanThu.chuThuong(MucCanhBaoIp.SAP_CHAN))
			.isEqualTo("\nBạn nhận thư này vì đang bật cảnh báo IP sắp bị chặn."
					+ " Đổi tùy chọn tại trang Hồ sơ: https://chungcu.vn/ho-so#ho-so-canh-bao-ip\n");
		assertThat(chanThu.html(MucCanhBaoIp.SAP_CHAN)).isEqualTo(
				"<p style=\"font-size: 12px; color: #6b7280;\">Bạn nhận thư này vì đang bật cảnh báo IP sắp bị chặn."
						+ " Đổi tùy chọn tại trang Hồ sơ: <a href=\"https://chungcu.vn/ho-so#ho-so-canh-bao-ip\">"
						+ "https://chungcu.vn/ho-so#ho-so-canh-bao-ip</a></p>\n");
		assertThat(chanThu.html(MucCanhBaoIp.DA_CHAN)).contains("đang bật cảnh báo IP đã bị chặn.");
		assertThat(new ChanThuCanhBaoIp(properties("")).chuThuongTomTat(Set.of(MucCanhBaoIp.DA_CHAN)))
			.doesNotContain("http");
	}

	// AC-9: một người hỏng không chặn người còn lại; log không có địa chỉ
	@Test
	void guiHongKhongChanNguoiConLai(CapturedOutput output) {
		EmailSender sender = mock(EmailSender.class);
		doThrow(new IllegalStateException("smtp a@chungcu.test")).when(sender)
			.gui(org.mockito.ArgumentMatchers.argThat((g) -> g != null && g.nguoiNhan().equals("a@chungcu.test")));
		EmailCanhBaoIpListener listener = listener(sender, Runnable::run);

		listener.khiTomTat(suKien());

		verify(sender, org.mockito.Mockito.times(2)).gui(any());
		assertThat(output.getAll())
			.contains(
					"Gửi tóm tắt cảnh báo IP thất bại: maTomTat=TTIP00000001, " + "loi=java.lang.IllegalStateException",
					"Đã gửi tóm tắt cảnh báo IP: maTomTat=TTIP00000001")
			.doesNotContain("a@chungcu.test", "b@chungcu.test");
	}

	@Test
	void hangDoiDayThiLogErrorKhongGuiLai(CapturedOutput output) {
		EmailSender sender = mock(EmailSender.class);
		listener(sender, (viec) -> {
			throw new TaskRejectedException("đầy");
		}).khiTomTat(suKien());

		org.mockito.Mockito.verifyNoInteractions(sender);
		assertThat(output.getAll()).contains("Gửi tóm tắt cảnh báo IP thất bại: maTomTat=TTIP00000001");
	}

	// AC-10: lỗi trong tomTat bị job bắt, chỉ log tên lớp lỗi
	@Test
	void jobBatLoiTomTat(CapturedOutput output) {
		TomTatCanhBaoIpGhi ghi = mock(TomTatCanhBaoIpGhi.class);
		doThrow(new DataAccessResourceFailureException("mật khẩu db")).when(ghi).tomTat(any());

		new TomTatCanhBaoIpJob(ghi, Clock.fixed(CUOI.plusMillis(30), ZoneOffset.UTC)).chay();

		verify(ghi).tomTat(CUOI);
		assertThat(output.getAll())
			.contains("Tóm tắt cảnh báo IP thất bại: loi=org.springframework.dao.DataAccessResourceFailureException")
			.doesNotContain("mật khẩu db");
	}

	private static TomTatCanhBaoIpDaXep suKien() {
		PhanTomTatIp phan = PhanTomTatIp.tu(MucCanhBaoIp.SAP_CHAN,
				List.of(dong(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, "198.51.100.1", 2, CUOI)));
		List<ThuTomTat> thu = List.of(new ThuTomTat("a@chungcu.test", true, false),
				new ThuTomTat("b@chungcu.test", true, false));
		return new TomTatCanhBaoIpDaXep("TTIP00000001", phan, null, thu);
	}

	private static EmailCanhBaoIpListener listener(EmailSender sender, TaskExecutor executor) {
		AppProperties properties = properties("https://chungcu.vn");
		ChanThuCanhBaoIp chanThu = new ChanThuCanhBaoIp(properties);
		return new EmailCanhBaoIpListener(sender, new EmailCanhBaoIp(properties, chanThu),
				new EmailCanhBaoIpDaChan(properties, chanThu), new EmailTomTatCanhBaoIp(properties, chanThu),
				new EmailGopCanhBaoIp(properties, chanThu), executor);
	}

	private static DongCho dong(MucCanhBaoIp muc, LoaiChanIp loai, String khoaIp, int soLan, Instant cuoi) {
		return new DongCho(muc, loai, khoaIp, soLan, cuoi, cuoi);
	}

	private static AppProperties properties(String publicUrl) {
		return new AppProperties(ZoneId.of("Asia/Ho_Chi_Minh"),
				new AppProperties.Security("k".repeat(32), Duration.ofMinutes(15), Duration.ofDays(7), 4, true,
						Duration.ofDays(30), Duration.ofSeconds(30), Duration.ofDays(30), "0 0 3 * * *",
						Duration.ofMinutes(30)),
				publicUrl, new AppProperties.Mail("x@chungcu.vn"), new AppProperties.Tep("tep", "-"), null);
	}

}
