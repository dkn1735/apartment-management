package vn.edu.hust.chungcu.hotro.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;

/**
 * Dựng nội dung email phiếu hỗ trợ mới: múi giờ, link, thoát HTML và không lộ mô tả (spec
 * 0038, AC-4).
 */
class EmailPhieuHoTroTest {

	private static final Instant THOI_GIAN = Instant.parse("2026-11-16T01:30:00Z");

	// AC-4
	@Test
	void dungEmailCoLinkGioVietNamVaThoatHtml() {
		AppProperties props = new AppProperties(ZoneId.of("Asia/Ho_Chi_Minh"), null, "https://chungcu.example", null,
				null, null);
		EmailPhieuHoTro mau = new EmailPhieuHoTro(props);
		PhieuHoTroDaGui suKien = new PhieuHoTroDaGui("TK00000012", "A-0101", "Kỹ thuật", "<script>Hỏng đèn</script>",
				THOI_GIAN, List.of("bql@chungcu.test"));

		EmailGui email = mau.dung(suKien, "bql@chungcu.test");

		assertThat(email.nguoiNhan()).isEqualTo("bql@chungcu.test");
		assertThat(email.tieuDe()).isEqualTo("Phiếu hỗ trợ mới TK00000012: <script>Hỏng đèn</script>");
		assertThat(email.chuThuong()).contains("TK00000012", "A-0101", "Kỹ thuật", "08:30 16/11/2026",
				"https://chungcu.example/phieu-ho-tro/TK00000012");
		assertThat(email.html()).contains("https://chungcu.example/phieu-ho-tro/TK00000012")
			.contains("&lt;script&gt;Hỏng đ&egrave;n&lt;/script&gt;")
			.doesNotContain("<script>");
	}

	// AC-4: khi publicUrl rỗng thì vẫn dựng email nhưng bỏ link
	@Test
	void boQuaLinkKhiPublicUrlRong() {
		AppProperties props = new AppProperties(ZoneId.of("Asia/Ho_Chi_Minh"), null, "  ", null, null, null);
		EmailPhieuHoTro mau = new EmailPhieuHoTro(props);
		PhieuHoTroDaGui suKien = new PhieuHoTroDaGui("TK00000012", "A-0101", "Dịch vụ", "Cần hỗ trợ", THOI_GIAN,
				List.of("bql@chungcu.test"));

		EmailGui email = mau.dung(suKien, "bql@chungcu.test");

		assertThat(email.chuThuong()).doesNotContain("/phieu-ho-tro/");
		assertThat(email.html()).doesNotContain("/phieu-ho-tro/");
	}

}
