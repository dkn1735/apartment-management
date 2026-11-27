package vn.edu.hust.chungcu.chiso;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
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
