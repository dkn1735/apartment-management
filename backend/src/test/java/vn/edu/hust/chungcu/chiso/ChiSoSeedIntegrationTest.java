package vn.edu.hust.chungcu.chiso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;

/**
 * Dữ liệu mẫu đồng hồ (spec 0017, AC-16). Dùng giờ thật vì seed ghi kỳ theo tháng lúc
 * chạy.
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class ChiSoSeedIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	// Spec 0018, AC-13
	@Test
	void seedCoBanGhiGiamVaBaThangLichSu() {
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM bang_ghi_chi_so g JOIN dong_ho_tieu_thu d ON d.ma_dong_ho = g.ma_dong_ho
				WHERE d.so_seri = 'SEED-DH-002' AND g.trang_thai_ghi = 'Chờ xác minh ngoại lệ'
				    AND g.chi_so_hien_tai < g.chi_so_ky_truoc""", Integer.class)).isEqualTo(1);
		List<Map<String, Object>> lichSu = this.jdbc.queryForList("""
				SELECT g.chi_so_ky_truoc, g.chi_so_hien_tai, d.chi_so_ban_dau,
				    g.ky_ghi_chi_so < to_char(now() AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM') AS ky_cu
				FROM bang_ghi_chi_so g JOIN dong_ho_tieu_thu d ON d.ma_dong_ho = g.ma_dong_ho
				WHERE d.so_seri = 'SEED-DH-004' AND g.trang_thai_ghi = 'Đã ghi nhận' ORDER BY g.ky_ghi_chi_so""");
		assertThat(lichSu).hasSize(3).allMatch(d -> Boolean.TRUE.equals(d.get("ky_cu")));
		assertThat(lichSu.get(0).get("chi_so_ky_truoc")).isEqualTo(lichSu.get(0).get("chi_so_ban_dau"));
		assertThat(lichSu.get(1).get("chi_so_ky_truoc")).isEqualTo(lichSu.get(0).get("chi_so_hien_tai"));
		assertThat(lichSu.get(2).get("chi_so_ky_truoc")).isEqualTo(lichSu.get(1).get("chi_so_hien_tai"));
	}

	// Spec 0019, AC-13
	@Test
	void seedCoLoaiSuCoVaHaiBanGhiCho() {
		assertThat(banGhiSeed("SEED-DH-003")).containsEntry("loai_su_co", "Đồng hồ hỏng");
		assertThat(banGhiSeed("SEED-DH-007")).containsEntry("trang_thai_ghi", "Chờ xác minh ngoại lệ")
			.containsEntry("chi_so_ky_truoc", new BigDecimal("5000.00"))
			.containsEntry("chi_so_hien_tai", new BigDecimal("40.00"))
			.containsEntry("ky_cu", true);
		assertThat(banGhiSeed("SEED-DH-008")).containsEntry("loai_su_co", "Đứt niêm phong")
			.containsEntry("chi_so_ky_truoc", new BigDecimal("900.00"))
			.containsEntry("chi_so_hien_tai", new BigDecimal("960.00"))
			.containsEntry("ky_cu", false);
	}

	/**
	 * Kịch bản demo: mọi đồng hồ căn hộ đang dùng có bản ghi tháng liền trước để tính
	 * phí, chỉ A-0201 chờ BQL xác minh, và bản ghi tháng này của SEED-DH-001 nối tiếp số
	 * đó.
	 */
	@Test
	void seedDuChiSoThangTruocChoKichBanDemo() {
		List<Map<String, Object>> thangTruoc = this.jdbc.queryForList("""
				SELECT d.so_seri, g.trang_thai_ghi
				FROM dong_ho_tieu_thu d LEFT JOIN bang_ghi_chi_so g ON g.ma_dong_ho = d.ma_dong_ho
				    AND g.ky_ghi_chi_so = to_char(now() AT TIME ZONE 'Asia/Ho_Chi_Minh' - interval '1 month', 'YYYY-MM')
				WHERE d.so_seri LIKE 'SEED-DH-%' AND d.ma_can_ho IS NOT NULL AND d.trang_thai_dong_ho = 'Đang hoạt động'
				ORDER BY d.so_seri""");
		assertThat(thangTruoc).extracting((d) -> d.get("so_seri") + " " + d.get("trang_thai_ghi"))
			.containsExactlyInAnyOrder("SEED-DH-001 Đã ghi nhận", "SEED-DH-002 Đã ghi nhận",
					"SEED-DH-003 Chờ xác minh ngoại lệ", "SEED-DH-004 Đã ghi nhận", "SEED-DH-009 Đã ghi nhận",
					"SEED-DH-B01 Đã ghi nhận");
		assertThat(banGhiSeed("SEED-DH-001")).containsEntry("ky_cu", false)
			.containsEntry("chi_so_ky_truoc", new BigDecimal("1380.00"))
			.containsEntry("chi_so_hien_tai", new BigDecimal("1505.00"));
	}

	private Map<String, Object> banGhiSeed(String soSeri) {
		return this.jdbc.queryForMap("""
				SELECT g.trang_thai_ghi, g.loai_su_co, g.chi_so_ky_truoc, g.chi_so_hien_tai,
				    g.ky_ghi_chi_so < to_char(now() AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM') AS ky_cu
				FROM bang_ghi_chi_so g JOIN dong_ho_tieu_thu d ON d.ma_dong_ho = g.ma_dong_ho
				WHERE d.so_seri = ? ORDER BY g.ky_ghi_chi_so DESC LIMIT 1""", soSeri);
	}

	@Test
	void seedDuBonTinhTrangVaCapDaThay() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		Cookie bql = new Cookie("access_token", new AuthApi(this.mockMvc).accessToken("0900000002"));
		this.mockMvc.perform(get("/api/v1/meters?maToaNha=A").cookie(bql))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(7))
			.andExpect(jsonPath("$.data.items[*].tinhTrangKy")
				.value(hasItems("Chưa ghi", "Đã ghi", "Chờ xác minh", "Không ghi được")));
		this.mockMvc.perform(get("/api/v1/meters?maToaNha=A&noiLap=KHU_VUC").cookie(bql))
			.andExpect(jsonPath("$.data.totalItems").value(2));
		this.mockMvc.perform(get("/api/v1/apartments/A-0301/meters").cookie(bql))
			.andExpect(jsonPath("$.data.dangDung[*].soSeri").value(contains("SEED-DH-009")))
			.andExpect(jsonPath("$.data.daNgung[*].soSeri").value(contains("SEED-DH-005")));
		this.mockMvc.perform(get("/api/v1/apartments/A-0103/meters").cookie(bql))
			.andExpect(jsonPath("$.data.daNgung[0].chiSoCuoi").doesNotExist());
	}

}
