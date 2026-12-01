package vn.edu.hust.chungcu.canho;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/** BQL tạo tòa thì được tự gán vào tòa đó (spec 0022, AC-10). */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class TaoToaNhaPhanCongIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	AuthApi auth;

	NhatKyDb nhatKy;

	@BeforeEach
	void setUp() {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.auth = new AuthApi(this.mockMvc);
		this.nhatKy = new NhatKyDb(this.jdbc);
	}

	@AfterEach
	void tearDown() {
		ToaNhaApi.donDep(this.jdbc);
	}

	@Test
	void nguoiTaoThayToaMoiConNhanVienKhacThiKhong() throws Exception {
		String bql = this.auth.accessToken(ToaNhaApi.BQL);
		String kyThuat = this.auth.accessToken(ToaNhaApi.KY_THUAT);
		String ma = ToaNhaApi.maMoi();
		MvcResult result = this.mockMvc.perform(ToaNhaApi.themToa(bql, ToaNhaApi.toaMoi(ma, 2)))
			.andExpect(status().isCreated())
			.andReturn();

		this.mockMvc.perform(ToaNhaApi.chiTiet(bql, ma)).andExpect(status().isOk());
		this.mockMvc.perform(ToaNhaApi.chiTiet(kyThuat, ma)).andExpect(status().isNotFound());
		this.mockMvc.perform(ToaNhaApi.chiTiet(this.auth.accessToken(ToaNhaApi.BQT), ma)).andExpect(status().isOk());

		String maNguoiTao = this.jdbc.queryForObject(
				"SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?", String.class, ToaNhaApi.BQL);
		assertThat(this.jdbc.queryForList("SELECT ma_nguoi_dung FROM phan_cong_toa_nha WHERE ma_toa_nha = ?",
				String.class, ma))
			.containsExactly(maNguoiTao);

		List<Map<String, Object>> dong = this.nhatKy.theoRequest(result.getResponse().getHeader("X-Request-Id"))
			.stream()
			.filter((d) -> "AUTH_PHAN_CONG_TOA_NHA".equals(d.get("loai_thao_tac")))
			.toList();
		assertThat(dong).hasSize(1);
		assertThat(dong.get(0).get("ma_nguoi_dung")).isEqualTo(maNguoiTao);
		assertThat(dong.get(0).get("doi_tuong_tac_dong")).isEqualTo("NguoiDungHeThong:" + maNguoiTao);
		assertThat(NhatKyDb.chiTiet(dong.get(0)).toString())
			.isEqualTo("{\"go\":[],\"them\":[\"" + ma + "\"],\"nguon\":\"TAO_TOA_NHA\"}");
	}

	@Test
	void taoToaThatBaiKhongDeLaiPhanCong() throws Exception {
		String bql = this.auth.accessToken(ToaNhaApi.BQL);
		this.mockMvc.perform(ToaNhaApi.themToa(bql, ToaNhaApi.body("A", "Tòa khác", 2, "Khu")))
			.andExpect(status().isConflict());
		this.mockMvc.perform(ToaNhaApi.themToa(bql, ToaNhaApi.body("", "Tòa khác", 2, "Khu")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM phan_cong_toa_nha p JOIN nguoi_dung_he_thong n USING (ma_nguoi_dung) WHERE n.so_dien_thoai = ?",
				Integer.class, ToaNhaApi.BQL))
			.isEqualTo(1);
	}

}
