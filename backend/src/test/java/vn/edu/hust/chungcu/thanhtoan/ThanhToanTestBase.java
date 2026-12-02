package vn.edu.hust.chungcu.thanhtoan;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;

/**
 * Nền chung của test thu tiền mặt, đối soát và gạch nợ (spec 0027). Thông báo thử là các
 * kỳ {@code 2031-xx} của căn {@code A-0101} (đang có người ở là chủ căn 0900000006), mỗi
 * cái 604.000 đ đã phát hành; dữ liệu mẫu 2026 không bị đụng.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
abstract class ThanhToanTestBase {

	static final String KE_TOAN = "0900000004";

	static final String BQL = "0900000002";

	static final String BQT_VA_CU_DAN = "0900000006";

	static final String CU_DAN = "0900000007";

	static final String CAN = "A-0101";

	static final JsonMapper JSON = JsonMapper.builder().build();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	String keToan;

	String maCuDan;

	private int soKy;

	@BeforeEach
	void chuanBi() throws Exception {
		this.clock.reset();
		KhoaTamTestSupport.datLai(this.jdbc);
		don();
		this.keToan = new AuthApi(this.mockMvc).accessToken(KE_TOAN);
		this.maCuDan = this.jdbc.queryForObject("""
				SELECT c.ma_cu_dan FROM cu_dan c JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung
				WHERE n.so_dien_thoai = ?""", String.class, BQT_VA_CU_DAN);
		this.soKy = 0;
	}

	@AfterEach
	void donSauTest() {
		don();
		this.clock.reset();
	}

	/** Dọn thông báo thử và trả dòng chờ của dữ liệu mẫu về trạng thái ban đầu. */
	void don() {
		String thu = "(SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE ky_tinh_phi LIKE '2031-%')";
		this.jdbc.update("DELETE FROM bien_nhan_dien_tu WHERE ma_giao_dich IN "
				+ "(SELECT ma_giao_dich FROM giao_dich_thanh_toan WHERE ma_thong_bao_phi IN " + thu + ")");
		this.jdbc.update("DELETE FROM yeu_cau_thanh_toan_cong WHERE ma_thong_bao_phi IN " + thu);
		this.jdbc.update("""
				DELETE FROM giao_dich_thanh_toan WHERE ma_thong_bao_phi IN
				(SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE ky_tinh_phi LIKE '2031-%')""");
		this.jdbc.update("DELETE FROM thong_bao_phi WHERE ky_tinh_phi LIKE '2031-%'");
		this.jdbc.update("""
				UPDATE giao_dich_thanh_toan SET ket_qua_doi_soat = 'Chờ đối soát', phan_loai_luc = NULL
				WHERE ma_tham_chieu_hoa_don IN ('SEED-GD-004', 'SEED-GD-005', 'PT90000003', 'TT90000001')""");
	}

	/** Thông báo đã phát hành 604.000 đ của kỳ thử kế tiếp, chưa thu gì. */
	String thongBao() {
		return thongBao(604000, "Đã phát hành");
	}

	String thongBao(long tong, String trangThaiPhatHanh) {
		String ky = String.format("2031-%02d", ++this.soKy);
		boolean nhap = "Bản nháp".equals(trangThaiPhatHanh);
		return this.jdbc.queryForObject("""
				INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, ngay_phat_hanh, han_thanh_toan,
				    tong_tien_phai_thu, du_no_con_lai, trang_thai_phat_hanh, tinh_luc, phat_hanh_luc,
				    ma_ke_toan_phat_hanh)
				SELECT ?, k.ma_nv, ?, CASE WHEN ? THEN NULL ELSE DATE '2031-01-01' END, DATE '2031-12-31', ?, ?, ?,
				    now(), CASE WHEN ? THEN NULL ELSE now() END, CASE WHEN ? THEN NULL ELSE k.ma_nv END
				FROM ke_toan k LIMIT 1 RETURNING ma_thong_bao_phi""", String.class, CAN, ky, nhap, tong, tong,
				trangThaiPhatHanh, nhap, nhap);
	}

	/** Cột tiền của thông báo dạng {@code daThu/duNo/trangThai}. */
	String tien(String maThongBaoPhi) {
		return this.jdbc.queryForObject("""
				SELECT so_tien_da_thu::bigint || '/' || du_no_con_lai::bigint || '/' || trang_thai_thanh_toan
				FROM thong_bao_phi WHERE ma_thong_bao_phi = ?""", String.class, maThongBaoPhi);
	}

	Map<String, Object> dong(String maThongBaoPhi, long soTien) {
		return Map.of("maThongBaoPhi", maThongBaoPhi, "soTien", soTien);
	}

	Map<String, Object> phieu(UUID khoa, List<Map<String, Object>> dong) {
		return Map.of("khoaYeuCau", khoa.toString(), "maCanHo", CAN, "maCuDan", this.maCuDan, "dong", dong);
	}

	ResultActions lap(Object body) throws Exception {
		return gui(post("/api/v1/payments/cash-collection"), this.keToan, body);
	}

	/** Lập phiếu một dòng, trả mã giao dịch. */
	String lapMotDong(String maThongBaoPhi, long soTien) throws Exception {
		return data(lap(phieu(UUID.randomUUID(), List.of(dong(maThongBaoPhi, soTien))))).get("dong")
			.get(0)
			.get("maGiaoDich")
			.asString();
	}

	ResultActions chayDoiSoat(Map<String, Object> body) throws Exception {
		return gui(post("/api/v1/reconciliation/run"), this.keToan, body);
	}

	ResultActions xacNhan(String maGiaoDich, String ketQua, String ghiChu) throws Exception {
		Map<String, Object> body = (ghiChu == null) ? Map.of("ketQuaDaXem", ketQua)
				: Map.of("ketQuaDaXem", ketQua, "ghiChu", ghiChu);
		return gui(put("/api/v1/reconciliation/" + maGiaoDich + "/confirm"), this.keToan, body);
	}

	ResultActions huy(String maGiaoDich, String lyDo) throws Exception {
		return gui(post("/api/v1/reconciliation/" + maGiaoDich + "/cancel"), this.keToan, Map.of("lyDo", lyDo));
	}

	ResultActions xem(String token, String duongDan) throws Exception {
		return this.mockMvc.perform(get(duongDan).cookie(new Cookie("access_token", token)));
	}

	ResultActions gui(MockHttpServletRequestBuilder r, String token, Object body) throws Exception {
		return this.mockMvc.perform(r.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token))
			.contentType(MediaType.APPLICATION_JSON)
			.content(JSON.writeValueAsString(body)));
	}

	JsonNode data(ResultActions r) throws Exception {
		return JSON.readTree(r.andReturn().getResponse().getContentAsString()).get("data");
	}

	long soNhatKy(String loai) {
		return this.jdbc.queryForObject("SELECT count(*) FROM nhat_ky_he_thong WHERE loai_thao_tac = ?", Long.class,
				loai);
	}

	static BigDecimal so(long v) {
		return BigDecimal.valueOf(v);
	}

}
