package vn.edu.hust.chungcu.bieuphi;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.bieuphi.service.TraCuuBieuPhiService;

/**
 * Số câu SQL của danh mục và lịch sử không đổi khi số phiên bản tăng gấp đôi (spec 0023,
 * AC-3, AC-4). Đếm lượt gọi {@code JdbcClient.sql} ngay ở service, không qua tầng xác
 * thực.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@ActiveProfiles({ "dev", "seed", "test" })
class BieuPhiSoCauSqlIntegrationTest {

	private static final PhamViTruyCap KE_TOAN = new PhamViTruyCap("ND-THU", Set.of(VaiTro.KE_TOAN), List.of(),
			List.of());

	@Autowired
	TraCuuBieuPhiService traCuu;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@MockitoSpyBean
	JdbcClient jdbcClient;

	@BeforeEach
	void setUp() {
		this.clock.set(Instant.parse("2040-06-15T03:00:00Z"));
		don();
	}

	@AfterEach
	void tearDown() {
		don();
		this.clock.reset();
	}

	private void don() {
		this.jdbc.update("DELETE FROM bac_gia_bieu_phi WHERE ma_bieu_phi IN "
				+ "(SELECT ma_bieu_phi FROM bieu_phi_dich_vu WHERE ngay_hieu_luc >= DATE '2038-01-01')");
		this.jdbc.update("DELETE FROM bieu_phi_dich_vu WHERE ngay_hieu_luc >= DATE '2038-01-01'");
	}

	private void them(String loai, String phuongTien, String donVi, String donGia, String ngay) {
		String ma = this.jdbc.queryForObject("""
				INSERT INTO bieu_phi_dich_vu (ma_ke_toan_cau_hinh, ten_bieu_phi, loai_dich_vu, loai_phuong_tien,
				    don_gia_dinh_muc, don_vi_tinh, ngay_hieu_luc)
				VALUES ((SELECT ma_nv FROM ke_toan LIMIT 1), 'Thử', ?, ?, CAST(? AS numeric), ?, CAST(? AS date))
				RETURNING ma_bieu_phi""", String.class, loai, phuongTien, donGia, donVi, ngay);
		if (donGia == null) {
			this.jdbc.update("INSERT INTO bac_gia_bieu_phi VALUES (?, 1, 50, 1900), (?, 2, NULL, 2300)", ma, ma);
		}
	}

	private long demCauSql(Runnable viec) {
		Mockito.clearInvocations(this.jdbcClient);
		viec.run();
		return Mockito.mockingDetails(this.jdbcClient)
			.getInvocations()
			.stream()
			.filter(i -> i.getMethod().getName().equals("sql"))
			.count();
	}

	private void themBoPhienBan(int nam) {
		them("Điện", null, "kWh", null, nam + "-06-01");
		for (int i = 0; i < 5; i++) {
			them("Gửi xe", "Xe máy", "xe", "1000", "%d-%02d-01".formatted(nam, 7 + i));
			them("Phí quản lý", null, "m²", "1000", "%d-%02d-01".formatted(nam + 1, 7 + i));
		}
	}

	@Test
	void danhMucDocDungBaCauKhongDoiTheoSoPhienBan() {
		themBoPhienBan(2040);
		long truoc = demCauSql(() -> this.traCuu.danhMuc(KE_TOAN));
		them("Nước", null, "m³", null, "2040-06-01");
		for (int i = 0; i < 5; i++) {
			them("Gửi xe", "Ô tô", "xe", "1000", "2042-%02d-01".formatted(i + 1));
			them("Điện", null, "kWh", null, "2043-%02d-01".formatted(i + 1));
		}
		long sau = demCauSql(() -> this.traCuu.danhMuc(KE_TOAN));
		assertThat(truoc).isEqualTo(3);
		assertThat(sau).isEqualTo(truoc);
	}

	@Test
	void lichSuKhongDoiSoCauTheoSoPhienBan() {
		themBoPhienBan(2040);
		long truoc = demCauSql(() -> this.traCuu.lichSu(KE_TOAN, null, "1", "50"));
		themBoPhienBan(2044);
		long sau = demCauSql(() -> this.traCuu.lichSu(KE_TOAN, null, "1", "50"));
		assertThat(truoc).isEqualTo(5);
		assertThat(sau).isEqualTo(truoc);
	}

}
