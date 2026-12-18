package vn.edu.hust.chungcu.hotro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.GreenMailUtil;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.GreenMailTestConfiguration;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;
import vn.edu.hust.chungcu.auth.QuenMatKhauThu;
import vn.edu.hust.chungcu.common.config.AsyncConfig;

/**
 * API phiếu yêu cầu hỗ trợ (spec 0038, AC-1 đến AC-9) trên PostgreSQL thật. Mỗi test tạo
 * tòa thử có mã bắt đầu bằng {@code T}; BQL seed {@code 0900000002} được gán tòa đó khi
 * tạo. Cư dân seed {@code 0900000007} ở căn thử; dọn xong thì dữ liệu seed giữ nguyên.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class, GreenMailTestConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class PhieuHoTroIntegrationTest {

	private static final String BQL = "0900000002";

	private static final String KY_THUAT = "0900000003";

	private static final String KE_TOAN = "0900000004";

	private static final String BQT_CU_DAN = "0900000006";

	private static final String CU_DAN = "0900000007";

	private static final String BQL_TOA_B = "0900000011";

	private static final String KY_THUAT_TOA_B = "0900000012";

	private static final String MO_TA_RIENG_TU = "bong den hanh lang tang mot bi hong tu hom qua";

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final AtomicInteger DEM = new AtomicInteger();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@Autowired
	GreenMail greenMail;

	@Autowired
	@Qualifier(AsyncConfig.EMAIL_EXECUTOR)
	ThreadPoolTaskExecutor emailExecutor;

	AuthApi auth;

	String bql;

	String toi;

	String hangXom;

	String maToa;

	String maCan;

	@BeforeEach
	void setUp() throws Exception {
		this.clock.reset();
		KhoaTamTestSupport.datLai(this.jdbc);
		QuenMatKhauThu.datLai(this.jdbc, this.greenMail, this.emailExecutor);
		this.auth = new AuthApi(this.mockMvc);
		this.bql = this.auth.accessToken(BQL);
		this.maCan = taoCan();
		this.maToa = this.maCan.substring(0, this.maCan.indexOf("-0101"));
		choO(CU_DAN, this.maCan);
		this.toi = this.auth.accessToken(CU_DAN);
		this.hangXom = this.auth.accessToken(BQT_CU_DAN);
	}

	@AfterEach
	void tearDown() throws Exception {
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		this.jdbc.update("DELETE FROM lich_su_phieu_ho_tro WHERE ma_ticket IN "
				+ "(SELECT ma_ticket FROM phieu_yeu_cau_ho_tro WHERE ma_can_ho LIKE 'T%')");
		this.jdbc.update("DELETE FROM phieu_yeu_cau_ho_tro WHERE ma_can_ho LIKE 'T%'");
		this.jdbc.update("DELETE FROM ho_so_cu_tru WHERE ma_can_ho LIKE 'T%'");
		this.jdbc.update("DELETE FROM can_ho WHERE ma_tang LIKE 'T%'");
		this.jdbc.update("DELETE FROM tang WHERE ma_toa_nha LIKE 'T%'");
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_toa_nha LIKE 'T%'");
		this.jdbc.update("DELETE FROM toa_nha WHERE ma_toa_nha LIKE 'T%'");
		this.jdbc.update("UPDATE nguoi_dung_he_thong SET trang_thai_tai_khoan = 'Hoạt động' WHERE so_dien_thoai = ?",
				BQL);
		this.clock.reset();
	}

	// AC-1, AC-4, AC-8, AC-9
	@Test
	void guiPhieuGhiPhieuLichSuVaBaoBql() throws Exception {
		Map<String, Object> body = hopLe();
		body.put("mucDoUuTien", "Khẩn cấp");
		body.put("viTri", "   ");
		MvcResult kq = gui(post("/api/v1/support-tickets"), this.toi, body).andExpect(status().isCreated())
			.andExpect(jsonPath("$.message").value("Gửi phiếu yêu cầu hỗ trợ thành công"))
			.andExpect(jsonPath("$.data.maTicket").value(org.hamcrest.Matchers.matchesPattern("TK[0-9]{8}")))
			.andExpect(jsonPath("$.data.trangThai").value("Chờ tiếp nhận"))
			.andExpect(jsonPath("$.data.mucDoUuTien").value("Trung bình"))
			.andExpect(jsonPath("$.data.maToaNha").value(this.maToa))
			.andExpect(jsonPath("$.data.viTri").value(nullValue()))
			.andExpect(jsonPath("$.data.kyThuatVien").value(nullValue()))
			.andExpect(jsonPath("$.data.hanHoanThanhSla").value(nullValue()))
			.andExpect(jsonPath("$.data.dongThoiGian", hasSize(1)))
			.andExpect(jsonPath("$.data.dongThoiGian[0].trangThai").value("Chờ tiếp nhận"))
			.andExpect(jsonPath("$.data.dongThoiGian[0].nguoiThucHien").value("Cư dân " + hoTen(CU_DAN)))
			.andReturn();
		String ma = JSON.readTree(kq.getResponse().getContentAsString()).get("data").get("maTicket").asString();

		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM phieu_yeu_cau_ho_tro WHERE ma_can_ho = ?",
				Integer.class, this.maCan))
			.isEqualTo(1);
		Map<String, Object> dong = this.jdbc
			.queryForMap("SELECT l.thoi_diem = p.thoi_gian_gui AS khop, l.trang_thai, p.muc_do_uu_tien, p.vi_tri "
					+ "FROM lich_su_phieu_ho_tro l JOIN phieu_yeu_cau_ho_tro p USING (ma_ticket) WHERE ma_ticket = ?",
					ma);
		assertThat(dong.get("khop")).isEqualTo(true);
		assertThat(dong.get("trang_thai")).isEqualTo("Chờ tiếp nhận");
		assertThat(dong.get("muc_do_uu_tien")).isEqualTo("Trung bình");
		assertThat(dong.get("vi_tri")).isNull();

		assertThat(this.greenMail.waitForIncomingEmail(10_000, 1)).isTrue();
		MimeMessage thu = this.greenMail.getReceivedMessages()[0];
		assertThat(thu.getAllRecipients()[0].toString()).isEqualTo("bql@chungcu.test");
		assertThat(thu.getSubject()).contains(ma);
		String noiDung = GreenMailUtil.getWholeMessage(thu);
		assertThat(noiDung).contains("/phieu-ho-tro/" + ma).doesNotContain(MO_TA_RIENG_TU);
	}

	// AC-2
	@Test
	void duLieuSaiTraLoiTheoThuTuVaKhongGhiGi() throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("maCanHo", this.maCan);
		body.put("phanLoaiSuCo", "Khác");
		body.put("tieuDe", "  ");
		body.put("moTaChiTiet", "ngắn");
		body.put("viTri", "x".repeat(201));
		gui(post("/api/v1/support-tickets"), this.toi, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[*].field", contains("phanLoaiSuCo", "tieuDe", "moTaChiTiet", "viTri")))
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn phân loại hợp lệ"))
			.andExpect(jsonPath("$.errors[1].message").value("Vui lòng nhập tiêu đề"))
			.andExpect(jsonPath("$.errors[2].message").value("Mô tả dài từ 10 đến 4000 ký tự"))
			.andExpect(jsonPath("$.errors[3].message").value("Vị trí dài tối đa 200 ký tự"));
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM phieu_yeu_cau_ho_tro WHERE ma_can_ho = ?",
				Integer.class, this.maCan))
			.isZero();
	}

	// AC-3
	@Test
	void guiChoCanNgoaiPhamViTra404() throws Exception {
		Map<String, Object> body = hopLe();
		body.put("maCanHo", this.maCan);
		gui(post("/api/v1/support-tickets"), this.hangXom, body).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.errorCode").value("NOT_FOUND"))
			.andExpect(jsonPath("$.message").value("Không tìm thấy dữ liệu yêu cầu"));
		body.put("maCanHo", "KHONGCO-0101");
		gui(post("/api/v1/support-tickets"), this.toi, body).andExpect(status().isNotFound());
		gui(post("/api/v1/support-tickets"), this.auth.accessToken(KE_TOAN), body).andExpect(status().isForbidden());
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM lich_su_phieu_ho_tro l JOIN phieu_yeu_cau_ho_tro p "
				+ "USING (ma_ticket) WHERE p.ma_can_ho LIKE 'T%'", Integer.class))
			.isZero();
	}

	// AC-7
	@Test
	void chiTietTheoPhamViTungVaiTro() throws Exception {
		String ma = guiPhieu();
		String duongDan = "/api/v1/support-tickets/" + ma;
		gui(get(duongDan), this.toi, null).andExpect(status().isOk());
		gui(get(duongDan), this.bql, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.dongThoiGian[0].nguoiThucHien").value("Cư dân " + hoTen(CU_DAN)));
		this.jdbc.update(
				"INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha, gan_luc) "
						+ "SELECT ma_nguoi_dung, ?, now() FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?",
				this.maToa, KY_THUAT);
		gui(get(duongDan), this.auth.accessToken(KY_THUAT), null).andExpect(status().isOk());
		// Ngoài phạm vi, không tồn tại và sai dạng đều cùng 404
		gui(get(duongDan), this.hangXom, null).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.message").value("Không tìm thấy dữ liệu yêu cầu"));
		gui(get(duongDan), this.auth.accessToken(BQL_TOA_B), null).andExpect(status().isNotFound());
		gui(get(duongDan), this.auth.accessToken(KY_THUAT_TOA_B), null).andExpect(status().isNotFound());
		gui(get("/api/v1/support-tickets/TK99999999"), this.toi, null).andExpect(status().isNotFound());
		gui(get("/api/v1/support-tickets/abc"), this.toi, null).andExpect(status().isNotFound());
		gui(get(duongDan), this.auth.accessToken(KE_TOAN), null).andExpect(status().isForbidden());
	}

	// AC-9
	@Test
	void nhanBuocTheoVaiTroNguoiThucHien() throws Exception {
		String ma = guiPhieu();
		String bqlNguoi = nguoiDung(BQL);
		String ktNguoi = nguoiDung(KY_THUAT);
		String keToanNguoi = nguoiDung(KE_TOAN);
		this.jdbc.update("INSERT INTO lich_su_phieu_ho_tro (ma_ticket, trang_thai, thoi_diem, ma_nguoi_thuc_hien) "
				+ "VALUES (?, 'Đã giao việc', now() + interval '1 minute', ?), "
				+ "(?, 'Đang xử lý', now() + interval '2 minute', ?), (?, 'Đã hoàn thành', now() + interval '3 minute', ?)",
				ma, bqlNguoi, ma, ktNguoi, ma, keToanNguoi);
		gui(get("/api/v1/support-tickets/" + ma), this.bql, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.dongThoiGian[*].nguoiThucHien",
					contains("Cư dân " + hoTen(CU_DAN), "Ban quản lý", "Kỹ thuật viên", "Nhân viên vận hành")));
	}

	// AC-5, AC-5a, AC-6
	@Test
	void danhSachCuaCanGomPhieuNguoiNhaVaLocTrangThai() throws Exception {
		choO(BQT_CU_DAN, this.maCan);
		String cu = guiPhieu(this.toi);
		String moi = guiPhieu(this.hangXom);
		this.jdbc.update("UPDATE phieu_yeu_cau_ho_tro SET thoi_gian_gui = thoi_gian_gui - interval '1 hour', "
				+ "trang_thai_ticket = 'Đang xử lý' WHERE ma_ticket = ?", cu);
		String duongDan = "/api/v1/resident/support-tickets";
		gui(get(duongDan), this.toi, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[*].maTicket", contains(moi, cu)))
			.andExpect(jsonPath("$.data.items[0].nguoiGui").value(hoTen(BQT_CU_DAN)))
			.andExpect(jsonPath("$.data.totalItems").value(2));
		gui(get(duongDan + "?trangThai=Đang xử lý"), this.toi, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[*].maTicket", contains(cu)));
		gui(get(duongDan + "?trangThai=Sai&page=0"), this.toi, null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field", contains("trangThai", "page")));
		gui(get(duongDan + "?maCanHo=" + this.maCan + "&size=1"), this.toi, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items", hasSize(1)))
			.andExpect(jsonPath("$.data.totalPages").value(2));
		gui(get(duongDan + "?maCanHo=A-0101"), this.toi, null).andExpect(status().isNotFound());
		gui(get(duongDan + "/apartments"), this.toi, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data", hasItem(this.maCan)));
		gui(get(duongDan), this.bql, null).andExpect(status().isForbidden());
	}

	// AC-5: cư dân đã chuyển đi không còn thấy phiếu của căn cũ (căn seed của họ vẫn còn)
	@Test
	void nguoiKhongConCuTruThayTrangRong() throws Exception {
		guiPhieu();
		this.jdbc.update("UPDATE ho_so_cu_tru SET ngay_ket_thuc = DATE '2026-01-02', "
				+ "trang_thai_ho_so = 'Hết hiệu lực' WHERE ma_can_ho = ?", this.maCan);
		String duongDan = "/api/v1/resident/support-tickets";
		gui(get(duongDan), this.toi, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items", hasSize(0)))
			.andExpect(jsonPath("$.data.totalItems").value(0));
		gui(get(duongDan + "/apartments"), this.toi, null).andExpect(status().isOk())
			.andExpect(jsonPath("$.data", not(hasItem(this.maCan))));
		gui(post("/api/v1/support-tickets"), this.toi, hopLe()).andExpect(status().isNotFound());
	}

	// AC-4: tòa chưa có BQL thì phiếu vẫn tạo và không gửi thư
	@Test
	void toaChuaCoBqlVanTaoPhieuKhongGuiThu() throws Exception {
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_toa_nha = ?", this.maToa);
		guiPhieu();
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(this.greenMail.getReceivedMessages()).isEmpty();
	}

	// AC-4: BQL bị khóa không nhận email báo phiếu mới
	@Test
	void bqlNgungHoatDongKhongNhanEmail() throws Exception {
		this.jdbc.update("UPDATE nguoi_dung_he_thong SET trang_thai_tai_khoan = 'Tạm khóa' WHERE so_dien_thoai = ?",
				BQL);
		guiPhieu();
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(this.greenMail.getReceivedMessages()).isEmpty();
	}

	private String guiPhieu() throws Exception {
		return guiPhieu(this.toi);
	}

	private String guiPhieu(String token) throws Exception {
		MvcResult kq = gui(post("/api/v1/support-tickets"), token, hopLe()).andExpect(status().isCreated()).andReturn();
		return JSON.readTree(kq.getResponse().getContentAsString()).get("data").get("maTicket").asString();
	}

	private Map<String, Object> hopLe() {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("maCanHo", this.maCan);
		body.put("phanLoaiSuCo", "Kỹ thuật");
		body.put("tieuDe", "Hỏng bóng đèn hành lang");
		body.put("moTaChiTiet", MO_TA_RIENG_TU);
		return body;
	}

	private String hoTen(String soDienThoai) {
		return this.jdbc.queryForObject("SELECT ho_ten FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?", String.class,
				soDienThoai);
	}

	private String nguoiDung(String soDienThoai) {
		return this.jdbc.queryForObject("SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?",
				String.class, soDienThoai);
	}

	private String taoCan() throws Exception {
		String toa = "T" + (System.nanoTime() % 100_000) + "H" + DEM.incrementAndGet();
		gui(post("/api/v1/buildings"), this.bql,
				Map.of("maToaNha", toa, "tenToaNha", "Tòa thử " + toa, "soTang", 1, "diaChiKhuVuc", "Khu thử"))
			.andExpect(status().isCreated());
		gui(post("/api/v1/apartments"), this.bql, Map.of("maTang", toa + "-01", "soCan", 1, "dienTich", 60))
			.andExpect(status().isCreated());
		return toa + "-0101";
	}

	private void choO(String soDienThoai, String maCanHo) {
		this.jdbc.queryForObject("""
				INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
				    ngay_bat_dau, trang_thai_ho_so)
				SELECT ?, c.ma_cu_dan, (SELECT min(ma_nv) FROM nhan_vien_bql), 'Thành viên gia đình', 'Thường trú',
				    DATE '2026-01-01', 'Hợp lệ'
				FROM cu_dan c JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung
				WHERE n.so_dien_thoai = ? RETURNING ma_cu_dan""", String.class, maCanHo, soDienThoai);
	}

	private ResultActions gui(MockHttpServletRequestBuilder r, String token, Object body) throws Exception {
		MockHttpServletRequestBuilder builder = r.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token));
		if (body != null) {
			builder = builder.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body));
		}
		return this.mockMvc.perform(builder);
	}

}
