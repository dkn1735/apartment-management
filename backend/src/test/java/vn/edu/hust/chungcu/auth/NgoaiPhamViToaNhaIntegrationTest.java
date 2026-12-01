package vn.edu.hust.chungcu.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;

/**
 * Dữ liệu tòa B thật (seed) nằm ngoài phạm vi của nhân viên tòa A ở bốn phân hệ (spec
 * 0022, AC-3): đọc trả 404 {@code NOT_FOUND}, danh sách không có dòng của tòa B; BQT và
 * Kế toán thấy cả hai tòa.
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class NgoaiPhamViToaNhaIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	AuthApi auth;

	String bqlA;

	String kyThuatA;

	String bqt;

	String keToan;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.auth = new AuthApi(this.mockMvc);
		this.bqlA = this.auth.accessToken("0900000002");
		this.kyThuatA = this.auth.accessToken("0900000003");
		this.bqt = this.auth.accessToken("0900000006");
		this.keToan = this.auth.accessToken("0900000004");
	}

	ResultActions goi(String token, String duongDan) throws Exception {
		return this.mockMvc.perform(get(duongDan).cookie(new Cookie("access_token", token)));
	}

	@Test
	void canHo() throws Exception {
		goi(this.bqlA, "/api/v1/buildings/B").andExpect(status().isNotFound())
			.andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
		goi(this.bqlA, "/api/v1/apartments/B-0101").andExpect(status().isNotFound());
		goi(this.bqlA, "/api/v1/apartments?maToaNha=B").andExpect(status().isNotFound());
		goi(this.bqlA, "/api/v1/apartments?size=100")
			.andExpect(jsonPath("$.data.items[?(@.maCanHo =~ /B-.*/)]").isEmpty());
		goi(this.bqt, "/api/v1/buildings/B").andExpect(status().isOk());
		goi(this.keToan, "/api/v1/apartments/B-0101").andExpect(status().isOk());
	}

	@Test
	void cuTru() throws Exception {
		goi(this.bqlA, "/api/v1/apartments/B-0101/residents").andExpect(status().isNotFound());
		goi(this.bqlA, "/api/v1/residency-records?size=100")
			.andExpect(jsonPath("$.data.items[?(@.maCanHo == 'B-0101')]").isEmpty());
		goi(this.auth.accessToken("0900000011"), "/api/v1/apartments/B-0101/residents").andExpect(status().isOk());
	}

	@Test
	void phuongTien() throws Exception {
		goi(this.bqlA, "/api/v1/apartments/B-0101/vehicles").andExpect(status().isNotFound());
		goi(this.bqt, "/api/v1/apartments/B-0101/vehicles").andExpect(status().isOk());
	}

	@Test
	void chiSo() throws Exception {
		String maDongHo = this.jdbc
			.queryForObject("SELECT ma_dong_ho FROM dong_ho_tieu_thu WHERE so_seri = 'SEED-DH-B01'", String.class);
		goi(this.kyThuatA, "/api/v1/meters/" + maDongHo + "/readings/previous").andExpect(status().isNotFound());
		goi(this.bqlA, "/api/v1/apartments/B-0101/meters").andExpect(status().isNotFound());
		goi(this.auth.accessToken("0900000011"), "/api/v1/apartments/B-0101/meters").andExpect(status().isOk());
		String kyTruoc = "/api/v1/meter-readings/batch/summary";
		goi(this.keToan, kyTruoc).andExpect(status().isOk());
		goi(this.keToan, kyTruoc + "?maToaNha=B").andExpect(status().isOk());
		goi(this.keToan, kyTruoc + "?maToaNha=A").andExpect(status().isOk());
	}

}
