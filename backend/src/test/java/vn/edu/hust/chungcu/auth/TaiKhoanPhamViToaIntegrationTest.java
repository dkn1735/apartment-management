package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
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
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;

/** Phạm vi tài khoản của BQL theo tòa (spec 0042, AC-1 đến AC-8, AC-10, AC-12). */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class TaiKhoanPhamViToaIntegrationTest {

	static final JsonMapper JSON = JsonMapper.builder().build();

	static final String BQL_B = "0900000011";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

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

	/**
	 * Xóa hồ sơ của tài khoản test tạo ra, để các test đếm hồ sơ seed trên cùng database
	 * không lệch.
	 */
	@org.junit.jupiter.api.AfterEach
	void donDep() {
		for (String ma : this.taoTrongTest) {
			this.jdbc.update(
					"DELETE FROM ho_so_cu_tru WHERE ma_cu_dan IN (SELECT ma_cu_dan FROM cu_dan WHERE ma_nguoi_dung = ?)",
					ma);
		}
		this.taoTrongTest.clear();
	}

	List<String> tim(String token, String... thamSo) throws Exception {
		var req = TaiKhoanApi.danhSach(token).param("size", "100");
		for (int i = 0; i < thamSo.length; i += 2) {
			req = req.param(thamSo[i], thamSo[i + 1]);
		}
		MvcResult r = this.mockMvc.perform(req).andExpect(status().isOk()).andReturn();
		List<String> ma = new ArrayList<>();
		JSON.readTree(r.getResponse().getContentAsString())
			.get("data")
			.get("items")
			.forEach((it) -> ma.add(it.get("maNguoiDung").asString()));
		return ma;
	}

	String ma(String so) {
		return TaiKhoanApi.maTheoSo(this.jdbc, so);
	}

	/** Tài khoản cư dân mới, chưa có hồ sơ. */
	String cuDanMoi() throws Exception {
		MvcResult r = this.mockMvc.perform(TaiKhoanApi.tao(this.admin, TaiKhoanApi.cuDanMoi()))
			.andExpect(status().isCreated())
			.andReturn();
		String ma = JSON.readTree(r.getResponse().getContentAsString())
			.get("data")
			.get("taiKhoan")
			.get("maNguoiDung")
			.asString();
		this.taoTrongTest.add(ma);
		return ma;
	}

	void hoSo(String maNguoiDung, String maCanHo, String trangThai) {
		String maCuDan = this.jdbc.queryForObject("SELECT ma_cu_dan FROM cu_dan WHERE ma_nguoi_dung = ?", String.class,
				maNguoiDung);
		String nv = this.jdbc.queryForObject("SELECT ma_nv FROM nhan_vien_bql WHERE ma_nguoi_dung = ?", String.class,
				ma(TaiKhoanApi.BQL));
		boolean coNv = List.of("Hợp lệ", "Hết hiệu lực", "Từ chối").contains(trangThai);
		boolean deNghi = List.of("Chờ xác minh", "Từ chối", "Đã hủy").contains(trangThai);
		this.jdbc.update("""
				INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
				    ngay_bat_dau, ngay_ket_thuc, trang_thai_ho_so, ma_cu_dan_de_nghi, ly_do_tu_choi)
				VALUES (?, ?, ?, 'Khách thuê', 'Thường trú', DATE '2030-01-01',
				    CASE WHEN ? = 'Hết hiệu lực' THEN DATE '2030-02-01' END, ?, ?, ?)""", maCanHo, maCuDan,
				coNv ? nv : null, trangThai, trangThai, deNghi ? maCuDan : null,
				"Từ chối".equals(trangThai) ? "Không khớp" : null);
	}

	ResultActions chiTiet(String token, String ma) throws Exception {
		return this.mockMvc.perform(TaiKhoanApi.chiTiet(token, ma));
	}

	@Test
	void seedHaiToaVaCuDanChuaCoHoSo() throws Exception {
		String cuDanA = ma("0900000007");
		String cuDanB = ma("0900000014");
		String chuaCo = ma("0900000015");
		assertThat(tim(this.bqlA, "q", "09000000")).contains(cuDanA, chuaCo).doesNotContain(cuDanB);
		assertThat(tim(this.bqlB, "q", "09000000")).contains(cuDanB, chuaCo).doesNotContain(cuDanA);
		assertThat(tim(this.admin, "q", "09000000")).contains(cuDanA, cuDanB, chuaCo);
		chiTiet(this.bqlA, cuDanB).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.errorCode").value("NOT_FOUND"))
			.andExpect(jsonPath("$.message").value("Không tìm thấy tài khoản"));
		chiTiet(this.bqlB, chuaCo).andExpect(status().isOk()).andExpect(jsonPath("$.data.toaNha.length()").value(0));
		chiTiet(this.bqlB, cuDanB).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.toaNha[0].maToaNha").value("B"))
			.andExpect(jsonPath("$.data.toaNha[0].tenToaNha").value("Tòa B"));
		chiTiet(this.admin, cuDanB).andExpect(status().isOk());
	}

	@Test
	void tungTrangThaiHoSoQuyetDinhPhamVi() throws Exception {
		String tuChoi = cuDanMoi();
		hoSo(tuChoi, "B-0101", "Từ chối");
		String daHuy = cuDanMoi();
		hoSo(daHuy, "B-0101", "Đã hủy");
		String hetHan = cuDanMoi();
		hoSo(hetHan, "B-0101", "Hết hiệu lực");
		String cho = cuDanMoi();
		hoSo(cho, "B-0101", "Chờ xác minh");
		String haiToa = cuDanMoi();
		hoSo(haiToa, "B-0101", "Hợp lệ");
		hoSo(haiToa, "A-0101", "Chờ xác minh");

		List<String> a = tim(this.bqlA);
		assertThat(a).contains(tuChoi, daHuy, haiToa).doesNotContain(hetHan, cho);
		List<String> b = tim(this.bqlB);
		assertThat(b).contains(hetHan, cho, haiToa, tuChoi, daHuy);
		chiTiet(this.bqlA, haiToa).andExpect(jsonPath("$.data.toaNha.length()").value(2))
			.andExpect(jsonPath("$.data.toaNha[0].maToaNha").value("A"))
			.andExpect(jsonPath("$.data.toaNha[1].maToaNha").value("B"));
	}

	@Test
	void taoTaiKhoanThiThayNgayVaThaoTacGhiNgoaiPhamViLaBaMuoiBon() throws Exception {
		String cuDan = cuDanMoi();
		assertThat(tim(this.bqlA)).contains(cuDan);
		assertThat(tim(this.bqlB)).contains(cuDan);
		hoSo(cuDan, "B-0201", "Hợp lệ");
		assertThat(tim(this.bqlA)).doesNotContain(cuDan);
		this.mockMvc.perform(TaiKhoanApi.datLai(this.bqlA, cuDan)).andExpect(status().isNotFound());
		this.mockMvc.perform(TaiKhoanApi.doiTrangThai(this.bqlA, cuDan, "Tạm khóa", "x"))
			.andExpect(status().isNotFound());
		this.mockMvc.perform(TaiKhoanApi.moKhoaDangNhap(this.bqlA, cuDan)).andExpect(status().isNotFound());
		this.mockMvc.perform(TaiKhoanApi.datLai(this.bqlB, cuDan)).andExpect(status().isOk());
		this.mockMvc.perform(TaiKhoanApi.datLai(this.admin, cuDan)).andExpect(status().isOk());
	}

	@Test
	void bqlChuaGanToaChiThayCuDanChuaCoHoSo() throws Exception {
		String chuaGan = ma("0900000002");
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_nguoi_dung = ?", chuaGan);
		try {
			String token = new AuthApi(this.mockMvc).accessToken(TaiKhoanApi.BQL);
			assertThat(tim(token, "q", "09000000")).contains(ma("0900000015"))
				.doesNotContain(ma("0900000007"), ma("0900000014"));
		}
		finally {
			this.jdbc.update(
					"INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha) VALUES (?, 'A') ON CONFLICT DO NOTHING",
					chuaGan);
		}
	}

	@Test
	void boLocToaVaChuaCoHoSo() throws Exception {
		String cuDanB = ma("0900000014");
		String chuaCo = ma("0900000015");
		assertThat(tim(this.bqlB, "q", "09000000", "maToaNha", "B")).contains(cuDanB).doesNotContain(chuaCo);
		assertThat(tim(this.bqlB, "q", "09000000", "chuaCoHoSo", "true")).contains(chuaCo).doesNotContain(cuDanB);
		assertThat(tim(this.bqlB, "q", "09000000", "chuaCoHoSo", "false")).contains(cuDanB, chuaCo);
		assertThat(tim(this.admin, "maToaNha", "ZZ")).isEmpty();
		assertThat(tim(this.admin, "q", "09000000", "maToaNha", "B")).contains(cuDanB);
		this.mockMvc.perform(TaiKhoanApi.danhSach(this.bqlA).param("maToaNha", "B")).andExpect(status().isNotFound());
		this.mockMvc.perform(TaiKhoanApi.danhSach(this.bqlA).param("maToaNha", "ZZ"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.message").value("Không tìm thấy dữ liệu yêu cầu"));
		this.mockMvc.perform(TaiKhoanApi.danhSach(this.admin).param("chuaCoHoSo", "TRUE"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("chuaCoHoSo"))
			.andExpect(jsonPath("$.errors[0].message").value("Giá trị lọc không hợp lệ"));
		this.mockMvc.perform(TaiKhoanApi.danhSach(this.bqlA).param("chuaCoHoSo", "true").param("maToaNha", "B"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Không lọc cùng lúc theo tòa và theo chưa có hồ sơ"));
	}

	// AC-9, AC-14, AC-4
	@Test
	void oChonVaThemHoSoChanCuDanNgoaiPhamViTruSoDungSo() throws Exception {
		String cuDan = cuDanMoi();
		hoSo(cuDan, "B-0101", "Hợp lệ");
		String maCuDan = this.jdbc.queryForObject("SELECT ma_cu_dan FROM cu_dan WHERE ma_nguoi_dung = ?", String.class,
				cuDan);
		String sdt = this.jdbc.queryForObject("SELECT so_dien_thoai FROM nguoi_dung_he_thong WHERE ma_nguoi_dung = ?",
				String.class, cuDan);
		String cccd = this.jdbc.queryForObject("SELECT so_cccd FROM cu_dan WHERE ma_nguoi_dung = ?", String.class,
				cuDan);
		assertThat(luaChon(this.bqlA, "Cư Dân Thử")).doesNotContain(maCuDan);
		assertThat(luaChon(this.bqlA, sdt.substring(3))).doesNotContain(maCuDan);
		assertThat(luaChon(this.bqlA, sdt)).contains(maCuDan);
		assertThat(luaChon(this.bqlA, cccd)).contains(maCuDan);
		assertThat(luaChon(this.bqlB, "Cư Dân Thử")).contains(maCuDan);
		assertThat(luaChon(this.bqlA, "Chưa Hồ Sơ")).contains(this.jdbc
			.queryForObject("SELECT ma_cu_dan FROM cu_dan WHERE ma_nguoi_dung = ?", String.class, ma("0900000015")));

		this.mockMvc.perform(them(this.bqlA, maCuDan, null))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.message").value("Không tìm thấy cư dân"));
		this.mockMvc.perform(them(this.bqlA, maCuDan, "0123456789")).andExpect(status().isNotFound());
		assertThat(tim(this.bqlA)).doesNotContain(cuDan);
		this.mockMvc.perform(them(this.bqlA, maCuDan, sdt.substring(0, 4) + " " + sdt.substring(4)))
			.andExpect(status().isCreated());
		assertThat(tim(this.bqlA)).contains(cuDan);
	}

	List<String> luaChon(String token, String q) throws Exception {
		MvcResult r = this.mockMvc
			.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
				.get("/api/v1/residency-records/resident-options")
				.param("q", q)
				.cookie(new jakarta.servlet.http.Cookie("access_token", token)))
			.andExpect(status().isOk())
			.andReturn();
		List<String> ma = new ArrayList<>();
		JSON.readTree(r.getResponse().getContentAsString())
			.get("data")
			.forEach((it) -> ma.add(it.get("maCuDan").asString()));
		return ma;
	}

	org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder them(String token, String maCuDan,
			String dinhDanh) {
		java.util.Map<String, Object> body = new java.util.LinkedHashMap<>();
		body.put("maCanHo", "A-0201");
		body.put("maCuDan", maCuDan);
		body.put("vaiTroCuTru", "Khách thuê");
		body.put("tinhTrangCuTru", "Thường trú");
		body.put("ngayBatDau", "2031-01-01");
		if (dinhDanh != null) {
			body.put("dinhDanhXacNhan", dinhDanh);
		}
		return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/residency-records")
			.header("X-Requested-With", "XMLHttpRequest")
			.contentType("application/json")
			.content(JSON.writeValueAsString(body))
			.cookie(new jakarta.servlet.http.Cookie("access_token", token));
	}

	// AC-13: đặt lại mật khẩu chạy đua với việc hủy hồ sơ Chờ xác minh duy nhất ở tòa A
	@Test
	void datLaiMatKhauChayDuaVoiHuyHoSoHoacXongHoacNotFound() throws Exception {
		String cuDan = cuDanMoi();
		hoSo(cuDan, "A-0101", "Chờ xác minh");
		String maCuDan = this.jdbc.queryForObject("SELECT ma_cu_dan FROM cu_dan WHERE ma_nguoi_dung = ?", String.class,
				cuDan);
		java.util.concurrent.CyclicBarrier hang = new java.util.concurrent.CyclicBarrier(2);
		java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
		try {
			var datLai = pool.submit(() -> {
				hang.await();
				return this.mockMvc.perform(TaiKhoanApi.datLai(this.bqlA, cuDan)).andReturn().getResponse().getStatus();
			});
			var huy = pool.submit(() -> {
				hang.await();
				return this.jdbc.update(
						"UPDATE ho_so_cu_tru SET trang_thai_ho_so = 'Đã hủy', ma_nvbql_xac_minh = NULL WHERE ma_cu_dan = ?",
						maCuDan);
			});
			huy.get(20, java.util.concurrent.TimeUnit.SECONDS);
			assertThat(datLai.get(20, java.util.concurrent.TimeUnit.SECONDS)).isIn(200, 404);
		}
		finally {
			pool.shutdownNow();
		}
	}

}
