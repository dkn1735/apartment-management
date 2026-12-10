package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessResourceFailureException;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.common.email.EmailSender;

/**
 * Phần không cần database của cảnh báo IP (spec 0035): lọc trước, cô lập lỗi, nội dung
 * email, gửi hỏng.
 */
@ExtendWith(OutputCaptureExtension.class)
class CanhBaoIpServiceTest {

	private static final Instant NOW = Instant.parse("2026-11-16T01:00:00Z");

	private static final String IP = "203.0.113.7";

	private final CanhBaoIpGhi ghi = mock(CanhBaoIpGhi.class);

	private final CanhBaoIpService service = new CanhBaoIpService(this.ghi);

	// AC-1, AC-10: không mở transaction khi không cần
	@Test
	void khongDuDieuKienThiKhongGhi() {
		this.service.xet(LoaiChanIp.DANG_NHAP, IP, thuong(14, true), NOW);
		this.service.xet(LoaiChanIp.QUEN_MAT_KHAU, IP, thuong(7, true), NOW);
		this.service.xet(LoaiChanIp.DANG_NHAP, IP, thuong(16, false), NOW);
		this.service.xet(LoaiChanIp.DANG_NHAP, KhoaIp.KHONG_RO, thuong(15, true), NOW);
		this.service.xet(LoaiChanIp.DANG_NHAP, IP, new LuotIp(new LuotThu.LuotCuoi(NOW), null, 15, true), NOW);
		verifyNoInteractions(this.ghi);
	}

	// AC-9: lỗi của bước ghi không ra khỏi service
	@Test
	void loiKhiGhiChiLog(CapturedOutput output) {
		doThrow(new DataAccessResourceFailureException("bí mật")).when(this.ghi).xepGui(any(), any(), any());
		assertThatCode(() -> this.service.xet(LoaiChanIp.DANG_NHAP, IP, thuong(15, true), NOW))
			.doesNotThrowAnyException();
		verify(this.ghi).xepGui(LoaiChanIp.DANG_NHAP, IP, NOW);
		assertThat(output.getAll()).contains("Xét cảnh báo IP sắp bị chặn thất bại: loai=DANG_NHAP, khoaIp=" + IP)
			.doesNotContain("bí mật");
	}

	// AC-7: IPv6 hiện cả dải, link mã hóa khóa gốc, không có public-url thì bỏ link
	@Test
	void emailIpv6VaKhongCoPublicUrl() {
		CanhBaoIpDaXep suKien = suKien("2001:db8:0:0:0:0:0:0/64", List.of("a@chungcu.test"));
		EmailGui coLink = mau("https://chungcu.vn").dung(suKien, "a@chungcu.test");
		assertThat(coLink.tieuDe()).isEqualTo("Cảnh báo: IP 2001:db8::/64 sắp bị chặn đăng nhập");
		assertThat(coLink.chuThuong()).contains("2001:db8::/64 (cả dải /64)",
				"https://chungcu.vn/chan-ip?che-do=dang-dem&q=2001%3Adb8%3A0%3A0%3A0%3A0%3A0%3A0%2F64");

		EmailGui khongLink = mau("").dung(suKien, "a@chungcu.test");
		assertThat(khongLink.chuThuong()).doesNotContain("chan-ip");
		assertThat(khongLink.html()).doesNotContain("href");
	}

	// AC-8: một người nhận hỏng không chặn người còn lại; log không có địa chỉ
	@Test
	void motNguoiNhanHongThiNguoiSauVanNhan(CapturedOutput output) {
		List<String> daGui = new ArrayList<>();
		EmailSender sender = (email) -> {
			if (email.nguoiNhan().startsWith("hong")) {
				throw new IllegalStateException("550 hong@chungcu.test");
			}
			daGui.add(email.nguoiNhan());
		};
		new EmailCanhBaoIpListener(sender, mau("https://chungcu.vn"), Runnable::run)
			.khiXep(suKien(IP, List.of("hong@chungcu.test", "tot@chungcu.test")));
		assertThat(daGui).containsExactly("tot@chungcu.test");
		assertThat(output.getAll()).contains("Gửi cảnh báo IP sắp bị chặn thất bại")
			.doesNotContain("hong@chungcu.test");
	}

	// AC-8: hàng đợi đầy chỉ log
	@Test
	void hangDoiDayThiLog(CapturedOutput output) {
		new EmailCanhBaoIpListener((email) -> {
		}, mau("https://chungcu.vn"), (task) -> {
			throw new TaskRejectedException("đầy");
		}).khiXep(suKien(IP, List.of("a@chungcu.test")));
		assertThat(output.getAll()).contains("ERROR", "loai=DANG_NHAP, khoaIp=" + IP);
	}

	private static LuotIp thuong(int soLan, boolean chuaCanhBao) {
		return new LuotIp(new LuotThu.LuotThuong(), null, soLan, chuaCanhBao);
	}

	private static CanhBaoIpDaXep suKien(String khoaIp, List<String> nguoiNhan) {
		return new CanhBaoIpDaXep(LoaiChanIp.DANG_NHAP, khoaIp, 15, 20, NOW, nguoiNhan);
	}

	private static EmailCanhBaoIp mau(String publicUrl) {
		return new EmailCanhBaoIp(new AppProperties(ZoneId.of("Asia/Ho_Chi_Minh"),
				new AppProperties.Security("k".repeat(32), Duration.ofMinutes(15), Duration.ofDays(7), 4, true,
						Duration.ofDays(30), Duration.ofSeconds(30), Duration.ofDays(30), "0 0 3 * * *",
						Duration.ofMinutes(30)),
				publicUrl, new AppProperties.Mail("x@chungcu.vn"), new AppProperties.Tep("tep", "-"), null));
	}

}
