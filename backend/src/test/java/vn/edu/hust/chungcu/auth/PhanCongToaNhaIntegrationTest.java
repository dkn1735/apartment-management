package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * Gán tòa phụ trách, hiệu lực phạm vi, gỡ vai trò và danh sách nhân viên của tòa (spec
 * 0022, AC-1, AC-4 đến AC-9, AC-11, AC-12).
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class PhanCongToaNhaIntegrationTest {

	static final JsonMapper JSON = JsonMapper.builder().build();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	AuthApi auth;

	NhatKyDb nhatKy;

	String admin;

	List<String> taiKhoanThu = new ArrayList<>();

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.auth = new AuthApi(this.mockMvc);
		this.nhatKy = new NhatKyDb(this.jdbc);
		this.admin = this.auth.accessToken(TaiKhoanApi.ADMIN);
	}

	@AfterEach
	void donDep() {
		// Tài khoản thử có nhật ký và phiên, nên chỉ gỡ phân công để không lệch bảng xếp
		// hạng của test khác
		this.taiKhoanThu.forEach((ma) -> this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_nguoi_dung = ?", ma));
	}

	/**
	 * Admin tạo tài khoản có các vai trò cho trước, cho đăng nhập được; trả mã và token.
	 */
	record TaiKhoanThuMoi(String ma, String so, String token) {
	}

	TaiKhoanThuMoi tao(Map<String, Object>... vaiTro) throws Exception {
		String so = TaiKhoanApi.soMoi();
		MvcResult r = this.mockMvc.perform(TaiKhoanApi.tao(this.admin,
				TaiKhoanApi.body("Nhân Viên Thử", so, "pc" + so + "@chungcu.test", new ArrayList<>(List.of(vaiTro)))))
			.andExpect(status().isCreated())
			.andReturn();
		String ma = JSON.readTree(r.getResponse().getContentAsString())
			.get("data")
			.get("taiKhoan")
			.get("maNguoiDung")
			.asString();
		this.taiKhoanThu.add(ma);
		this.jdbc.update(
				"UPDATE nguoi_dung_he_thong SET mat_khau_hash = ?, phai_doi_mat_khau = false WHERE ma_nguoi_dung = ?",
				this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED), ma);
		return new TaiKhoanThuMoi(ma, so, this.auth.accessToken(so));
	}

	static Map<String, Object> kyThuat() {
		return TaiKhoanApi.vaiTro("KY_THUAT", "chuyenMonKyThuat", "Điện");
	}

	static Map<String, Object> bql() {
		return TaiKhoanApi.vaiTro("BAN_QUAN_LY", "chucVu", "Nhân viên", "boPhan", "Vận hành");
	}

	static Map<String, Object> baoVe() {
		return TaiKhoanApi.vaiTro("BAO_VE", "viTriTruc", "Cổng");
	}

	static Map<String, Object> keToan() {
		return TaiKhoanApi.vaiTro("KE_TOAN", "phamViPhuTrach", "Toàn khu");
	}

	ResultActions xem(String token, String ma) throws Exception {
		return this.mockMvc
			.perform(get("/api/v1/accounts/" + ma + "/buildings").cookie(new Cookie("access_token", token)));
	}

	ResultActions gan(String token, String ma, String body) throws Exception {
		MockHttpServletRequestBuilder r = put("/api/v1/accounts/" + ma + "/buildings")
			.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token))
			.contentType(MediaType.APPLICATION_JSON)
			.content(body);
		return this.mockMvc.perform(r);
	}

	ResultActions goiToa(String token, String duongDan) throws Exception {
		return this.mockMvc.perform(get(duongDan).cookie(new Cookie("access_token", token)));
	}

	List<String> maToaTrongDanhMuc(String token) throws Exception {
		MvcResult r = goiToa(token, "/api/v1/buildings?size=100").andExpect(status().isOk()).andReturn();
		List<String> ma = new ArrayList<>();
		JSON.readTree(r.getResponse().getContentAsString())
			.get("data")
			.get("items")
			.forEach((it) -> ma.add(it.get("maToaNha").asString()));
		return ma;
	}

	// AC-4, AC-5, AC-12: mọi endpoint phân công đều yêu cầu đăng nhập
	@Test
	void khongDangNhapBiTuChoiTrenCaBaEndpoint() throws Exception {
		List<MockHttpServletRequestBuilder> requests = List.of(get("/api/v1/accounts/ND00000003/buildings"),
				put("/api/v1/accounts/ND00000003/buildings").header("X-Requested-With", "XMLHttpRequest")
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"maToaNha\":[]}"),
				get("/api/v1/buildings/A/staff"));

		for (MockHttpServletRequestBuilder request : requests) {
			this.mockMvc.perform(request)
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
		}
	}

	// AC-1, AC-2, AC-4, AC-5: gán có hiệu lực từ request kế tiếp, không cần đăng nhập lại
	@Test
	void ganVaGoCoHieuLucNgayKhongCanDangNhapLai() throws Exception {
		TaiKhoanThuMoi kt = tao(kyThuat());
		// AC-2: chưa gán thì không thấy tòa nào, mọi API theo tòa là 404
		assertThat(maToaTrongDanhMuc(kt.token())).isEmpty();
		goiToa(kt.token(), "/api/v1/buildings/A").andExpect(status().isNotFound());

		xem(this.admin, kt.ma()).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy danh sách tòa phụ trách thành công"))
			.andExpect(jsonPath("$.data.apDung").value(true))
			.andExpect(jsonPath("$.data.toaNha[0].maToaNha").value("A"))
			.andExpect(jsonPath("$.data.toaNha[0].duocGan").value(false))
			.andExpect(jsonPath("$.data.toaNha[0].ganLuc").doesNotExist());

		// Chuẩn hóa: cắt khoảng trắng, đổi chữ hoa, bỏ trùng
		gan(this.admin, kt.ma(), "{\"maToaNha\":[\" a \",\"B\",\"b\"]}").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Cập nhật tòa phụ trách thành công"))
			.andExpect(jsonPath("$.data.toaNha[?(@.maToaNha=='A')].duocGan").value(true))
			.andExpect(jsonPath("$.data.toaNha[?(@.maToaNha=='B')].duocGan").value(true));
		assertThat(maToaTrongDanhMuc(kt.token())).containsExactlyInAnyOrder("A", "B");
		goiToa(kt.token(), "/api/v1/buildings/B").andExpect(status().isOk());

		gan(this.admin, kt.ma(), "{\"maToaNha\":[\"A\"]}").andExpect(status().isOk());
		goiToa(kt.token(), "/api/v1/buildings/B").andExpect(status().isNotFound());
		assertThat(maToaTrongDanhMuc(kt.token())).containsExactly("A");

		gan(this.admin, kt.ma(), "{\"maToaNha\":[]}").andExpect(status().isOk());
		assertThat(maToaTrongDanhMuc(kt.token())).isEmpty();
	}

	// AC-5: dòng giữ lại thì giữ nguyên gan_luc
	@Test
	void dongGiuLaiGiuNguyenGanLuc() throws Exception {
		TaiKhoanThuMoi bv = tao(baoVe());
		gan(this.admin, bv.ma(), "{\"maToaNha\":[\"A\"]}").andExpect(status().isOk());
		Object truoc = this.jdbc.queryForObject(
				"SELECT gan_luc FROM phan_cong_toa_nha WHERE ma_nguoi_dung = ? AND ma_toa_nha = 'A'", Object.class,
				bv.ma());
		gan(this.admin, bv.ma(), "{\"maToaNha\":[\"A\",\"B\"]}").andExpect(status().isOk());
		Object sau = this.jdbc.queryForObject(
				"SELECT gan_luc FROM phan_cong_toa_nha WHERE ma_nguoi_dung = ? AND ma_toa_nha = 'A'", Object.class,
				bv.ma());
		assertThat(sau).isEqualTo(truoc);
	}

	// AC-4, AC-7: apDung false với tài khoản không có vai trò theo tòa
	@Test
	void taiKhoanKhongCoVaiTroTheoToaApDungFalse() throws Exception {
		TaiKhoanThuMoi kt = tao(keToan());
		xem(this.admin, kt.ma()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.apDung").value(false))
			.andExpect(jsonPath("$.data.toaNha[?(@.duocGan==true)]").isEmpty());
		gan(this.admin, kt.ma(), "{\"maToaNha\":[\"A\"]}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("AUTH_ROLE_NOT_BUILDING_SCOPED"))
			.andExpect(jsonPath("$.message")
				.value("Chỉ gán tòa cho tài khoản có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ."));
		gan(this.admin, kt.ma(), "{\"maToaNha\":[]}").andExpect(status().isOk());
	}

	// AC-4, AC-6: tài khoản đích không tồn tại, và quyền
	@Test
	void taiKhoanKhongTonTaiVaPhanQuyen() throws Exception {
		for (String ma : List.of("abc", "ND99999999")) {
			xem(this.admin, ma).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản"));
			gan(this.admin, ma, "{\"maToaNha\":[]}").andExpect(status().isNotFound());
		}
		String bql = this.auth.accessToken(TaiKhoanApi.BQL);
		String ma = TaiKhoanApi.maTheoSo(this.jdbc, TaiKhoanApi.KY_THUAT);
		xem(bql, ma).andExpect(status().isForbidden());
		gan(bql, ma, "{\"maToaNha\":[]}").andExpect(status().isForbidden());
	}

	// AC-6: thứ tự kiểm và câu lỗi
	@Test
	void kiemHinhDangBodyTruocCacBuocSau() throws Exception {
		TaiKhoanThuMoi kt = tao(kyThuat());
		String[][] ca = { { "{}", "Vui lòng gửi danh sách tòa nhà" },
				{ "{\"maToaNha\":null}", "Vui lòng gửi danh sách tòa nhà" },
				{ "{\"maToaNha\":\"A\"}", "Vui lòng gửi danh sách tòa nhà" },
				{ "{\"maToaNha\":[\"A\",\"  \"]}", "Mã tòa nhà không hợp lệ" },
				{ "{\"maToaNha\":[\"A\",1]}", "Mã tòa nhà không hợp lệ" },
				{ "{\"maToaNha\":[\"A\",null]}", "Mã tòa nhà không hợp lệ" } };
		for (String[] c : ca) {
			gan(this.admin, kt.ma(), c[0]).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"))
				.andExpect(jsonPath("$.errors.length()").value(1))
				.andExpect(jsonPath("$.errors[0].field").value("maToaNha"))
				.andExpect(jsonPath("$.errors[0].message").value(c[1]));
		}
		// Hình dạng body được kiểm trước cả bước 404 của tài khoản
		gan(this.admin, "ND99999999", "{}").andExpect(status().isBadRequest());
		// Body không phải đối tượng JSON
		gan(this.admin, kt.ma(), "[]").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));

		StringBuilder nhieu = new StringBuilder("{\"maToaNha\":[");
		for (int i = 0; i < 101; i++) {
			nhieu.append(i == 0 ? "" : ",").append("\"X").append(i).append('"');
		}
		gan(this.admin, kt.ma(), nhieu.append("]}").toString()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Tối đa 100 tòa nhà"));
	}

	// AC-6: tòa không tồn tại, sau bước vai trò
	@Test
	void toaKhongTonTaiBaoMaDaChuanHoa() throws Exception {
		TaiKhoanThuMoi kt = tao(kyThuat());
		gan(this.admin, kt.ma(), "{\"maToaNha\":[\"zz\",\"A\",\"a-b\",\"" + "q".repeat(30) + "\"]}")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(
					jsonPath("$.errors[0].message").value("Không tìm thấy tòa nhà: A-B, " + "Q".repeat(20) + ", ZZ"));
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM phan_cong_toa_nha WHERE ma_nguoi_dung = ?",
				Integer.class, kt.ma()))
			.isZero();
		// Quá 10 mã thì thêm dấu chấm lửng
		StringBuilder nhieu = new StringBuilder("{\"maToaNha\":[");
		for (int i = 0; i < 12; i++) {
			nhieu.append(i == 0 ? "" : ",").append("\"K").append(String.format("%02d", i)).append('"');
		}
		gan(this.admin, kt.ma(), nhieu.append("]}").toString()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value(org.hamcrest.Matchers.endsWith("K09, …")));
	}

	// AC-8: PUT có đổi ghi đúng một sự kiện; PUT giống hệt thì không ghi
	@Test
	void nhatKyChiGhiKhiCoDoi() throws Exception {
		TaiKhoanThuMoi kt = tao(kyThuat());
		String doiTuong = "NguoiDungHeThong:" + kt.ma();
		int truoc = this.nhatKy.theoDoiTuong(doiTuong).size();
		gan(this.admin, kt.ma(), "{\"maToaNha\":[\"A\",\"B\"]}").andExpect(status().isOk());
		gan(this.admin, kt.ma(), "{\"maToaNha\":[\"B\"]}").andExpect(status().isOk());
		gan(this.admin, kt.ma(), "{\"maToaNha\":[\"B\"]}").andExpect(status().isOk());
		List<Map<String, Object>> dong = this.nhatKy.theoDoiTuong(doiTuong)
			.stream()
			.filter((d) -> "AUTH_PHAN_CONG_TOA_NHA".equals(d.get("loai_thao_tac")))
			.toList();
		assertThat(this.nhatKy.theoDoiTuong(doiTuong)).hasSize(truoc + 2);
		assertThat(dong).hasSize(2);
		assertThat(NhatKyDb.chiTiet(dong.get(0)).toString())
			.isEqualTo("{\"go\":[],\"them\":[\"A\",\"B\"],\"nguon\":\"CAP_NHAT\"}");
		assertThat(NhatKyDb.chiTiet(dong.get(1)).toString())
			.isEqualTo("{\"go\":[\"A\"],\"them\":[],\"nguon\":\"CAP_NHAT\"}");
		assertThat(dong.get(0).get("ma_nguoi_dung")).isEqualTo(TaiKhoanApi.maTheoSo(this.jdbc, TaiKhoanApi.ADMIN));
	}

	// AC-11: gỡ vai trò theo tòa cuối cùng xóa phân công; còn vai trò theo tòa khác thì
	// giữ
	@Test
	void goVaiTroTheoToaCuoiXoaPhanCong() throws Exception {
		TaiKhoanThuMoi tk = tao(bql(), baoVe(), keToan());
		gan(this.admin, tk.ma(), "{\"maToaNha\":[\"A\",\"B\"]}").andExpect(status().isOk());
		long v = phienBan(tk.ma());
		this.mockMvc.perform(TaiKhoanApi.goVaiTro(this.admin, tk.ma(), "BAO_VE", v)).andExpect(status().isOk());
		assertThat(maToaDuocGan(tk.ma())).containsExactly("A", "B");

		// Đổi trạng thái không đụng phân công
		this.mockMvc.perform(TaiKhoanApi.doiTrangThai(this.admin, tk.ma(), "Tạm khóa", "Thử nghiệm"))
			.andExpect(status().isOk());
		this.mockMvc.perform(TaiKhoanApi.doiTrangThai(this.admin, tk.ma(), "Hoạt động", null))
			.andExpect(status().isOk());
		assertThat(maToaDuocGan(tk.ma())).containsExactly("A", "B");

		this.mockMvc.perform(TaiKhoanApi.goVaiTro(this.admin, tk.ma(), "BAN_QUAN_LY", phienBan(tk.ma())))
			.andExpect(status().isOk());
		assertThat(maToaDuocGan(tk.ma())).isEmpty();
		List<Map<String, Object>> dong = this.nhatKy.theoDoiTuong("NguoiDungHeThong:" + tk.ma())
			.stream()
			.filter((d) -> "AUTH_PHAN_CONG_TOA_NHA".equals(d.get("loai_thao_tac")))
			.toList();
		assertThat(dong).hasSize(2);
		assertThat(NhatKyDb.chiTiet(dong.get(1)).toString())
			.isEqualTo("{\"go\":[\"A\",\"B\"],\"them\":[],\"nguon\":\"GO_VAI_TRO\"}");
		// Thêm lại vai trò theo tòa thì bắt đầu từ rỗng
		this.mockMvc.perform(TaiKhoanApi.suaVaiTro(this.admin, tk.ma(), "KY_THUAT",
				Map.of("phienBan", phienBan(tk.ma()), "chuyenMonKyThuat", "Điện")))
			.andExpect(status().isOk());
		assertThat(maToaDuocGan(tk.ma())).isEmpty();
	}

	// AC-12: danh sách nhân viên của tòa và quyền
	@Test
	void nhanVienPhuTrachMotToa() throws Exception {
		String bqt = this.auth.accessToken("0900000006");
		MvcResult r = goiToa(bqt, "/api/v1/buildings/b/staff").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy danh sách nhân viên phụ trách thành công"))
			.andReturn();
		JsonNode data = JSON.readTree(r.getResponse().getContentAsString()).get("data");
		assertThat(data).hasSize(3);
		List<String> ten = new ArrayList<>();
		data.forEach((n) -> ten.add(n.get("hoTen").asString()));
		assertThat(ten).containsExactly("Lương Ban Quản Lý B", "Mai Kỹ Thuật B", "Trịnh Bảo Vệ B");
		JsonNode dau = data.get(0);
		assertThat(dau.get("vaiTro").toString()).isEqualTo("[\"BAN_QUAN_LY\"]");
		assertThat(dau.get("trangThaiTaiKhoan").asString()).isEqualTo("Hoạt động");
		assertThat(dau.get("ganLuc").asString()).isNotBlank();
		assertThat(dau.has("soDienThoai")).isFalse();
		assertThat(dau.has("email")).isFalse();

		String ktB = this.auth.accessToken("0900000012");
		String bqlB = this.auth.accessToken("0900000011");
		String keToanToken = this.auth.accessToken("0900000004");
		for (String token : List.of(ktB, keToanToken)) {
			goiToa(token, "/api/v1/buildings/A/staff").andExpect(status().isForbidden());
		}
		goiToa(bqlB, "/api/v1/buildings/A/staff").andExpect(status().isNotFound());
		goiToa(bqlB, "/api/v1/buildings/B/staff").andExpect(status().isOk());
		goiToa(bqlB, "/api/v1/buildings/!!/staff").andExpect(status().isNotFound());
	}

	// AC-18: trang hồ sơ hiện đúng phạm vi mới
	@Test
	void hoSoHienPhamViMoi() throws Exception {
		for (Object[] ca : new Object[][] { { "0900000012", "[\"B\"]" }, { "0900000004", "[\"A\",\"B\"]" },
				{ "0900000002", "[\"A\"]" } }) {
			String token = this.auth.accessToken((String) ca[0]);
			MvcResult r = this.mockMvc.perform(this.auth.profile(token)).andExpect(status().isOk()).andReturn();
			assertThat(JSON.readTree(r.getResponse().getContentAsString())
				.get("data")
				.get("phamVi")
				.get("maToaNha")
				.toString()).isEqualTo(ca[1]);
		}
	}

	private long phienBan(String ma) throws Exception {
		MvcResult r = this.mockMvc.perform(TaiKhoanApi.chiTiet(this.admin, ma)).andExpect(status().isOk()).andReturn();
		return JSON.readTree(r.getResponse().getContentAsString()).get("data").get("phienBan").asLong();
	}

	private List<String> maToaDuocGan(String ma) {
		return this.jdbc.queryForList(
				"SELECT ma_toa_nha FROM phan_cong_toa_nha WHERE ma_nguoi_dung = ? ORDER BY ma_toa_nha", String.class,
				ma);
	}

}
