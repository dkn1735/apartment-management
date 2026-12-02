package vn.edu.hust.chungcu.thongbaophi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.common.email.EmailSender;

/**
 * Sau khi khởi động lại, thư còn chờ trong bảng hàng đợi vẫn được gửi chỉ bằng job lưới
 * an toàn, không cần sự kiện (spec 0026, AC-11). Dùng thông báo đã phát hành của dữ liệu
 * mẫu và cư dân {@code 0900000006} của căn A-0101.
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({ "dev", "seed", "test" })
class GuiThuBaoPhiJobIntegrationTest {

	@MockitoBean
	EmailSender sender;

	@Autowired
	GuiThuBaoPhiJob job;

	@Autowired
	JdbcTemplate jdbc;

	@AfterEach
	void don() {
		this.jdbc.update("DELETE FROM thu_bao_phi");
	}

	@Test
	void jobGuiThuConChoSauKhoiDongLai() throws Exception {
		String tbp = this.jdbc.queryForObject(
				"SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE ma_can_ho = 'A-0101' AND ky_tinh_phi = '2026-04'",
				String.class);
		String cuDan = this.jdbc.queryForObject("""
				SELECT c.ma_cu_dan FROM cu_dan c JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung
				WHERE n.so_dien_thoai = '0900000006'""", String.class);
		this.jdbc.update("""
				INSERT INTO thu_bao_phi (ma_thong_bao_phi, ma_cu_dan, lan_gui, trang_thai, tao_luc)
				VALUES (?, ?, 1, 'Chờ gửi', now())""", tbp, cuDan);

		this.job.chay();

		ArgumentCaptor<EmailGui> email = ArgumentCaptor.forClass(EmailGui.class);
		verify(this.sender, timeout(10_000)).gui(email.capture());
		assertThat(email.getValue().tieuDe()).isEqualTo("Thông báo phí kỳ 04/2026 căn hộ A-0101");
		long han = System.currentTimeMillis() + 10_000;
		while (System.currentTimeMillis() < han && this.jdbc
			.queryForObject("SELECT count(*) FROM thu_bao_phi WHERE trang_thai = 'Chờ gửi'", Long.class) > 0) {
			Thread.sleep(50);
		}
		assertThat(this.jdbc.queryForObject("SELECT trang_thai FROM thu_bao_phi WHERE ma_thong_bao_phi = ?",
				String.class, tbp))
			.isEqualTo("Đã gửi");
		verify(this.sender, org.mockito.Mockito.times(1)).gui(any());
	}

}
