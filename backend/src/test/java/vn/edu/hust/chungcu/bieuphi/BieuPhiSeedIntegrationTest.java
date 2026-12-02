package vn.edu.hust.chungcu.bieuphi;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.bieuphi.dto.BangGiaThang;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.bieuphi.service.BieuPhiApDungService;

/** Dữ liệu mẫu biểu phí (spec 0023, AC-12); không so nhãn trạng thái với giờ thật. */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({ "dev", "seed", "test" })
class BieuPhiSeedIntegrationTest {

	@Autowired
	BieuPhiApDungService apDung;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	DataSource dataSource;

	@Test
	void giaThang2026CoDuBayKhoanVoiGiaMau() {
		BangGiaThang gia = this.apDung.choThang(YearMonth.of(2026, 6));
		assertThat(gia.giaTheoKhoan()).containsOnlyKeys(KhoanBieuPhi.values());
		assertThat(gia.giaTheoKhoan().get(KhoanBieuPhi.PHI_QUAN_LY).donGia()).isEqualTo(8000L);
		assertThat(gia.giaTheoKhoan().get(KhoanBieuPhi.GUI_XE_O_TO).donGia()).isEqualTo(1_200_000L);
		assertThat(gia.giaTheoKhoan().get(KhoanBieuPhi.GUI_XE_MAY).donGia()).isEqualTo(100_000L);
		assertThat(gia.giaTheoKhoan().get(KhoanBieuPhi.GUI_XE_MAY_DIEN).donGia()).isEqualTo(100_000L);
		assertThat(gia.giaTheoKhoan().get(KhoanBieuPhi.GUI_XE_DAP).donGia()).isZero();
		assertThat(gia.giaTheoKhoan().get(KhoanBieuPhi.DIEN).bacGia()).extracting("denMuc", "donGia")
			.containsExactly(org.assertj.core.groups.Tuple.tuple(50, 1900L),
					org.assertj.core.groups.Tuple.tuple(100, 2000L), org.assertj.core.groups.Tuple.tuple(200, 2300L),
					org.assertj.core.groups.Tuple.tuple(300, 2900L), org.assertj.core.groups.Tuple.tuple(400, 3250L),
					org.assertj.core.groups.Tuple.tuple(null, 3350L));
		assertThat(gia.giaTheoKhoan().get(KhoanBieuPhi.NUOC).bacGia()).extracting("tuMuc", "denMuc", "donGia")
			.containsExactly(org.assertj.core.groups.Tuple.tuple(0L, 10, 9000L),
					org.assertj.core.groups.Tuple.tuple(10L, 20, 11000L),
					org.assertj.core.groups.Tuple.tuple(20L, 30, 17000L),
					org.assertj.core.groups.Tuple.tuple(30L, null, 29000L));
	}

	@Test
	void giaThang2027DoiPhiQuanLyVaBanHuyKhongTinhVao() {
		BangGiaThang t1 = this.apDung.choThang(YearMonth.of(2027, 1));
		assertThat(t1.giaTheoKhoan().get(KhoanBieuPhi.PHI_QUAN_LY).donGia()).isEqualTo(9000L);
		// Bản gửi xe máy 120.000 từ 2027-02 đã hủy nên không áp dụng
		assertThat(this.apDung.choThang(YearMonth.of(2027, 3)).giaTheoKhoan().get(KhoanBieuPhi.GUI_XE_MAY).donGia())
			.isEqualTo(100_000L);
		assertThat(this.apDung.choThang(YearMonth.of(2025, 12)).giaTheoKhoan()).isEmpty();
	}

	@Test
	void coDungMotDongDaHuyDuBaCotHuyVaThoiDiemCoDinh() {
		List<Map<String, Object>> huy = this.jdbc.queryForList("""
				SELECT ly_do_huy, huy_luc, ma_ke_toan_huy, ma_ke_toan_cau_hinh, can_cu FROM bieu_phi_dich_vu
				WHERE trang_thai_hieu_luc = 'Đã hủy' AND ngay_hieu_luc < DATE '2038-01-01'""");
		assertThat(huy).hasSize(1);
		assertThat(huy.get(0).get("ly_do_huy")).isEqualTo("Nhập nhầm tháng (dữ liệu mẫu)");
		assertThat(huy.get(0).get("ma_ke_toan_huy")).isEqualTo(huy.get(0).get("ma_ke_toan_cau_hinh"));
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM bieu_phi_dich_vu WHERE can_cu <> 'Dữ liệu mẫu'
				AND ngay_hieu_luc < DATE '2038-01-01'""", Integer.class)).isZero();
		assertThat(this.jdbc.queryForObject("""
				SELECT array_agg(DISTINCT ban_hanh_luc ORDER BY ban_hanh_luc)::text FROM bieu_phi_dich_vu
				WHERE ngay_hieu_luc < DATE '2038-01-01'""", String.class)).isNotNull();
		assertThat(this.jdbc.queryForList("""
				SELECT DISTINCT ban_hanh_luc FROM bieu_phi_dich_vu WHERE ngay_hieu_luc < DATE '2038-01-01'
				ORDER BY ban_hanh_luc""", java.sql.Timestamp.class)).extracting(t -> t.toInstant())
			.containsExactly(Instant.parse("2025-12-20T02:00:00Z"), Instant.parse("2026-11-20T02:00:00Z"));
		assertThat(this.jdbc
			.queryForObject("SELECT huy_luc FROM bieu_phi_dich_vu WHERE trang_thai_hieu_luc = 'Đã hủy'"
					+ " AND ngay_hieu_luc < DATE '2038-01-01'", java.sql.Timestamp.class)
			.toInstant()).isEqualTo(Instant.parse("2026-11-25T03:00:00Z"));
	}

	@Test
	@Transactional
	void chayLaiSeedKhongThemDongHayBac() throws SQLException {
		int dong = this.jdbc.queryForObject("SELECT count(*) FROM bieu_phi_dich_vu", Integer.class);
		int bac = this.jdbc.queryForObject("SELECT count(*) FROM bac_gia_bieu_phi", Integer.class);
		Connection connection = DataSourceUtils.getConnection(this.dataSource);
		try {
			ScriptUtils.executeSqlScript(connection, new EncodedResource(
					new ClassPathResource("db/seed/R__seed_08_bieu_phi.sql"), StandardCharsets.UTF_8));
		}
		finally {
			DataSourceUtils.releaseConnection(connection, this.dataSource);
		}
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM bieu_phi_dich_vu", Integer.class)).isEqualTo(dong);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM bac_gia_bieu_phi", Integer.class)).isEqualTo(bac);
		assertThat(dong).isEqualTo(9);
		assertThat(bac).isEqualTo(10);
	}

}
