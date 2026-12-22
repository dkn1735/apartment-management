package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;

/**
 * Danh sách tòa cho ô lọc Tòa của Admin trên {@code /tai-khoan} (spec 0043, AC-1, AC-2).
 * Test nào thêm hoặc xóa dữ liệu thì tự rollback, để không lệch các test khác dùng chung
 * database seed.
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class LuaChonToaNhaIntegrationTest {

	static final JsonMapper JSON = JsonMapper.builder().build();

	static final String DUONG_DAN = "/api/v1/accounts/building-options";

	static final String KE_TOAN = "0900000004";

	static final String BAO_VE = "0900000005";

	static final String BQT = "0900000006";

	static final String CU_DAN = "0900000007";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	AuthApi auth;

	@BeforeEach
	void setUp() {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.auth = new AuthApi(this.mockMvc);
	}

	ResultActions goi(String token) throws Exception {
		return this.mockMvc.perform(get(DUONG_DAN).cookie(new Cookie("access_token", token)));
	}

	List<String> ma(String token) throws Exception {
		MvcResult r = goi(token).andExpect(status().isOk()).andReturn();
		List<String> ma = new ArrayList<>();
		JSON.readTree(r.getResponse().getContentAsString())
			.get("data")
			.forEach((t) -> ma.add(t.get("maToaNha").asString()));
		return ma;
	}

	void themToa(String ma, String ten) {
		this.jdbc.update(
				"INSERT INTO toa_nha (ma_toa_nha, ten_toa_nha, so_tang, dia_chi_khu_vuc) VALUES (?, ?, 1, 'K')", ma,
				ten);
	}

	/** Tài khoản mới có vai trò Quản trị viên, đăng nhập được. */
	TaiKhoanThu.TaiKhoan adminMoi() {
		TaiKhoanThu.TaiKhoan tk = new TaiKhoanThu(this.jdbc).tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
		this.jdbc.update("INSERT INTO quan_tri_vien (ma_nguoi_dung) VALUES (?)", tk.maNguoiDung());
		return tk;
	}

	// AC-1: mọi tòa, đúng thứ tự tên tiếng Việt chứ không theo mã hay byte
	@Test
	@Transactional
	void adminNhanMoiToaTheoThuTuTenTiengViet() throws Exception {
		themToa("ZZ1", "Tòa Ánh Dương");
		themToa("AA1", "Tòa Bình Minh");
		themToa("MM1", "Tòa Ân Thử");
		String admin = this.auth.accessToken(TaiKhoanApi.ADMIN);

		goi(admin).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy danh sách tòa thành công"))
			.andExpect(jsonPath("$.data[0].maToaNha").isString())
			.andExpect(jsonPath("$.data[0].tenToaNha").isString());

		List<String> ketQua = ma(admin);
		List<String> moiToa = this.jdbc.queryForList("SELECT ma_toa_nha FROM toa_nha ORDER BY ten_toa_nha, ma_toa_nha",
				String.class);
		assertThat(ketQua).isEqualTo(moiToa);
		// Tiếng Việt: A (kể cả Á) trước Â, rồi tới B. Theo byte UTF-8 thì "Bình" lại đứng
		// đầu
		assertThat(ketQua.stream().filter(List.of("ZZ1", "AA1", "MM1")::contains).toList()).containsExactly("ZZ1",
				"MM1", "AA1");
	}

	// AC-1: chưa có tòa nào thì trả mảng rỗng. TRUNCATE trong transaction, rollback ở
	// cuối test
	@Test
	@Transactional
	void chuaCoToaNaoThiTraMangRong() throws Exception {
		String admin = this.auth.accessToken(TaiKhoanApi.ADMIN);
		this.jdbc.execute("TRUNCATE toa_nha CASCADE");

		goi(admin).andExpect(status().isOk()).andExpect(jsonPath("$.data").isArray());
		assertThat(ma(admin)).isEmpty();
	}

	// AC-2: chỉ Quản trị viên; vai trò khác 403, chưa đăng nhập 401
	@Test
	void vaiTroKhacBiTuChoiChuaDangNhapLa401() throws Exception {
		for (String so : List.of(TaiKhoanApi.BQL, TaiKhoanApi.KY_THUAT, KE_TOAN, BAO_VE, BQT, CU_DAN)) {
			goi(this.auth.accessToken(so)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
		}
		this.mockMvc.perform(get(DUONG_DAN))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
	}

	// AC-2: có Quản trị viên kèm Ban quản lý vẫn gọi được và thấy mọi tòa
	@Test
	@Transactional
	void adminKiemBqlGoiDuoc() throws Exception {
		TaiKhoanThu.TaiKhoan tk = adminMoi();
		this.jdbc.update(
				"INSERT INTO nhan_vien_bql (ma_nguoi_dung, chuc_vu, bo_phan) VALUES (?, 'Nhân viên', 'Vận hành')",
				tk.maNguoiDung());

		assertThat(ma(this.auth.accessToken(tk.soDienThoai()))).isEqualTo(this.jdbc
			.queryForList("SELECT ma_toa_nha FROM toa_nha ORDER BY ten_toa_nha, ma_toa_nha", String.class));
	}

	// AC-2: Admin đang bị buộc đổi mật khẩu bị chặn như các endpoint tài khoản khác
	@Test
	@Transactional
	void adminPhaiDoiMatKhauBiChan() throws Exception {
		TaiKhoanThu.TaiKhoan tk = adminMoi();
		this.jdbc.update("UPDATE nguoi_dung_he_thong SET phai_doi_mat_khau = true WHERE ma_nguoi_dung = ?",
				tk.maNguoiDung());

		goi(this.auth.accessToken(tk.soDienThoai())).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.errorCode").value("AUTH_PASSWORD_CHANGE_REQUIRED"));
	}

}
