package vn.edu.hust.chungcu.thongbaophi;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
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
 * Nền chung của test tính phí (spec 0024). Tòa thử có mã bắt đầu bằng {@code X}; hôm nay
 * của test là 2026-11-16 nên kỳ đã kết thúc gần nhất là 2026-10. Giá lấy từ dữ liệu mẫu
 * biểu phí: phí quản lý 8.000 đ/m², xe máy 100.000 đ, xe đạp 0 đ, điện bậc 1 tới 50 kWh
 * giá 1.900, bậc 2 tới 100 kWh giá 2.000, bậc 3 tới 200 kWh giá 2.300, nước bậc 1 tới 10
 * m³ giá 9.000.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
abstract class TinhPhiTestBase {

	static final String BQL = "0900000002";

	static final String KE_TOAN = "0900000004";

	static final String KY = "2026-10";

	static final String HAN = "2026-11-30";

	static final String GHI_NHAN = "Đã ghi nhận";

	static final String CHO = "Chờ xác minh ngoại lệ";

	static final String LOI = "Chưa ghi nhận/Đồng hồ lỗi";

	/**
	 * Điều kiện loại bốn thông báo của dữ liệu mẫu (spec 0025, AC-12) khỏi việc dọn, để
	 * test khác trong cùng container vẫn thấy dữ liệu mẫu.
	 */
	static final String NGOAI_DU_LIEU_MAU = "NOT (ma_can_ho IN ('A-0101', 'A-0201') "
			+ "AND ky_tinh_phi IN ('2026-03', '2026-04'))";

	static final JsonMapper JSON = JsonMapper.builder().build();

	private static final AtomicInteger DEM = new AtomicInteger();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	String bql;

	String keToan;

	String toa;

	int soCan;

	int soXe;

	@BeforeEach
	void dungToa() throws Exception {
		this.clock.reset();
		KhoaTamTestSupport.datLai(this.jdbc);
		don();
		AuthApi auth = new AuthApi(this.mockMvc);
		this.bql = auth.accessToken(BQL);
		this.keToan = auth.accessToken(KE_TOAN);
		this.toa = "X" + (System.nanoTime() % 100_000) + "T" + DEM.incrementAndGet();
		this.soCan = 0;
		this.soXe = 0;
		gui(post("/api/v1/buildings"), this.bql, Map.of("maToaNha", this.toa, "tenToaNha", "Tòa thử " + this.toa,
				"soTang", 3, "diaChiKhuVuc", "Khu thử"))
			.andExpect(status().isCreated());
	}

	@AfterEach
	void donSauTest() {
		don();
		this.clock.reset();
	}

	/**
	 * Dọn mọi dữ liệu của tòa thử và mọi thông báo phí trừ dữ liệu mẫu của tính năng 28.
	 */
	void don() {
		this.jdbc.update("DELETE FROM doan_tinh_phi");
		this.jdbc.update("DELETE FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don LIKE 'THU-%'");
		this.jdbc.update("DELETE FROM thu_bao_phi WHERE ma_thong_bao_phi IN "
				+ "(SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE " + NGOAI_DU_LIEU_MAU + ")");
		this.jdbc.update("DELETE FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi IN "
				+ "(SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE " + NGOAI_DU_LIEU_MAU + ")");
		this.jdbc.update("DELETE FROM thong_bao_phi WHERE " + NGOAI_DU_LIEU_MAU);
		String canThu = "SELECT ma_can_ho FROM can_ho WHERE ma_tang LIKE 'X%'";
		this.jdbc.update("DELETE FROM lich_su_trang_thai_phuong_tien WHERE ma_phuong_tien IN "
				+ "(SELECT ma_phuong_tien FROM phuong_tien WHERE ma_can_ho IN (" + canThu + "))");
		this.jdbc.update("DELETE FROM phuong_tien WHERE ma_can_ho IN (" + canThu + ")");
		this.jdbc.update("DELETE FROM bang_ghi_chi_so WHERE ma_dong_ho IN "
				+ "(SELECT ma_dong_ho FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'X%')");
		this.jdbc.update("DELETE FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'X%'");
		this.jdbc.update("DELETE FROM can_ho WHERE ma_tang LIKE 'X%'");
		this.jdbc.update("DELETE FROM tang WHERE ma_toa_nha LIKE 'X%'");
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_toa_nha LIKE 'X%'");
		this.jdbc.update("DELETE FROM toa_nha WHERE ma_toa_nha LIKE 'X%'");
	}

	/** Tạo căn 60 m² đang sử dụng ở tầng 1 của tòa thử. */
	String canHo() throws Exception {
		int so = ++this.soCan;
		gui(post("/api/v1/apartments"), this.bql, Map.of("maTang", this.toa + "-01", "soCan", so, "dienTich", 60))
			.andExpect(status().isCreated());
		String ma = this.toa + "-010" + so;
		this.jdbc.update("UPDATE can_ho SET trang_thai_su_dung = 'Đang sử dụng' WHERE ma_can_ho = ?", ma);
		return ma;
	}

	String dongHo(String maCanHo, String loai) throws Exception {
		return dongHo(maCanHo, loai, "2026-01-01");
	}

	String dongHo(String maCanHo, String loai, String ngayLap) throws Exception {
		String than = gui(post("/api/v1/meters"), this.bql,
				Map.of("maCanHo", maCanHo, "loaiDongHo", loai, "viTriLapDat", "Hộp kỹ thuật", "chiSoBanDau", 0,
						"ngayLapDat", ngayLap))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JSON.readTree(than).get("data").get("maDongHo").asString();
	}

	/** Ngừng thẳng trong database để chọn được ngày ngừng của kỳ bất kỳ. */
	void ngung(String maDongHo, String ngay, String chiSoCuoi) {
		this.jdbc.update(
				"UPDATE dong_ho_tieu_thu SET trang_thai_dong_ho = 'Ngừng sử dụng', ly_do_ngung = 'Thử',"
						+ " ngay_ngung = CAST(? AS date), chi_so_cuoi = CAST(? AS numeric) WHERE ma_dong_ho = ?",
				ngay, chiSoCuoi, maDongHo);
	}

	/** Chèn thẳng một bản ghi của kỳ bất kỳ; trả mã bản ghi. */
	String banGhi(String maDongHo, String ky, String kyTruoc, String hienTai, String trangThai) {
		String luong = GHI_NHAN.equals(trangThai)
				? new BigDecimal(hienTai).subtract(new BigDecimal(kyTruoc)).toPlainString() : null;
		return this.jdbc.queryForObject("""
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, luong_tieu_thu, trang_thai_ghi, ghi_chu_bat_thuong, loai_su_co)
				SELECT ?, ma_nv, ?, CAST(? AS numeric), CAST(? AS numeric), CAST(? AS numeric), ?, 'Thử',
				    CAST(? AS varchar)
				FROM nhan_vien_ky_thuat LIMIT 1 RETURNING ma_ban_ghi""", String.class, maDongHo, ky, kyTruoc, hienTai,
				luong, trangThai, LOI.equals(trangThai) ? "Đồng hồ hỏng" : null);
	}

	/** Xe của căn với trạng thái hiện tại; lịch sử chèn riêng bằng {@link #lichSu}. */
	String xe(String maCanHo, String loai, String trangThaiHienTai) {
		String bienSo = (loai.equals("Xe đạp")) ? null
				: String.format("30Z%07d", System.nanoTime() % 10_000_000 + ++this.soXe);
		return this.jdbc.queryForObject("""
				INSERT INTO phuong_tien (ma_can_ho, ma_cu_dan_so_huu, loai_phuong_tien, bien_so, trang_thai_dang_ky)
				SELECT ?, ma_cu_dan, ?, CAST(? AS varchar), ? FROM cu_dan LIMIT 1 RETURNING ma_phuong_tien""",
				String.class, maCanHo, loai, bienSo, trangThaiHienTai);
	}

	void lichSu(String maPhuongTien, String trangThai, String tuNgay, String gioGhi) {
		this.jdbc.update("""
				INSERT INTO lich_su_trang_thai_phuong_tien (ma_phuong_tien, trang_thai, tu_ngay, ghi_luc)
				VALUES (?, ?, CAST(? AS date), CAST(? AS timestamptz))""", maPhuongTien, trangThai, tuNgay,
				tuNgay + " " + gioGhi + "+07");
	}

	ResultActions chay(String token, Object body) throws Exception {
		return gui(post("/api/v1/billing-notices/calculate"), token, body);
	}

	ResultActions chayKy(String ky) throws Exception {
		return chay(this.keToan, Map.of("kyTinhPhi", ky, "hanThanhToan", HAN));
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

	/** Mã căn bị bỏ qua của tòa thử, kèm lý do. */
	List<String> canBoQuaCuaToa(JsonNode data) {
		List<String> ketQua = new java.util.ArrayList<>();
		data.get("canBoQua").forEach(c -> {
			if (c.get("maCanHo").asString().startsWith(this.toa)) {
				ketQua.add(c.get("maCanHo").asString() + ":" + c.get("lyDo").asString());
			}
		});
		return ketQua;
	}

	String maThongBao(String maCanHo) {
		return this.jdbc.queryForObject(
				"SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE ma_can_ho = ? AND ky_tinh_phi = ?", String.class,
				maCanHo, KY);
	}

	boolean coThongBao(String maCanHo) {
		return this.jdbc.queryForObject("SELECT count(*) FROM thong_bao_phi WHERE ma_can_ho = ? AND ky_tinh_phi = ?",
				Long.class, maCanHo, KY) > 0;
	}

	/** Các dòng chi tiết dạng {@code khoan[:bac]=thanhTien}, theo thứ tự lập. */
	List<String> dong(String maThongBao) {
		return this.jdbc.queryForList("""
				SELECT khoan_phi || coalesce(':' || bac, '') || '=' || thanh_tien::bigint
				FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi = ? ORDER BY thu_tu""", String.class, maThongBao);
	}

}
