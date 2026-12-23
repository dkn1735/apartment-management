package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;

/**
 * Lọc tài khoản theo tòa phụ trách và chưa được gán tòa, cùng hai trường mới của
 * {@code TaiKhoanTomTat} (spec 0044, AC-1 đến AC-5). Mỗi test tự rollback, để không lệch
 * các test khác dùng chung database seed; tòa và nhân viên thử đều tạo mới trong test.
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
@Transactional
class TaiKhoanToaPhuTrachIntegrationTest {

	static final JsonMapper JSON = JsonMapper.builder().build();

	/** Cư dân seed có hồ sơ ở tòa A và ở tòa B. */
	static final String CU_DAN_A = "0900000007";

	static final String CU_DAN_B = "0900000014";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	String admin;

	String bqlA;

	String bqlP1;

	String ktP1P2;

	String bvP2;

	String bqlChuaGan;

	String keToan;

	String adminKiemBql;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		AuthApi auth = new AuthApi(this.mockMvc);
		this.admin = auth.accessToken(TaiKhoanApi.ADMIN);
		this.bqlA = auth.accessToken(TaiKhoanApi.BQL);
		// Mã P1 có tên sắp sau P2, để thứ tự theo tên khác thứ tự theo mã
		themToa("P1", "Tòa Bình Minh Thử");
		themToa("P2", "Tòa Ánh Dương Thử");
		this.bqlP1 = nhanVien("nhan_vien_bql");
		gan(this.bqlP1, "P1");
		this.ktP1P2 = nhanVien("nhan_vien_ky_thuat", "ke_toan");
		gan(this.ktP1P2, "P1");
		gan(this.ktP1P2, "P2");
		this.bvP2 = nhanVien("nhan_vien_bao_ve");
		gan(this.bvP2, "P2");
		this.bqlChuaGan = nhanVien("nhan_vien_bql");
		this.keToan = nhanVien("ke_toan");
		this.adminKiemBql = nhanVien("quan_tri_vien", "nhan_vien_bql");
	}

	void themToa(String ma, String ten) {
		this.jdbc.update(
				"INSERT INTO toa_nha (ma_toa_nha, ten_toa_nha, so_tang, dia_chi_khu_vuc) VALUES (?, ?, 1, 'K')", ma,
				ten);
	}

	/** Tài khoản mới có các vai trò ở các bảng cho trước, ghi thẳng bằng SQL. */
	String nhanVien(String... bang) {
		String ma = new TaiKhoanThu(this.jdbc).tao("{noop}x").maNguoiDung();
		for (String b : bang) {
			switch (b) {
				case "quan_tri_vien" -> this.jdbc.update("INSERT INTO quan_tri_vien (ma_nguoi_dung) VALUES (?)", ma);
				case "nhan_vien_bql" -> this.jdbc.update(
						"INSERT INTO nhan_vien_bql (ma_nguoi_dung, chuc_vu, bo_phan) VALUES (?, 'Nhân viên', 'Vận hành')",
						ma);
				case "nhan_vien_ky_thuat" -> this.jdbc.update(
						"INSERT INTO nhan_vien_ky_thuat (ma_nguoi_dung, chuyen_mon_ky_thuat) VALUES (?, 'Điện')", ma);
				case "nhan_vien_bao_ve" -> this.jdbc
					.update("INSERT INTO nhan_vien_bao_ve (ma_nguoi_dung, vi_tri_truc) VALUES (?, 'Cổng')", ma);
				case "ke_toan" -> this.jdbc
					.update("INSERT INTO ke_toan (ma_nguoi_dung, pham_vi_phu_trach) VALUES (?, 'Toàn khu')", ma);
				default -> throw new IllegalArgumentException(b);
			}
		}
		return ma;
	}

	void gan(String ma, String toa) {
		this.jdbc.update("INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha) VALUES (?, ?)", ma, toa);
	}

	String ma(String so) {
		return TaiKhoanApi.maTheoSo(this.jdbc, so);
	}

	MockHttpServletRequestBuilder req(String token, String... thamSo) {
		MockHttpServletRequestBuilder r = TaiKhoanApi.danhSach(token).param("size", "100");
		for (int i = 0; i < thamSo.length; i += 2) {
			r = r.param(thamSo[i], thamSo[i + 1]);
		}
		return r;
	}

	ResultActions goi(String token, String... thamSo) throws Exception {
		return this.mockMvc.perform(req(token, thamSo));
	}

	JsonNode items(String token, String... thamSo) throws Exception {
		MvcResult r = goi(token, thamSo).andExpect(status().isOk()).andReturn();
		return JSON.readTree(r.getResponse().getContentAsString()).get("data").get("items");
	}

	List<String> tim(String token, String... thamSo) throws Exception {
		List<String> ma = new ArrayList<>();
		items(token, thamSo).forEach((it) -> ma.add(it.get("maNguoiDung").asString()));
		return ma;
	}

	/** Một dòng của danh sách Admin, tìm theo mã. */
	JsonNode dong(String ma) throws Exception {
		JsonNode ds = items(this.admin, "q", ma);
		assertThat(ds.size()).isEqualTo(1);
		return ds.get(0);
	}

	List<String> maToa(JsonNode dong) {
		List<String> ma = new ArrayList<>();
		dong.get("toaNhaPhuTrach").forEach((t) -> ma.add(t.get("maToaNha").asString()));
		return ma;
	}

	// AC-1: đúng nhân viên đang được gán, mỗi người một lần, không có cư dân của tòa
	@Test
	void locTheoToaPhuTrach() throws Exception {
		List<String> p1 = tim(this.admin, "maToaNhaPhuTrach", "P1");
		assertThat(p1).containsExactlyInAnyOrder(this.bqlP1, this.ktP1P2);
		assertThat(tim(this.admin, "maToaNhaPhuTrach", "P2")).containsExactlyInAnyOrder(this.ktP1P2, this.bvP2);
		assertThat(tim(this.admin, "maToaNhaPhuTrach", " P1 ")).containsExactlyInAnyOrder(this.bqlP1, this.ktP1P2);

		List<String> a = tim(this.admin, "maToaNhaPhuTrach", "A");
		assertThat(a).doesNotContain(ma(CU_DAN_A), this.bqlP1, this.bqlChuaGan);
		assertThat(a).allMatch((m) -> Collections.frequency(a, m) == 1);
	}

	// AC-1: phân biệt hoa thường, mã lạ cho trang rỗng, chỉ khoảng trắng thì không lọc
	@Test
	void maLaHoacKhacHoaThuongChoTrangRongChiKhoangTrangKhongLoc() throws Exception {
		goi(this.admin, "maToaNhaPhuTrach", "p1").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(0));
		goi(this.admin, "maToaNhaPhuTrach", "ZZ").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(0));
		assertThat(tim(this.admin, "maToaNhaPhuTrach", "   ", "q", "Người Thử")).contains(this.bqlP1, this.bqlChuaGan,
				this.keToan);
	}

	// AC-2: chuaPhanCongToa=true chỉ ra người có vai trò theo tòa mà chưa gán
	@Test
	void locChuaPhanCongToa() throws Exception {
		List<String> chuaGan = tim(this.admin, "chuaPhanCongToa", "true");
		assertThat(chuaGan).contains(this.bqlChuaGan, this.adminKiemBql)
			.doesNotContain(this.bqlP1, this.ktP1P2, this.bvP2, this.keToan, ma(TaiKhoanApi.ADMIN), ma(CU_DAN_A));
		for (String khongLoc : List.of("false", "")) {
			assertThat(tim(this.admin, "chuaPhanCongToa", khongLoc, "q", "Người Thử")).contains(this.bqlP1,
					this.bqlChuaGan, this.keToan);
		}
	}

	// AC-2: giá trị sai, loại trừ với maToaNhaPhuTrach, thứ tự lỗi, tổ hợp với cặp cũ
	@Test
	void loiCuaChuaPhanCongToa() throws Exception {
		goi(this.admin, "chuaPhanCongToa", "yes").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[0].field").value("chuaPhanCongToa"))
			.andExpect(jsonPath("$.errors[0].message").value("Giá trị lọc không hợp lệ"));
		goi(this.admin, "maToaNhaPhuTrach", "P1", "chuaPhanCongToa", "true").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("chuaPhanCongToa"))
			.andExpect(jsonPath("$.errors[0].message")
				.value("Không lọc cùng lúc theo tòa phụ trách và theo chưa được gán tòa"));
		goi(this.admin, "vaiTro", "SAI", "chuaPhanCongToa", "y").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("vaiTro"))
			.andExpect(jsonPath("$.errors[1].field").value("chuaPhanCongToa"));
		goi(this.admin, "chuaCoHoSo", "x", "chuaPhanCongToa", "y").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.length()").value(2))
			.andExpect(jsonPath("$.errors[0].field").value("chuaCoHoSo"))
			.andExpect(jsonPath("$.errors[1].field").value("chuaPhanCongToa"));
		goi(this.admin, "chuaCoHoSo", "true", "chuaPhanCongToa", "true").andExpect(status().isOk());
		goi(this.admin, "maToaNha", "A", "maToaNhaPhuTrach", "A").andExpect(status().isOk());
	}

	// AC-3: ghép VÀ với vaiTro và với ô Tòa theo hồ sơ cư trú
	@Test
	void ghepVaVoiBoLocKhac() throws Exception {
		assertThat(tim(this.admin, "maToaNhaPhuTrach", "P1", "vaiTro", "KY_THUAT")).containsExactly(this.ktP1P2);
		String cuDanB = ma(CU_DAN_B);
		this.jdbc.update(
				"INSERT INTO nhan_vien_bql (ma_nguoi_dung, chuc_vu, bo_phan) VALUES (?, 'Nhân viên', 'Vận hành')",
				cuDanB);
		gan(cuDanB, "P1");
		assertThat(tim(this.admin, "maToaNha", "B", "maToaNhaPhuTrach", "P1")).containsExactly(cuDanB);
		assertThat(tim(this.admin, "maToaNha", "A", "maToaNhaPhuTrach", "P1")).isEmpty();
	}

	// AC-3: BQL gửi tham số mới nhận trang rỗng, luật 404 của maToaNha giữ nguyên
	@Test
	void bqlNhanTrangRong() throws Exception {
		goi(this.bqlA, "maToaNhaPhuTrach", "A").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(0));
		goi(this.bqlA, "chuaPhanCongToa", "true").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(0));
		goi(this.bqlA, "maToaNha", "P1").andExpect(status().isNotFound());
	}

	// AC-3: Admin kiêm BQL được gán thì ra theo tòa, không ra khi lọc chưa gán
	@Test
	void adminKiemBqlDuocGan() throws Exception {
		gan(this.adminKiemBql, "P2");
		assertThat(tim(this.admin, "maToaNhaPhuTrach", "P2")).contains(this.adminKiemBql);
		assertThat(tim(this.admin, "chuaPhanCongToa", "true")).doesNotContain(this.adminKiemBql);
	}

	// AC-3: gỡ vai trò theo tòa cuối cùng qua API thì không còn ra theo tòa
	@Test
	void goVaiTroTheoToaCuoiCungThiKhongConRaTheoToa() throws Exception {
		Long phienBan = this.jdbc.queryForObject("SELECT phien_ban FROM nguoi_dung_he_thong WHERE ma_nguoi_dung = ?",
				Long.class, this.ktP1P2);
		this.mockMvc.perform(TaiKhoanApi.goVaiTro(this.admin, this.ktP1P2, "KY_THUAT", phienBan))
			.andExpect(status().isOk());
		assertThat(tim(this.admin, "maToaNhaPhuTrach", "P1")).doesNotContain(this.ktP1P2);
		assertThat(tim(this.admin, "maToaNhaPhuTrach", "P2")).doesNotContain(this.ktP1P2);
	}

	// AC-4: toaNhaPhuTrach theo tên tòa, mảng rỗng khi không có; chuaGanToa do server
	// tính
	@Test
	void haiTruongMoiCuaTaiKhoanTomTat() throws Exception {
		JsonNode kt = dong(this.ktP1P2);
		assertThat(maToa(kt)).containsExactly("P2", "P1");
		assertThat(kt.get("toaNhaPhuTrach").get(0).get("tenToaNha").asString()).isEqualTo("Tòa Ánh Dương Thử");
		assertThat(kt.get("chuaGanToa").asBoolean()).isFalse();

		JsonNode chuaGan = dong(this.bqlChuaGan);
		assertThat(chuaGan.get("toaNhaPhuTrach").isArray()).isTrue();
		assertThat(maToa(chuaGan)).isEmpty();
		assertThat(chuaGan.get("chuaGanToa").asBoolean()).isTrue();

		assertThat(dong(this.keToan).get("chuaGanToa").asBoolean()).isFalse();
		assertThat(maToa(dong(this.keToan))).isEmpty();
		assertThat(dong(this.adminKiemBql).get("chuaGanToa").asBoolean()).isTrue();
		assertThat(dong(ma(TaiKhoanApi.ADMIN)).get("chuaGanToa").asBoolean()).isFalse();
		JsonNode cuDan = dong(ma(CU_DAN_A));
		assertThat(cuDan.get("chuaGanToa").asBoolean()).isFalse();
		assertThat(maToa(cuDan)).isEmpty();
	}

	// covers: AC-4, value sourcing "chuaGanToa": vai trò không theo tòa không bật cờ,
	// thêm BAO_VE thì bật; bộ lọc chưa gán cho cùng kết quả với cờ
	@Test
	void chuaGanToaChiTheoVaiTroTheoToa() throws Exception {
		assertThat(dong(this.keToan).get("chuaGanToa").asBoolean()).isFalse();
		assertThat(tim(this.admin, "chuaPhanCongToa", "true")).doesNotContain(this.keToan);

		this.jdbc.update("INSERT INTO nhan_vien_bao_ve (ma_nguoi_dung, vi_tri_truc) VALUES (?, 'Cổng')", this.keToan);

		assertThat(dong(this.keToan).get("chuaGanToa").asBoolean()).isTrue();
		assertThat(tim(this.admin, "chuaPhanCongToa", "true")).contains(this.keToan);
	}

	// covers: AC-1, AC-4, value sourcing "lọc theo tòa" và "toaNhaPhuTrach[]": xóa dòng
	// phân công trực tiếp trong DB thì người đó ra khỏi lọc theo tòa và mảng rỗng
	@Test
	void xoaPhanCongTrongDbThiMatKhoiLocVaMangRong() throws Exception {
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_nguoi_dung = ?", this.bqlP1);

		assertThat(tim(this.admin, "maToaNhaPhuTrach", "P1")).doesNotContain(this.bqlP1);
		JsonNode bql = dong(this.bqlP1);
		assertThat(maToa(bql)).isEmpty();
		assertThat(bql.get("chuaGanToa").asBoolean()).isTrue();
		assertThat(tim(this.admin, "chuaPhanCongToa", "true")).contains(this.bqlP1);
	}

	// covers: AC-4, value sourcing "thứ tự toaNhaPhuTrach": đổi tên tòa thì thứ tự đổi
	// theo tên, không theo mã
	@Test
	void doiTenToaThiThuTuDoiTheo() throws Exception {
		this.jdbc.update("UPDATE toa_nha SET ten_toa_nha = 'Tòa Xuân Thử' WHERE ma_toa_nha = 'P2'");

		assertThat(maToa(dong(this.ktP1P2))).containsExactly("P1", "P2");
	}

	// covers: AC-5: chi tiết tài khoản không thêm trường mới
	@Test
	void chiTietKhongCoTruongMoi() throws Exception {
		MvcResult r = this.mockMvc.perform(TaiKhoanApi.chiTiet(this.admin, this.ktP1P2))
			.andExpect(status().isOk())
			.andReturn();
		JsonNode data = JSON.readTree(r.getResponse().getContentAsString()).get("data");
		assertThat(data.has("toaNhaPhuTrach")).isFalse();
		assertThat(data.has("chuaGanToa")).isFalse();
	}

	// AC-4: với BQL trường vẫn có, luôn rỗng vì chỉ thấy cư dân thuần
	@Test
	void bqlNhanTruongMoiRong() throws Exception {
		JsonNode ds = items(this.bqlA);
		assertThat(ds.size()).isPositive();
		ds.forEach((it) -> {
			assertThat(it.get("toaNhaPhuTrach").isEmpty()).isTrue();
			assertThat(it.get("chuaGanToa").asBoolean()).isFalse();
		});
	}

}
