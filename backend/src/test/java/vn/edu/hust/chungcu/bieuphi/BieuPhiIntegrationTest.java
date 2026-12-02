package vn.edu.hust.chungcu.bieuphi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.bieuphi.service.BieuPhiApDungService;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * API biểu phí dịch vụ (spec 0023, AC-3 đến AC-11). Giờ giả là 15/06/2040 để các dòng thử
 * (từ 2038 trở đi) không lẫn với dòng mẫu của seed; dọn xong dữ liệu seed giữ nguyên.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class BieuPhiIntegrationTest {

	private static final String BQL = "0900000002";

	private static final String KE_TOAN = "0900000004";

	private static final String BQT = "0900000006";

	private static final String CU_DAN = "0900000007";

	private static final String KY_THUAT = "0900000003";

	private static final String BAO_VE = "0900000005";

	private static final String ADMIN = "0900000001";

	private static final Instant GIUA_THANG_6 = Instant.parse("2040-06-15T03:00:00Z");

	private static final String BAC_DIEN = "[{\"denMuc\":50,\"donGia\":1900},{\"denMuc\":100,\"donGia\":2000},"
			+ "{\"donGia\":2300}]";

	private static final JsonMapper JSON = JsonMapper.builder().build();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@Autowired
	BieuPhiApDungService apDung;

	AuthApi auth;

	NhatKyDb nhatKy;

	String keToan;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.clock.set(GIUA_THANG_6);
		this.auth = new AuthApi(this.mockMvc);
		this.nhatKy = new NhatKyDb(this.jdbc);
		this.keToan = this.auth.accessToken(KE_TOAN);
		don();
	}

	@AfterEach
	void tearDown() {
		don();
		this.clock.reset();
	}

	private void don() {
		this.jdbc.update("DELETE FROM bac_gia_bieu_phi WHERE ma_bieu_phi IN "
				+ "(SELECT ma_bieu_phi FROM bieu_phi_dich_vu WHERE ngay_hieu_luc >= DATE '2038-01-01')");
		this.jdbc.update("DELETE FROM bieu_phi_dich_vu WHERE ngay_hieu_luc >= DATE '2038-01-01'");
	}

	private ResultActions banHanh(String token, String body) throws Exception {
		return this.mockMvc.perform(duongGhi(post("/api/v1/service-tariffs"), token, body));
	}

	private static MockHttpServletRequestBuilder duongGhi(MockHttpServletRequestBuilder req, String token,
			String body) {
		MockHttpServletRequestBuilder r = req.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token));
		return (body != null) ? r.contentType(MediaType.APPLICATION_JSON).content(body.getBytes(StandardCharsets.UTF_8))
				: r;
	}

	private ResultActions huy(String token, String ma, String body) throws Exception {
		return this.mockMvc.perform(duongGhi(post("/api/v1/service-tariffs/" + ma + "/cancel"), token, body));
	}

	private ResultActions xem(String token, String duongDan) throws Exception {
		return this.mockMvc.perform(get(duongDan).cookie(new Cookie("access_token", token)));
	}

	private static String donGia(String khoan, String thang, long gia) {
		return "{\"khoan\":\"%s\",\"thangHieuLuc\":\"%s\",\"donGia\":%d}".formatted(khoan, thang, gia);
	}

	private static String bac(String khoan, String thang, String bac) {
		return "{\"khoan\":\"%s\",\"thangHieuLuc\":\"%s\",\"bacGia\":%s}".formatted(khoan, thang, bac);
	}

	private String taoMa(String body) throws Exception {
		MvcResult kq = banHanh(this.keToan, body).andExpect(status().isCreated()).andReturn();
		return JSON.readTree(kq.getResponse().getContentAsString(StandardCharsets.UTF_8))
			.at("/data/maBieuPhi")
			.asString();
	}

	private JsonNode khoanTrong(String token, String khoan) throws Exception {
		MvcResult kq = xem(token, "/api/v1/service-tariffs").andExpect(status().isOk()).andReturn();
		for (JsonNode k : JSON.readTree(kq.getResponse().getContentAsString(StandardCharsets.UTF_8))
			.at("/data/khoan")) {
			if (khoan.equals(k.get("khoan").asString())) {
				return k;
			}
		}
		throw new AssertionError("Không có khoản " + khoan);
	}

	// AC-3, AC-5, AC-11
	@Test
	void banHanhDonGiaVaBacRoiXemDanhMuc() throws Exception {
		MvcResult xeMay = banHanh(this.keToan,
				donGia("GUI_XE_MAY", "2040-07", 120000).replace("}", ",\"canCu\":\"Quyết định 01\"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.message").value("Ban hành biểu phí dịch vụ thành công"))
			.andExpect(jsonPath("$.data.khoan").value("GUI_XE_MAY"))
			.andExpect(jsonPath("$.data.tenBieuPhi").value("Phí gửi xe máy"))
			.andExpect(jsonPath("$.data.donViTinh").value("xe"))
			.andExpect(jsonPath("$.data.thangHieuLuc").value("2040-07"))
			.andExpect(jsonPath("$.data.donGia").value(120000))
			.andExpect(jsonPath("$.data.bacGia", hasSize(0)))
			.andExpect(jsonPath("$.data.trangThai").value("Sắp áp dụng"))
			.andExpect(jsonPath("$.data.coTheHuy").value(true))
			.andExpect(jsonPath("$.data.hoTenNguoiBanHanh").value("Phạm Kế Toán"))
			.andExpect(jsonPath("$.data.canCu").value("Quyết định 01"))
			.andReturn();
		assertThat(xeMay.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("\"donGia\":120000,")
			.doesNotContain("120000.0");
		String maDien = taoMa(bac("DIEN", "2040-06", BAC_DIEN));
		banHanh(this.keToan, bac("DIEN", "2040-08", BAC_DIEN)).andExpect(status().isCreated());
		JsonNode dien = khoanTrong(this.keToan, "DIEN");
		assertThat(dien.at("/dangApDung/maBieuPhi").asString()).isEqualTo(maDien);
		assertThat(dien.at("/dangApDung/trangThai").asString()).isEqualTo("Đang áp dụng");
		assertThat(dien.get("kieuGia").asString()).isEqualTo("BAC_GIA");
		assertThat(dien.at("/dangApDung/donGia").isNull()).isTrue();
		assertThat(dien.at("/dangApDung/bacGia").valueStream().map(b -> b.get("tuMuc").asLong()).toList())
			.containsExactly(0L, 50L, 100L);
		assertThat(dien.at("/dangApDung/bacGia/2/denMuc").isNull()).isTrue();
		assertThat(dien.get("sapApDung")).hasSize(1);
		JsonNode may = khoanTrong(this.keToan, "GUI_XE_MAY");
		assertThat(may.get("sapApDung")).hasSize(1);
		assertThat(may.get("loaiPhuongTien").asString()).isEqualTo("Xe máy");
		// Nhật ký: một dòng mỗi lần ban hành, chi tiết không có trường null
		List<Map<String, Object>> nk = this.nhatKy.theoDoiTuong("BieuPhi:" + maDien);
		assertThat(nk).hasSize(1);
		assertThat(nk.get(0).get("loai_thao_tac")).isEqualTo("BIEUPHI_BAN_HANH");
		JsonNode chiTiet = NhatKyDb.chiTiet(nk.get(0));
		assertThat(chiTiet.get("khoan").asString()).isEqualTo("DIEN");
		assertThat(chiTiet.get("thangHieuLuc").asString()).isEqualTo("2040-06");
		assertThat(chiTiet.get("bacGia")).hasSize(3);
		assertThat(chiTiet.has("donGia")).isFalse();
		assertThat(chiTiet.has("lyDo")).isFalse();
		assertThat(chiTiet.get("bacGia").get(2).has("denMuc")).isFalse();
	}

	// AC-3: góc nhìn
	@Test
	void banQuanTriVaCuDanXemDanhMucNhungKhongThayNguoiThucHien() throws Exception {
		taoMa(donGia("PHI_QUAN_LY", "2040-06", 9500).replace("}", ",\"canCu\":\"Nghị quyết\"}"));
		for (String vaiTro : List.of(BQT, CU_DAN)) {
			String token = this.auth.accessToken(vaiTro);
			JsonNode k = khoanTrong(token, "PHI_QUAN_LY").get("dangApDung");
			assertThat(k.get("donGia").asLong()).isEqualTo(9500L);
			assertThat(k.get("canCu").asString()).isEqualTo("Nghị quyết");
			assertThat(k.get("coTheHuy").asBoolean()).isFalse();
			for (String truong : List.of("maKeToanBanHanh", "hoTenNguoiBanHanh", "lyDoHuy", "huyLuc",
					"hoTenNguoiHuy")) {
				assertThat(k.get(truong).isNull()).as(truong).isTrue();
			}
		}
		JsonNode bql = khoanTrong(this.auth.accessToken(BQL), "PHI_QUAN_LY").get("dangApDung");
		assertThat(bql.get("hoTenNguoiBanHanh").asString()).isEqualTo("Phạm Kế Toán");
		assertThat(bql.get("coTheHuy").asBoolean()).isFalse();
		xem(this.keToan, "/api/v1/service-tariffs").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Tra cứu danh mục biểu phí dịch vụ thành công"))
			.andExpect(jsonPath("$.data.khoan", hasSize(7)))
			.andExpect(jsonPath("$.data.ngayTraCuu").value("2040-06-15"))
			.andExpect(jsonPath("$.data.thangHienTai").value("2040-06"))
			.andExpect(jsonPath("$.data.khoan[0].khoan").value("PHI_QUAN_LY"))
			.andExpect(jsonPath("$.data.khoan[6].khoan").value("NUOC"));
	}

	// AC-5: 422 và 409, rồi hủy bản đó thì ban hành lại được
	@Test
	void thangDaQuaTrungThangVaBanHanhLaiSauKhiHuy() throws Exception {
		banHanh(this.keToan, donGia("PHI_QUAN_LY", "2040-05", 1)).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("BIEUPHI_THANG_DA_QUA"))
			.andExpect(jsonPath("$.message").value("Tháng hiệu lực phải từ tháng 06/2040 trở đi"))
			.andExpect(jsonPath("$.errors[0].field").value("thangHieuLuc"));
		String ma = taoMa(donGia("PHI_QUAN_LY", "2040-08", 1000));
		banHanh(this.keToan, donGia("PHI_QUAN_LY", "2040-08", 2000)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("BIEUPHI_TRUNG_THANG"))
			.andExpect(jsonPath("$.message")
				.value("Khoản phí này đã có biểu phí bắt đầu từ tháng 08/2040. Hãy hủy bản đó trước nếu muốn thay"))
			.andExpect(jsonPath("$.errors[0].field").value("thangHieuLuc"));
		huy(this.keToan, ma, "{\"lyDo\":\"Nhập nhầm\"}").andExpect(status().isOk());
		banHanh(this.keToan, donGia("PHI_QUAN_LY", "2040-08", 2000)).andExpect(status().isCreated());
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM bieu_phi_dich_vu WHERE ngay_hieu_luc = DATE '2040-08-01'", Integer.class))
			.isEqualTo(2);
	}

	// AC-6: body và thứ tự lỗi
	@Test
	void bodyKhongHopLeVaLoiNhapRaVoiMaVaThuTuDung() throws Exception {
		for (String body : List.of("", "[]", "5", "{\"khoan\":", "\"x\"")) {
			banHanh(this.keToan, body).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"))
				.andExpect(jsonPath("$.errors", hasSize(0)));
		}
		this.mockMvc
			.perform(post("/api/v1/service-tariffs").header("X-Requested-With", "XMLHttpRequest")
				.cookie(new Cookie("access_token", this.keToan)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
		banHanh(this.keToan,
				bac("DIEN", "2040-07", "[{\"denMuc\":50,\"donGia\":1},{\"denMuc\":50,\"donGia\":-1},{\"donGia\":2}]")
					.replace("}", ",\"canCu\":1}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("bacGia[1].denMuc"))
			.andExpect(jsonPath("$.errors[1].field").value("bacGia[1].donGia"))
			.andExpect(jsonPath("$.errors[2].field").value("canCu"));
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM bieu_phi_dich_vu WHERE ngay_hieu_luc >= DATE '2038-01-01'", Integer.class))
			.isZero();
	}

	// AC-7, AC-2
	@Test
	void haiRequestCungKhoanCungThangChoDungMot201VaMot409() throws Exception {
		List<MvcResult> kq = AuthApi.songSong(this.mockMvc,
				duongGhi(post("/api/v1/service-tariffs"), this.keToan,
						bac("NUOC", "2040-09", "[{\"denMuc\":10,\"donGia\":9000},{\"donGia\":11000}]")),
				duongGhi(post("/api/v1/service-tariffs"), this.keToan,
						bac("NUOC", "2040-09", "[{\"denMuc\":10,\"donGia\":9000},{\"donGia\":11000}]")));
		assertThat(kq).extracting(r -> r.getResponse().getStatus()).containsExactlyInAnyOrder(201, 409);
		MvcResult thua = kq.stream().filter(r -> r.getResponse().getStatus() == 409).findFirst().orElseThrow();
		assertThat(JSON.readTree(thua.getResponse().getContentAsString(StandardCharsets.UTF_8))
			.get("errorCode")
			.asString()).isEqualTo("BIEUPHI_TRUNG_THANG");
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM bieu_phi_dich_vu WHERE ngay_hieu_luc = DATE '2040-09-01'", Integer.class))
			.isEqualTo(1);
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM bac_gia_bieu_phi b WHERE NOT EXISTS
				(SELECT 1 FROM bieu_phi_dich_vu v WHERE v.ma_bieu_phi = b.ma_bieu_phi)""", Integer.class)).isZero();
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM bac_gia_bieu_phi b JOIN bieu_phi_dich_vu v USING (ma_bieu_phi)
				WHERE v.ngay_hieu_luc = DATE '2040-09-01'""", Integer.class)).isEqualTo(2);
	}

	// AC-8, AC-9, AC-11
	@Test
	void huyTheoRanhGioiThangHienTai() throws Exception {
		this.clock.set(Instant.parse("2040-04-10T03:00:00Z"));
		String thang4 = taoMa(bac("DIEN", "2040-04", BAC_DIEN));
		this.clock.set(GIUA_THANG_6);
		String thang6 = taoMa(bac("DIEN", "2040-06", "[{\"donGia\":3000}]"));
		assertThat(khoanTrong(this.keToan, "DIEN").at("/dangApDung/maBieuPhi").asString()).isEqualTo(thang6);
		huy(this.keToan, thang6.toLowerCase(), "{\"lyDo\":\"  Nhập nhầm tháng \"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Hủy biểu phí dịch vụ thành công"))
			.andExpect(jsonPath("$.data.trangThai").value("Đã hủy"))
			.andExpect(jsonPath("$.data.coTheHuy").value(false))
			.andExpect(jsonPath("$.data.lyDoHuy").value("Nhập nhầm tháng"))
			.andExpect(jsonPath("$.data.hoTenNguoiHuy").value("Phạm Kế Toán"))
			.andExpect(jsonPath("$.data.bacGia", hasSize(1)));
		// Bản liền trước áp dụng lại cho tháng hiện tại; dòng bậc của bản hủy vẫn còn
		assertThat(khoanTrong(this.keToan, "DIEN").at("/dangApDung/maBieuPhi").asString()).isEqualTo(thang4);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM bac_gia_bieu_phi WHERE ma_bieu_phi = ?",
				Integer.class, thang6))
			.isEqualTo(1);
		huy(this.keToan, thang6, "{\"lyDo\":\"Lần hai\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("BIEUPHI_DA_HUY"))
			.andExpect(jsonPath("$.message").value("Biểu phí này đã bị hủy trước đó"));
		huy(this.keToan, thang4, "{\"lyDo\":\"Muộn rồi\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("BIEUPHI_DA_KHOA"))
			.andExpect(jsonPath("$.message").value("Biểu phí đã áp dụng cho tháng đã qua nên không thể hủy"));
		huy(this.keToan, thang4, "{}").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("lyDo"))
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng nhập lý do hủy"));
		huy(this.keToan, "BP99999999", "{\"lyDo\":\"x\"}").andExpect(status().isNotFound());
		huy(this.keToan, "khong-phai-ma", "{\"lyDo\":\"x\"}").andExpect(status().isNotFound());
		List<Map<String, Object>> nk = this.nhatKy.theoDoiTuong("BieuPhi:" + thang6);
		assertThat(nk).extracting(d -> d.get("loai_thao_tac")).containsExactly("BIEUPHI_BAN_HANH", "BIEUPHI_HUY");
		JsonNode chiTiet = NhatKyDb.chiTiet(nk.get(1));
		assertThat(chiTiet.get("lyDo").asString()).isEqualTo("Nhập nhầm tháng");
		assertThat(chiTiet.get("thangHieuLuc").asString()).isEqualTo("2040-06");
		assertThat(chiTiet.has("bacGia")).isFalse();
		assertThat(this.nhatKy.theoDoiTuong("BieuPhi:" + thang4)).hasSize(1);
	}

	// AC-8: sang tháng mới thì bản vừa hủy được trở thành không hủy được
	@Test
	void doiClockSangThangSauThiBanThangTruocBiKhoa() throws Exception {
		String ma = taoMa(donGia("GUI_XE_DAP", "2040-06", 0));
		this.clock.set(Instant.parse("2040-07-01T00:30:00+07:00"));
		this.keToan = this.auth.accessToken(KE_TOAN);
		huy(this.keToan, ma, "{\"lyDo\":\"Muộn\"}").andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("BIEUPHI_DA_KHOA"));
		assertThat(this.jdbc.queryForObject("SELECT trang_thai_hieu_luc FROM bieu_phi_dich_vu WHERE ma_bieu_phi = ?",
				String.class, ma))
			.isEqualTo("Đã ban hành");
		// Xe đạp giá 0 là có cấu hình
		assertThat(this.apDung.choThang(YearMonth.of(2040, 7)).giaTheoKhoan().get(KhoanBieuPhi.GUI_XE_DAP).donGia())
			.isZero();
	}

	// AC-10
	@Test
	void choThangTraDungPhienBanTheoTung() throws Exception {
		String thang6 = taoMa(donGia("PHI_QUAN_LY", "2040-06", 8000));
		String thang8 = taoMa(donGia("PHI_QUAN_LY", "2040-08", 9000));
		String dien = taoMa(bac("DIEN", "2040-06", BAC_DIEN));
		var gia6 = this.apDung.choThang(YearMonth.of(2040, 6));
		assertThat(gia6.thang()).isEqualTo(YearMonth.of(2040, 6));
		assertThat(gia6.giaTheoKhoan().get(KhoanBieuPhi.PHI_QUAN_LY).maBieuPhi()).isEqualTo(thang6);
		assertThat(this.apDung.choThang(YearMonth.of(2040, 7)).giaTheoKhoan().get(KhoanBieuPhi.PHI_QUAN_LY).maBieuPhi())
			.isEqualTo(thang6);
		assertThat(this.apDung.choThang(YearMonth.of(2040, 8)).giaTheoKhoan().get(KhoanBieuPhi.PHI_QUAN_LY).donGia())
			.isEqualTo(9000L);
		assertThat(this.apDung.choThang(YearMonth.of(2040, 8)).giaTheoKhoan().get(KhoanBieuPhi.PHI_QUAN_LY).maBieuPhi())
			.isEqualTo(thang8);
		var d = gia6.giaTheoKhoan().get(KhoanBieuPhi.DIEN);
		assertThat(d.maBieuPhi()).isEqualTo(dien);
		assertThat(d.donGia()).isNull();
		assertThat(d.bacGia()).extracting("tuMuc", "denMuc", "donGia")
			.containsExactly(org.assertj.core.groups.Tuple.tuple(0L, 50, 1900L),
					org.assertj.core.groups.Tuple.tuple(50L, 100, 2000L),
					org.assertj.core.groups.Tuple.tuple(100L, null, 2300L));
		assertThat(this.apDung.choThang(YearMonth.of(2025, 12)).giaTheoKhoan()).doesNotContainKey(KhoanBieuPhi.DIEN)
			.isNotNull();
	}

	// AC-4
	@Test
	void lichSuLocPhanTrangVaThuTuCoDinh() throws Exception {
		String a = taoMa(donGia("GUI_XE_MAY", "2040-07", 100));
		String b = taoMa(donGia("GUI_XE_MAY", "2040-09", 300));
		String c = taoMa(donGia("GUI_XE_O_TO", "2040-08", 200));
		huy(this.keToan, a, "{\"lyDo\":\"Sai giá\"}").andExpect(status().isOk());
		xem(this.keToan, "/api/v1/service-tariffs/history?page=1&size=2")

			.andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Tra cứu lịch sử biểu phí dịch vụ thành công"))
			.andExpect(jsonPath("$.data.totalItems").value(3 + this.jdbc.queryForObject(
					"SELECT count(*) FROM bieu_phi_dich_vu WHERE ngay_hieu_luc < DATE '2038-01-01'", Integer.class)))
			.andExpect(jsonPath("$.data.items[0].maBieuPhi").value(b))
			.andExpect(jsonPath("$.data.items[1].maBieuPhi").value(c));
		xem(this.keToan, "/api/v1/service-tariffs/history?khoan=gui_xe_may&size=10").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(2 + this.jdbc.queryForObject(
					"SELECT count(*) FROM bieu_phi_dich_vu WHERE loai_phuong_tien = 'Xe máy' AND ngay_hieu_luc < DATE '2038-01-01'",
					Integer.class)))
			.andExpect(jsonPath("$.data.items[0].maBieuPhi").value(b))
			.andExpect(jsonPath("$.data.items[0].trangThai").value("Sắp áp dụng"))
			.andExpect(jsonPath("$.data.items[1].maBieuPhi").value(a))
			.andExpect(jsonPath("$.data.items[1].trangThai").value("Đã hủy"))
			.andExpect(jsonPath("$.data.items[1].lyDoHuy").value("Sai giá"))
			.andExpect(jsonPath("$.data.items[1].hoTenNguoiHuy").value("Phạm Kế Toán"));
		xem(this.auth.accessToken(BQL), "/api/v1/service-tariffs/history?khoan=GUI_XE_MAY").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[1].hoTenNguoiBanHanh").value("Phạm Kế Toán"))
			.andExpect(jsonPath("$.data.items[0].coTheHuy").value(false));
		xem(this.keToan, "/api/v1/service-tariffs/history?khoan=&size=1").andExpect(status().isOk());
		this.mockMvc
			.perform(get("/api/v1/service-tariffs/history").param("khoan", "  ")
				.param("size", "1")
				.cookie(new Cookie("access_token", this.keToan)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items", hasSize(1)));
		xem(this.keToan, "/api/v1/service-tariffs/history?khoan=XE_TAI&page=0&size=101")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[0].field").value("khoan"))
			.andExpect(jsonPath("$.errors[0].message").value("Khoản phí không hợp lệ"))
			.andExpect(jsonPath("$.errors[1].field").value("page"))
			.andExpect(jsonPath("$.errors[2].field").value("size"));
	}

	// AC-3, AC-4, AC-5, AC-8: quyền
	@Test
	void phanQuyenTheoVaiTro() throws Exception {
		String ma = taoMa(donGia("PHI_QUAN_LY", "2040-07", 1));
		for (String vaiTro : List.of(KY_THUAT, BAO_VE, ADMIN)) {
			xem(this.auth.accessToken(vaiTro), "/api/v1/service-tariffs").andExpect(status().isForbidden());
		}
		for (String vaiTro : List.of(BQT, CU_DAN)) {
			xem(this.auth.accessToken(vaiTro), "/api/v1/service-tariffs/history").andExpect(status().isForbidden());
		}
		for (String vaiTro : List.of(BQL, BQT, CU_DAN, KY_THUAT, BAO_VE, ADMIN)) {
			String token = this.auth.accessToken(vaiTro);
			banHanh(token, donGia("PHI_QUAN_LY", "2040-10", 1)).andExpect(status().isForbidden());
			huy(token, ma, "{\"lyDo\":\"x\"}").andExpect(status().isForbidden());
		}
		this.mockMvc.perform(get("/api/v1/service-tariffs")).andExpect(status().isUnauthorized());
		assertThat(this.jdbc.queryForObject("SELECT trang_thai_hieu_luc FROM bieu_phi_dich_vu WHERE ma_bieu_phi = ?",
				String.class, ma))
			.isEqualTo("Đã ban hành");
		assertThat(this.nhatKy.theoDoiTuong("BieuPhi:" + ma)).hasSize(1);
	}

	// AC-3: không thấy bản đã hủy ngoài góc nhìn nhân viên tài chính
	@Test
	void cuDanKhongThayBanDaHuy() throws Exception {
		String ma = taoMa(donGia("PHI_QUAN_LY", "2040-07", 5));
		huy(this.keToan, ma, "{\"lyDo\":\"Sai\"}").andExpect(status().isOk());
		JsonNode k = khoanTrong(this.auth.accessToken(CU_DAN), "PHI_QUAN_LY");
		assertThat(k.get("sapApDung")).isEmpty();
		xem(this.auth.accessToken(CU_DAN), "/api/v1/service-tariffs")
			.andExpect(jsonPath("$.data.khoan[0].sapApDung").value(org.hamcrest.Matchers.not(nullValue())));
	}

}
