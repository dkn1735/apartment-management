package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;

/**
 * Ẩn cư dân cũ khỏi danh sách tài khoản (spec 0047, AC-1 đến AC-7 và AC-11). Cư dân cũ
 * mẫu {@code 0900000016} ở tòa B đến từ {@code R__seed_07}.
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class TaiKhoanCuDanCuIntegrationTest {

	static final JsonMapper JSON = JsonMapper.builder().build();

	static final String BQL_B = "0900000011";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	Clock clock;

	final List<String> taoTrongTest = new ArrayList<>();

	String admin;

	String bqlA;

	String bqlB;

	@BeforeEach
	void setUp() throws Exception {
		AuthApi auth = new AuthApi(this.mockMvc);
		this.admin = auth.accessToken(TaiKhoanApi.ADMIN);
		this.bqlA = auth.accessToken(TaiKhoanApi.BQL);
		this.bqlB = auth.accessToken(BQL_B);
	}

	@AfterEach
	void donDep() {
		for (String ma : this.taoTrongTest) {
			this.jdbc.update(
					"DELETE FROM ho_so_cu_tru WHERE ma_cu_dan IN (SELECT ma_cu_dan FROM cu_dan WHERE ma_nguoi_dung = ?)",
					ma);
		}
		this.taoTrongTest.clear();
	}

	// covers: AC-1, AC-2
	@Test
	void mocChinMuoiNgayTinhCaNgayBien() throws Exception {
		String dungMoc = cuDanMoi();
		hetHieuLuc(dungMoc, "B-0101", 90);
		String quaMoc = cuDanMoi();
		hetHieuLuc(quaMoc, "B-0101", 91);
		String tuongLai = cuDanMoi();
		hetHieuLuc(tuongLai, "B-0101", -30);

		assertThat(tim(this.bqlB)).contains(dungMoc, tuongLai).doesNotContain(quaMoc);
		assertThat(tim(this.bqlB, "hienCuDanCu", "true")).contains(dungMoc, tuongLai, quaMoc);
		assertThat(tim(this.bqlB, "hienCuDanCu", "false")).doesNotContain(quaMoc);
		assertThat(tim(this.bqlB, "hienCuDanCu", "")).doesNotContain(quaMoc);
	}

	// covers: AC-1: tổng số và từng trang đếm đúng tập đang hiện, kể cả khi có q
	@Test
	void tongSoVaPhanTrangKhopTapDangHien() throws Exception {
		String cu = cuDanMoi();
		hetHieuLuc(cu, "B-0101", 200);
		String sdt = this.jdbc.queryForObject("SELECT so_dien_thoai FROM nguoi_dung_he_thong WHERE ma_nguoi_dung = ?",
				String.class, cu);

		JsonNode an = trang(this.bqlB, "size", "1");
		JsonNode hien = trang(this.bqlB, "size", "1", "hienCuDanCu", "true");
		int soAn = an.get("totalItems").asInt();
		assertThat(an.get("totalPages").asInt()).isEqualTo(soAn);
		assertThat(tim(this.bqlB)).hasSize(soAn);
		assertThat(tim(this.bqlB, "hienCuDanCu", "true")).hasSize(hien.get("totalItems").asInt());
		assertThat(hien.get("totalItems").asInt()).isGreaterThan(soAn);
		assertThat(tim(this.bqlB, "q", sdt)).isEmpty();
		assertThat(tim(this.bqlB, "q", sdt, "hienCuDanCu", "true")).containsExactly(cu);
	}

	// covers: AC-2
	@Test
	void conHoSoConTinhThiVanHien() throws Exception {
		String kemHopLe = cuDanMoi();
		hetHieuLuc(kemHopLe, "B-0101", 200);
		hoSo(kemHopLe, "B-0201", "Hợp lệ", null);
		String kemCho = cuDanMoi();
		hetHieuLuc(kemCho, "B-0101", 200);
		hoSo(kemCho, "B-0201", "Chờ xác minh", null);
		String choDaQuaHan = cuDanMoi();
		hoSo(choDaQuaHan, "B-0101", "Chờ xác minh", ngayTruoc(200));
		String chuaCo = cuDanMoi();
		String tuChoi = cuDanMoi();
		hoSo(tuChoi, "B-0101", "Từ chối", null);
		String daHuy = cuDanMoi();
		hoSo(daHuy, "B-0101", "Đã hủy", null);

		assertThat(tim(this.bqlB)).contains(kemHopLe, kemCho, choDaQuaHan, chuaCo, tuChoi, daHuy);
		assertThat(tim(this.bqlB, "chuaCoHoSo", "true")).contains(chuaCo, tuChoi, daHuy);
	}

	// covers: AC-3
	@Test
	void xetTheoTungToa() throws Exception {
		String roiAOB = cuDanMoi();
		hetHieuLuc(roiAOB, "A-0101", 200);
		hoSo(roiAOB, "B-0101", "Hợp lệ", null);

		assertThat(tim(this.bqlA)).doesNotContain(roiAOB);
		assertThat(tim(this.bqlA, "hienCuDanCu", "true")).contains(roiAOB);
		assertThat(tim(this.bqlB)).contains(roiAOB);

		phanCong(TaiKhoanApi.BQL, "B");
		try {
			assertThat(tim(this.bqlA)).contains(roiAOB);
			assertThat(tim(this.bqlA, "maToaNha", "B")).contains(roiAOB);
			assertThat(tim(this.bqlA, "maToaNha", "A")).doesNotContain(roiAOB);
			assertThat(tim(this.bqlA, "maToaNha", "A", "hienCuDanCu", "true")).contains(roiAOB);
		}
		finally {
			goPhanCong(TaiKhoanApi.BQL, "B");
		}
	}

	// covers: AC-4
	@Test
	void bqlKiemKeToanCungBiAn() throws Exception {
		String roiCaKhu = cuDanMoi();
		hetHieuLuc(roiCaKhu, "A-0101", 200);
		String roiAOB = cuDanMoi();
		hetHieuLuc(roiAOB, "A-0101", 200);
		hoSo(roiAOB, "B-0101", "Hợp lệ", null);

		this.jdbc.update("INSERT INTO ke_toan (ma_nguoi_dung, pham_vi_phu_trach) VALUES (?, 'Toàn khu')",
				ma(TaiKhoanApi.BQL));
		try {
			String token = new AuthApi(this.mockMvc).accessToken(TaiKhoanApi.BQL);
			kiemKiemKeToan(token, roiCaKhu, roiAOB);
			goPhanCong(TaiKhoanApi.BQL, "A");
			try {
				kiemKiemKeToan(token, roiCaKhu, roiAOB);
			}
			finally {
				phanCong(TaiKhoanApi.BQL, "A");
			}
		}
		finally {
			this.jdbc.update("DELETE FROM ke_toan WHERE ma_nguoi_dung = ?", ma(TaiKhoanApi.BQL));
		}
	}

	private void kiemKiemKeToan(String token, String roiCaKhu, String roiAOB) throws Exception {
		assertThat(tim(token)).contains(roiAOB).doesNotContain(roiCaKhu);
		assertThat(tim(token, "maToaNha", "A")).doesNotContain(roiAOB, roiCaKhu);
		assertThat(tim(token, "hienCuDanCu", "true")).contains(roiAOB, roiCaKhu);
	}

	// covers: AC-2: BQL chưa được gán tòa chỉ còn cư dân chưa có hồ sơ, không lỗi
	@Test
	void bqlChuaGanToaKhongLoi() throws Exception {
		String chuaCo = cuDanMoi();
		goPhanCong(TaiKhoanApi.BQL, "A");
		try {
			assertThat(tim(this.bqlA)).contains(chuaCo).doesNotContain(ma("0900000007"), ma("0900000016"));
		}
		finally {
			phanCong(TaiKhoanApi.BQL, "A");
		}
	}

	// covers: AC-5, AC-6
	@Test
	void giaTriSaiLa400VaDungCuoiDanhSachLoi() throws Exception {
		for (String token : List.of(this.bqlB, this.admin)) {
			this.mockMvc.perform(TaiKhoanApi.danhSach(token).param("hienCuDanCu", "TRUE"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("hienCuDanCu"))
				.andExpect(jsonPath("$.errors[0].message").value("Giá trị lọc không hợp lệ"));
		}
		this.mockMvc.perform(TaiKhoanApi.danhSach(this.bqlB).param("hienCuDanCu", "1").param("chuaPhanCongToa", "x"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.length()").value(2))
			.andExpect(jsonPath("$.errors[0].field").value("chuaPhanCongToa"))
			.andExpect(jsonPath("$.errors[1].field").value("hienCuDanCu"));
	}

	// covers: AC-6, AC-11
	@Test
	void adminLuonThayVaSeedDungTheoTungNguoi() throws Exception {
		String cu = ma("0900000016");
		assertThat(tim(this.admin, "q", "0900000016")).containsExactly(cu);
		assertThat(tim(this.admin, "q", "0900000016", "hienCuDanCu", "true")).containsExactly(cu);
		assertThat(tim(this.admin, "maToaNha", "B")).contains(cu);
		assertThat(tim(this.bqlB, "q", "0900000016")).isEmpty();
		assertThat(tim(this.bqlB, "q", "0900000016", "hienCuDanCu", "true")).containsExactly(cu);
		assertThat(tim(this.bqlA, "q", "0900000016")).isEmpty();
		assertThat(tim(this.bqlA, "q", "0900000016", "hienCuDanCu", "true")).isEmpty();

		this.jdbc.update("INSERT INTO quan_tri_vien (ma_nguoi_dung) VALUES (?)", ma(BQL_B));
		try {
			String token = new AuthApi(this.mockMvc).accessToken(BQL_B);
			assertThat(tim(token, "q", "0900000016")).containsExactly(cu);
		}
		finally {
			this.jdbc.update("DELETE FROM quan_tri_vien WHERE ma_nguoi_dung = ?", ma(BQL_B));
		}
	}

	// covers: AC-7: ẩn không đổi phạm vi, ô chọn cư dân vẫn tìm ra
	@Test
	void anKhongDoiPhamVi() throws Exception {
		String cu = ma("0900000016");
		this.mockMvc.perform(TaiKhoanApi.chiTiet(this.bqlB, cu))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.toaNha[0].maToaNha").value("B"));
		this.mockMvc.perform(TaiKhoanApi.chiTiet(this.bqlA, cu)).andExpect(status().isNotFound());

		String cuMoi = cuDanMoi();
		hetHieuLuc(cuMoi, "B-0101", 200);
		this.mockMvc.perform(TaiKhoanApi.datLai(this.bqlB, cuMoi)).andExpect(status().isOk());
		this.mockMvc.perform(TaiKhoanApi.datLai(this.bqlA, cuMoi)).andExpect(status().isNotFound());

		MvcResult r = this.mockMvc
			.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
				.get("/api/v1/residency-records/resident-options")
				.param("q", "Đinh Cư Dân Cũ")
				.cookie(new jakarta.servlet.http.Cookie("access_token", this.bqlB)))
			.andExpect(status().isOk())
			.andReturn();
		assertThat(JSON.readTree(r.getResponse().getContentAsString()).get("data").size()).isEqualTo(1);
	}

	private JsonNode trang(String token, String... thamSo) throws Exception {
		var req = TaiKhoanApi.danhSach(token);
		for (int i = 0; i < thamSo.length; i += 2) {
			req = req.param(thamSo[i], thamSo[i + 1]);
		}
		MvcResult r = this.mockMvc.perform(req).andExpect(status().isOk()).andReturn();
		return JSON.readTree(r.getResponse().getContentAsString()).get("data");
	}

	/** Mọi mã tài khoản khớp bộ lọc, đi hết các trang. */
	private List<String> tim(String token, String... thamSo) throws Exception {
		List<String> ma = new ArrayList<>();
		int soTrang = 1;
		for (int trang = 1; trang <= soTrang; trang++) {
			List<String> them = new ArrayList<>(List.of(thamSo));
			them.addAll(List.of("size", "100", "page", String.valueOf(trang)));
			JsonNode data = trang(token, them.toArray(String[]::new));
			soTrang = data.get("totalPages").asInt();
			data.get("items").forEach((it) -> ma.add(it.get("maNguoiDung").asString()));
		}
		return ma;
	}

	private String ma(String so) {
		return TaiKhoanApi.maTheoSo(this.jdbc, so);
	}

	private String cuDanMoi() throws Exception {
		MvcResult r = this.mockMvc.perform(TaiKhoanApi.tao(this.admin, TaiKhoanApi.cuDanMoi()))
			.andExpect(status().isCreated())
			.andReturn();
		String ma = JSON.readTree(r.getResponse().getContentAsString())
			.get("data")
			.get("taiKhoan")
			.get("maNguoiDung")
			.asString();
		this.taoTrongTest.add(ma);
		// Tên xếp cuối để tài khoản để lại không chen vào 20 dòng đầu mà test khác đọc ở
		// ô
		// chọn cư dân
		this.jdbc.update("UPDATE nguoi_dung_he_thong SET ho_ten = 'Yến Thử Mốc Ẩn' WHERE ma_nguoi_dung = ?", ma);
		return ma;
	}

	private LocalDate ngayTruoc(int soNgay) {
		return LocalDate.now(this.clock).minusDays(soNgay);
	}

	/** Hồ sơ {@code Hết hiệu lực} kết thúc cách đây {@code soNgay} ngày. */
	private void hetHieuLuc(String maNguoiDung, String maCanHo, int soNgay) {
		hoSo(maNguoiDung, maCanHo, "Hết hiệu lực", ngayTruoc(soNgay));
	}

	private void hoSo(String maNguoiDung, String maCanHo, String trangThai, LocalDate ketThuc) {
		String maCuDan = this.jdbc.queryForObject("SELECT ma_cu_dan FROM cu_dan WHERE ma_nguoi_dung = ?", String.class,
				maNguoiDung);
		String nv = this.jdbc.queryForObject("SELECT ma_nv FROM nhan_vien_bql WHERE ma_nguoi_dung = ?", String.class,
				ma(TaiKhoanApi.BQL));
		boolean coNv = List.of("Hợp lệ", "Hết hiệu lực", "Từ chối").contains(trangThai);
		boolean deNghi = List.of("Chờ xác minh", "Từ chối", "Đã hủy").contains(trangThai);
		this.jdbc.update("""
				INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
				    ngay_bat_dau, ngay_ket_thuc, trang_thai_ho_so, ma_cu_dan_de_nghi, ly_do_tu_choi)
				VALUES (?, ?, ?, 'Khách thuê', 'Thường trú', DATE '2020-01-01', ?, ?, ?, ?)""", maCanHo, maCuDan,
				coNv ? nv : null, ketThuc, trangThai, deNghi ? maCuDan : null,
				"Từ chối".equals(trangThai) ? "Không khớp" : null);
	}

	private void phanCong(String so, String toa) {
		this.jdbc.update("INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha) VALUES (?, ?)", ma(so), toa);
	}

	private void goPhanCong(String so, String toa) {
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_nguoi_dung = ? AND ma_toa_nha = ?", ma(so), toa);
	}

}
