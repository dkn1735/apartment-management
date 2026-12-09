package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;

/**
 * Cờ {@code app.proxy.tin-x-forwarded-for} bật: IP của phiên, nhật ký và khóa IP là phần
 * tử phải nhất của {@code X-Forwarded-For} (spec 0030, AC-13, AC-14).
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest(properties = "app.proxy.tin-x-forwarded-for=true")
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class IpNguoiGoiBatIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	@BeforeEach
	void setUp() {
		KhoaTamTestSupport.datLai(this.jdbc);
	}

	@Test
	void dungIpTuProxy() throws Exception {
		TaiKhoanThu.TaiKhoan tk = new TaiKhoanThu(this.jdbc).tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
		this.mockMvc.perform(AuthApi.loginRequest(tk.soDienThoai(), "SaiMatKhau1").with((r) -> {
			r.setRemoteAddr("172.18.0.5");
			r.addHeader("X-Forwarded-For", "9.9.9.9, 203.0.113.7");
			return r;
		})).andExpect(status().isUnauthorized());
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM dang_nhap_sai_ip WHERE khoa_ip = '203.0.113.7'",
				Integer.class))
			.isEqualTo(1);
		assertThat(this.jdbc.queryForObject("""
				SELECT dia_chi_ip FROM nhat_ky_he_thong WHERE ma_nguoi_dung = ? ORDER BY ma_log DESC LIMIT 1""",
				String.class, tk.maNguoiDung()))
			.isEqualTo("203.0.113.7");
	}

}
