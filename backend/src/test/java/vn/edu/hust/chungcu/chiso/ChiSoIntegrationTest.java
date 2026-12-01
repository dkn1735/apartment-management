package vn.edu.hust.chungcu.chiso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * API đồng hồ điện nước (spec 0017, AC-2 đến AC-15). Tòa thử có mã bắt đầu bằng
 * {@code T}; dọn xong thì dữ liệu seed giữ nguyên. Hôm nay của test là 2026-11-16.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class ChiSoIntegrationTest {

	private static final String BQL = "0900000002";

	private static final String KY_THUAT = "0900000003";

	private static final String KE_TOAN = "0900000004";

	private static final String CU_DAN = "0900000007";

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final AtomicInteger DEM = new AtomicInteger();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	AuthApi auth;

	NhatKyDb nhatKy;

	String bql;

	String toa;

	String can;

	String khuVuc;

	@BeforeEach
	void setUp() throws Exception {
		this.clock.reset();
		KhoaTamTestSupport.datLai(this.jdbc);
		this.auth = new AuthApi(this.mockMvc);
		this.nhatKy = new NhatKyDb(this.jdbc);
		this.bql = this.auth.accessToken(BQL);
		this.toa = "T" + (System.nanoTime() % 100_000) + "D" + DEM.incrementAndGet();
		gui(post("/api/v1/buildings"), this.bql, Map.of("maToaNha", this.toa, "tenToaNha", "Tòa thử " + this.toa,
				"soTang", 1, "diaChiKhuVuc", "Khu thử"))
			.andExpect(status().isCreated());
		this.jdbc.update(
				"INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha) SELECT ma_nguoi_dung, ? FROM nguoi_dung_he_thong WHERE so_dien_thoai IN ('0900000003', '0900000005') ON CONFLICT DO NOTHING",
				this.toa);
		this.can = taoCan(1);
		this.khuVuc = this.jdbc.queryForObject("""
				INSERT INTO khu_vuc_dung_chung (ma_toa_nha, ten_khu_vuc, vi_tri) VALUES (?, 'Sảnh thử', 'Tầng 1')
				RETURNING ma_khu_vuc""", String.class, this.toa);
	}

	@AfterEach
	void tearDown() {
		String cuaToaThu = """
				SELECT ma_dong_ho FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'T%' OR ma_khu_vuc IN
				    (SELECT ma_khu_vuc FROM khu_vuc_dung_chung WHERE ma_toa_nha LIKE 'T%')""";
		this.jdbc.update("DELETE FROM bang_ghi_chi_so WHERE ma_dong_ho IN (" + cuaToaThu + ")");
		this.jdbc.update("DELETE FROM dong_ho_tieu_thu WHERE ma_dong_ho IN (" + cuaToaThu + ")");
		this.jdbc.update("DELETE FROM ho_so_cu_tru WHERE ma_can_ho LIKE 'T%'");
		this.jdbc.update("DELETE FROM khu_vuc_dung_chung WHERE ma_toa_nha LIKE 'T%'");
		this.jdbc.update("DELETE FROM can_ho WHERE ma_tang LIKE 'T%'");
		this.jdbc.update("DELETE FROM tang WHERE ma_toa_nha LIKE 'T%'");
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_toa_nha LIKE 'T%'");
		this.jdbc.update("DELETE FROM toa_nha WHERE ma_toa_nha LIKE 'T%'");
		this.clock.reset();
	}

	// AC-2, AC-4, AC-7, AC-12, AC-13, AC-15
	@Test
	void lapRoiThayDongHo() throws Exception {
		String seri = seriMoi();
		String cu = ma(lap(this.bql, body(this.can, null, "Điện", " " + seri.toLowerCase() + " ", 100))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.message").value("Lắp đồng hồ thành công"))
			.andExpect(jsonPath("$.data.soSeri").value(seri))
			.andExpect(jsonPath("$.data.ngayLapDat").value("2026-11-16"))
			.andExpect(jsonPath("$.data.maToaNha").value(this.toa))
			.andExpect(jsonPath("$.data.chiSoGanNhat").value(100.0))
			.andExpect(jsonPath("$.data.hoTenNguoiCapNhat").value("Trần Ban Quản Lý")));
		ds(this.auth.accessToken(KY_THUAT), "").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy danh sách đồng hồ thành công"))
			.andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(cu)))
			.andExpect(jsonPath("$.data.items[0].tinhTrangKy").value("Chưa ghi"))
			.andExpect(jsonPath("$.data.items[0].kyHienTai").value("2026-11"));
		banGhi(cu, "2026-11", "Chờ xác minh ngoại lệ", null);
		String moi = ma(
				thay(this.bql, cu, thanBai("chiSoCuoi", 150.5, "lyDo", "Hỏng", "chiSoBanDau", 0, "soSeri", seri))
					.andExpect(status().isCreated())
					.andExpect(jsonPath("$.message").value("Thay đồng hồ thành công"))
					.andExpect(jsonPath("$.data.maDongHoThayCho").value(cu))
					.andExpect(jsonPath("$.data.viTriLapDat").value("Hộp kỹ thuật"))
					.andExpect(jsonPath("$.data.loaiDongHo").value("Điện"))
					.andExpect(jsonPath("$.data.tinhTrangKy").value("Chưa ghi")));
		ds(this.bql, "").andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(moi)));
		xem(this.bql, this.can).andExpect(jsonPath("$.data.dangDung[*].maDongHo").value(contains(moi)))
			.andExpect(jsonPath("$.data.daNgung[*].maDongHo").value(contains(cu)))
			.andExpect(jsonPath("$.data.daNgung[0].chiSoCuoi").value(150.5))
			.andExpect(jsonPath("$.data.daNgung[0].maDongHoThayThe").value(moi))
			.andExpect(jsonPath("$.data.daNgung[0].tinhTrangKy").value(nullValue()));
		assertThat(this.nhatKy.theoDoiTuong("DongHo:" + cu)).extracting(d -> d.get("loai_thao_tac"))
			.containsExactly("CHISO_LAP_DONG_HO", "CHISO_THAY_DONG_HO");
		assertThat(this.nhatKy.theoDoiTuong("DongHo:" + moi)).isEmpty();
		JsonNode lapDat = NhatKyDb.chiTiet(this.nhatKy.theoDoiTuong("DongHo:" + cu).get(0));
		assertThat(lapDat.propertyNames()).containsExactlyInAnyOrder("maCanHo", "loaiDongHo", "soSeri", "chiSoBanDau",
				"ngayLapDat");
		JsonNode thayThe = NhatKyDb.chiTiet(this.nhatKy.theoDoiTuong("DongHo:" + cu).get(1));
		assertThat(thayThe.propertyNames()).containsExactlyInAnyOrder("ngayNgung", "chiSoCuoi", "khongDocDuoc", "lyDo",
				"maDongHoMoi", "soSeriMoi", "chiSoBanDauMoi");
	}

	// AC-7, AC-8, AC-9, AC-14
	@Test
	void lapKiemDuLieuPhamViVaTrung() throws Exception {
		lap(this.bql,
				thanBai("maCanHo", this.can, "maKhuVuc", this.khuVuc, "loaiDongHo", "Gas", "soSeri", "a_b",
						"chiSoBanDau", 1.001, "ngayLapDat", "2026-11-17"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field")
				.value(contains("maCanHo", "loaiDongHo", "viTriLapDat", "soSeri", "chiSoBanDau", "ngayLapDat")))
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn đúng một nơi lắp"));
		lap(this.bql, body(null, null, "Điện", null, 0)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("maCanHo")));
		lap(this.bql, body(this.can, null, "Điện", null, "5")).andExpect(status().isBadRequest());
		lap(this.bql, body("KHONG-CO", null, "Điện", null, 0)).andExpect(status().isNotFound());
		lap(this.bql, body(null, "KV99999999", "Điện", null, 0)).andExpect(status().isNotFound());
		lap(this.auth.accessToken(KY_THUAT), body(this.can, null, "Điện", null, 0)).andExpect(status().isForbidden());
		ds(this.auth.accessToken(KE_TOAN), "").andExpect(status().isForbidden());
		String seri = seriMoi();
		lap(this.bql, body(this.can, null, "Điện", seri, 0)).andExpect(status().isCreated());
		lap(this.bql, body(this.can, null, "Điện", null, 0)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_CAN_DA_CO_DONG_HO"));
		lap(this.bql, body(this.can, null, "Nước", seri, 0)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_TRUNG_SO_SERI"))
			.andExpect(jsonPath("$.errors[*].field").value(contains("soSeri")));
		// Khu vực dùng chung không giới hạn số đồng hồ
		lap(this.bql, body(null, this.khuVuc, "Điện", null, 0)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.tenKhuVuc").value("Sảnh thử"));
		lap(this.bql, body(null, this.khuVuc.toLowerCase(), "Điện", null, 0)).andExpect(status().isCreated());
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM nhat_ky_he_thong WHERE loai_thao_tac = 'CHISO_LAP_DONG_HO'
				AND doi_tuong_tac_dong IN (SELECT 'DongHo:' || ma_dong_ho FROM dong_ho_tieu_thu
				    WHERE ma_can_ho = ? OR ma_khu_vuc = ?)""", Integer.class, this.can, this.khuVuc)).isEqualTo(3);
	}

	// AC-9, AC-12, AC-14: các request chạy song song
	@Test
	void chaySongSongChiMotThanhCong() throws Exception {
		assertThat(songSong(() -> lap(this.bql, body(this.can, null, "Điện", null, 0)),
				() -> lap(this.bql, body(this.can, null, "Điện", null, 0))))
			.containsExactlyInAnyOrder(201, 409);
		String khac = this.jdbc.queryForObject("""
				INSERT INTO khu_vuc_dung_chung (ma_toa_nha, ten_khu_vuc, vi_tri) VALUES (?, 'Hầm thử', 'Hầm')
				RETURNING ma_khu_vuc""", String.class, this.toa);
		String seri = seriMoi();
		assertThat(songSong(() -> lap(this.bql, body(null, this.khuVuc, "Nước", seri, 0)),
				() -> lap(this.bql, body(null, khac, "Nước", seri, 0))))
			.containsExactlyInAnyOrder(201, 409);
		String cu = ma(lap(this.bql, body(this.can, null, "Nước", null, 0)).andExpect(status().isCreated()));
		Object than = thanBai("chiSoCuoi", 1, "lyDo", "Thay", "chiSoBanDau", 0);
		assertThat(songSong(() -> thay(this.bql, cu, than), () -> thay(this.bql, cu, than)))
			.containsExactlyInAnyOrder(201, 409);
		String cuKhuVuc = ma(lap(this.bql, body(null, this.khuVuc, "Điện", null, 0)).andExpect(status().isCreated()));
		assertThat(songSong(() -> thay(this.bql, cuKhuVuc, than), () -> thay(this.bql, cuKhuVuc, than)))
			.containsExactlyInAnyOrder(201, 409);
	}

	// AC-12: lỗi ở bước thêm thì đồng hồ cũ vẫn hoạt động
	@Test
	void thayTrungSeriThiKhongDoiGi() throws Exception {
		String seri = seriMoi();
		lap(this.bql, body(null, this.khuVuc, "Điện", seri, 0)).andExpect(status().isCreated());
		String cu = ma(lap(this.bql, body(this.can, null, "Điện", null, 0)).andExpect(status().isCreated()));
		thay(this.bql, cu, thanBai("chiSoCuoi", 1, "lyDo", "Thay", "chiSoBanDau", 0, "soSeri", seri))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_TRUNG_SO_SERI"));
		xem(this.bql, this.can).andExpect(jsonPath("$.data.dangDung[*].maDongHo").value(contains(cu)))
			.andExpect(jsonPath("$.data.daNgung").isEmpty());
		assertThat(this.nhatKy.theoDoiTuong("DongHo:" + cu)).hasSize(1);
		thay(this.bql, cu, thanBai("lyDo", "Thay")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("chiSoCuoi", "chiSoBanDau")));
	}

	// AC-11, AC-13, AC-14
	@Test
	void ngungKiemNgayVaChiSo() throws Exception {
		String ma = ma(lap(this.bql, thanBai("maCanHo", this.can, "loaiDongHo", "Điện", "viTriLapDat", "Tủ",
				"chiSoBanDau", 100, "ngayLapDat", "2026-09-10"))
			.andExpect(status().isCreated()));
		banGhi(ma, "2026-10", "Đã ghi nhận", "1234.50");
		banGhi(ma, "2026-11", "Chờ xác minh ngoại lệ", null);
		ngung(this.bql, ma, thanBai("khongDocDuoc", true, "chiSoCuoi", 1, "lyDo", "x"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("chiSoCuoi")));
		ngung(this.bql, ma, thanBai()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("chiSoCuoi", "lyDo")));
		// Sai mã vẫn kiểm body trước (AC-14)
		ngung(this.bql, "SAI", thanBai()).andExpect(status().isBadRequest());
		ngung(this.bql, "SAI", thanBai("khongDocDuoc", true, "lyDo", "x")).andExpect(status().isNotFound());
		ngung(this.bql, ma, thanBai("ngayNgung", "2026-09-09", "khongDocDuoc", true, "lyDo", "x"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_NGAY_KHONG_HOP_LE"));
		ngung(this.bql, ma, thanBai("ngayNgung", "2026-10-31", "khongDocDuoc", true, "lyDo", "x"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_NGAY_KHONG_HOP_LE"));
		ngung(this.bql, ma, thanBai("chiSoCuoi", 1234.49, "lyDo", "x")).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_CHI_SO_CUOI_NHO_HON"))
			.andExpect(jsonPath("$.errors[0].field").value("chiSoCuoi"))
			.andExpect(
					jsonPath("$.errors[0].message").value("Chỉ số cuối không được nhỏ hơn chỉ số gần nhất (1.234,5)"));
		ngung(this.bql, ma, thanBai("khongDocDuoc", true, "lyDo", " Vỡ mặt ")).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Ngừng sử dụng đồng hồ thành công"))
			.andExpect(jsonPath("$.data.trangThaiDongHo").value("Ngừng sử dụng"))
			.andExpect(jsonPath("$.data.chiSoCuoi").value(nullValue()))
			.andExpect(jsonPath("$.data.ngayNgung").value("2026-11-16"))
			.andExpect(jsonPath("$.data.lyDoNgung").value("Vỡ mặt"))
			.andExpect(jsonPath("$.data.tinhTrangKy").value(nullValue()));
		ngung(this.bql, ma, thanBai("khongDocDuoc", true, "lyDo", "x")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DONG_HO_DA_NGUNG"));
		sua(this.bql, ma, thanBai("viTriLapDat", "Tủ", "chiSoBanDau", 100, "ngayLapDat", "2026-09-10"))
			.andExpect(status().isConflict());
		assertThat(this.nhatKy.theoDoiTuong("DongHo:" + ma)).hasSize(2);
		assertThat(NhatKyDb.chiTiet(this.nhatKy.theoDoiTuong("DongHo:" + ma).get(1)).propertyNames())
			.containsExactlyInAnyOrder("ngayNgung", "khongDocDuoc", "lyDo");
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM bang_ghi_chi_so WHERE ma_dong_ho = ?", Integer.class,
				ma))
			.isEqualTo(2);
	}

	// AC-10, AC-15
	@Test
	void suaDongHo() throws Exception {
		String seri = seriMoi();
		String ma = ma(lap(this.bql, body(this.can, null, "Điện", seri, 10)).andExpect(status().isCreated()));
		Map<String, Object> giuNguyen = thanBai("viTriLapDat", " Hộp kỹ thuật ", "soSeri", seri, "chiSoBanDau", 10.0,
				"ngayLapDat", "2026-11-16");
		sua(this.bql, ma, giuNguyen).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Cập nhật đồng hồ thành công"));
		assertThat(this.nhatKy.theoDoiTuong("DongHo:" + ma)).hasSize(1);
		sua(this.bql, ma, thanBai("viTriLapDat", "Tủ mới", "chiSoBanDau", 20, "ngayLapDat", "2026-11-01"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.chiSoBanDau").value(20.0))
			.andExpect(jsonPath("$.data.soSeri").value(nullValue()));
		JsonNode chiTiet = NhatKyDb.chiTiet(this.nhatKy.theoDoiTuong("DongHo:" + ma).get(1));
		assertThat(chiTiet.propertyNames()).containsExactlyInAnyOrder("viTriLapDat", "soSeri", "chiSoBanDau",
				"ngayLapDat");
		assertThat(chiTiet.get("soSeri").propertyNames()).containsExactly("cu");
		banGhi(ma, "2026-11", "Đã ghi nhận", "25");
		sua(this.bql, ma, thanBai("viTriLapDat", "Tủ mới", "chiSoBanDau", 21, "ngayLapDat", "2026-11-01"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DA_CO_BAN_GHI"));
		sua(this.bql, ma, thanBai("viTriLapDat", "Tủ cũ", "chiSoBanDau", 20, "ngayLapDat", "2026-11-01"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.viTriLapDat").value("Tủ cũ"));
		String khac = seriMoi();
		lap(this.bql, body(null, this.khuVuc, "Điện", khac, 0)).andExpect(status().isCreated());
		sua(this.bql, ma,
				thanBai("viTriLapDat", "Tủ cũ", "soSeri", khac, "chiSoBanDau", 20, "ngayLapDat", "2026-11-01"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_TRUNG_SO_SERI"));
		String moi = ma(
				thay(this.bql, ma, thanBai("ngayThay", "2026-11-10", "chiSoCuoi", 30, "lyDo", "Thay", "chiSoBanDau", 0))
					.andExpect(status().isCreated()));
		sua(this.bql, moi, thanBai("viTriLapDat", "Tủ", "chiSoBanDau", 0, "ngayLapDat", "2026-11-09"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_NGAY_KHONG_HOP_LE"));
		sua(this.bql, moi, thanBai("viTriLapDat", "Tủ", "chiSoBanDau", 0)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("ngayLapDat")));
	}

	// AC-3, AC-4: kỳ theo giờ Việt Nam, bốn tình trạng, lọc và sắp xếp
	@Test
	void tinhTrangKyVaBoLoc() throws Exception {
		String can2 = taoCan(2);
		String chua = ma(lap(this.bql, body(this.can, null, "Điện", null, 0)).andExpect(status().isCreated()));
		String ghi = ma(lap(this.bql, body(this.can, null, "Nước", null, 0)).andExpect(status().isCreated()));
		String cho = ma(lap(this.bql, body(can2, null, "Điện", null, 0)).andExpect(status().isCreated()));
		String loi = ma(lap(this.bql, body(null, this.khuVuc, "Nước", "AB.1", 0)).andExpect(status().isCreated()));
		this.clock.set(Instant.parse("2026-11-30T17:30:00Z"));
		String token = this.auth.accessToken(BQL);
		banGhi(chua, "2026-11", "Đã ghi nhận", "5");
		banGhi(ghi, "2026-12", "Đã ghi nhận", "7");
		banGhi(cho, "2026-12", "Chờ xác minh ngoại lệ", null);
		banGhi(loi, "2026-12", "Chưa ghi nhận/Đồng hồ lỗi", null);
		ds(token, "").andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(chua, ghi, cho, loi)))
			.andExpect(jsonPath("$.data.items[*].tinhTrangKy")
				.value(contains("Chưa ghi", "Đã ghi", "Chờ xác minh", "Không ghi được")))
			.andExpect(jsonPath("$.data.items[0].kyHienTai").value("2026-12"))
			.andExpect(jsonPath("$.data.items[0].chiSoGanNhat").value(5.0))
			.andExpect(jsonPath("$.data.items[2].chiSoGanNhat").value(0.0));
		ds(token, "&sort=noiLap,desc")
			.andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(loi, cho, chua, ghi)));
		for (String[] c : List.of(new String[] { "Chưa ghi", chua }, new String[] { "Đã ghi", ghi },
				new String[] { "Chờ xác minh", cho }, new String[] { "Không ghi được", loi })) {
			this.mockMvc
				.perform(get("/api/v1/meters").param("maToaNha", this.toa)
					.param("tinhTrangKy", c[0])
					.cookie(new Cookie("access_token", token)))
				.andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(c[1])))
				.andExpect(jsonPath("$.data.totalItems").value(1));
		}
		ds(token, "&noiLap=KHU_VUC").andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(loi)));
		ds(token, "&noiLap=CAN_HO&loaiDongHo=Điện")
			.andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(chua, cho)));
		ds(token, "&q=ab.").andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(loi)));
		ds(token, "&q=" + can2.toLowerCase()).andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(cho)));
		ds(token, "&q=_").andExpect(jsonPath("$.data.items").isEmpty());
		ds(token, "&loaiDongHo=Điện&q=" + can2).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(cho)));
		ds(token, "&tinhTrangKy=Chờ xác minh&q=" + can2).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(cho)));
		ds(token, "&size=2&page=2").andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(cho, loi)))
			.andExpect(jsonPath("$.data.totalPages").value(2));
		ds(token, "&trangThaiDongHo=Ngừng sử dụng&tinhTrangKy=Chưa ghi").andExpect(jsonPath("$.data.items").isEmpty());
		ds(token, "&trangThaiDongHo=&loaiDongHo=&q=").andExpect(jsonPath("$.data.totalItems").value(4));
		ds(token,
				"&loaiDongHo=Gas&noiLap=X&trangThaiDongHo=Y&tinhTrangKy=Z&sort=soSeri,asc&size=0&q=" + "a".repeat(101))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.length()").value(7));
		this.mockMvc.perform(get("/api/v1/meters?maToaNha=KHONGCO").cookie(new Cookie("access_token", token)))
			.andExpect(status().isNotFound());
	}

	// AC-5, AC-6
	@Test
	void cuDanChiThayThongTinRutGon() throws Exception {
		String cu = ma(lap(this.bql, body(this.can, null, "Điện", seriMoi(), 5)).andExpect(status().isCreated()));
		String moi = ma(thay(this.bql, cu, thanBai("chiSoCuoi", 9, "lyDo", "Thay", "chiSoBanDau", 0))
			.andExpect(status().isCreated()));
		this.jdbc.update("""
				INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
				    ngay_bat_dau, trang_thai_ho_so)
				SELECT ?, c.ma_cu_dan, (SELECT ma_nv FROM nhan_vien_bql LIMIT 1), 'Chủ căn hộ', 'Thường trú',
				    DATE '2026-01-01', 'Hợp lệ'
				FROM cu_dan c JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung
				WHERE n.so_dien_thoai = ?""", this.can, CU_DAN);
		String token = this.auth.accessToken(CU_DAN);
		xem(token, this.can.toLowerCase()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.dangDung[*].maDongHo").value(contains(moi)))
			.andExpect(jsonPath("$.data.dangDung[0].maCanHo").value(this.can))
			.andExpect(jsonPath("$.data.dangDung[0].maToaNha").value(this.toa))
			.andExpect(jsonPath("$.data.dangDung[0].chiSoBanDau").value(0.0))
			.andExpect(jsonPath("$.data.dangDung[0].maDongHoThayCho").value(nullValue()))
			.andExpect(jsonPath("$.data.dangDung[0].chiSoGanNhat").value(nullValue()))
			.andExpect(jsonPath("$.data.dangDung[0].kyHienTai").value(nullValue()))
			.andExpect(jsonPath("$.data.dangDung[0].tinhTrangKy").value(nullValue()))
			.andExpect(jsonPath("$.data.dangDung[0].hoTenNguoiCapNhat").value(nullValue()))
			.andExpect(jsonPath("$.data.dangDung[0].capNhatLuc").value(nullValue()))
			.andExpect(jsonPath("$.data.daNgung").isEmpty());
		xem(token, "A-0101").andExpect(status().isNotFound());
		xem(this.auth.accessToken(KE_TOAN), this.can)
			.andExpect(jsonPath("$.data.daNgung[*].maDongHo").value(contains(cu)));
		xem(this.auth.accessToken(KY_THUAT), this.can).andExpect(status().isForbidden());
		xem(this.bql, "KHONG-CO").andExpect(status().isNotFound());
	}

	private String taoCan(int soCan) throws Exception {
		gui(post("/api/v1/apartments"), this.bql, Map.of("maTang", this.toa + "-01", "soCan", soCan, "dienTich", 60))
			.andExpect(status().isCreated());
		return this.toa + "-010" + soCan;
	}

	private void banGhi(String maDongHo, String ky, String trangThai, String chiSo) {
		this.jdbc.update("""
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, luong_tieu_thu, trang_thai_ghi, ghi_chu_bat_thuong, loai_su_co)
				SELECT ?, ma_nv, ?, 0, CAST(? AS numeric), CAST(? AS numeric), ?, 'Ghi chú thử', CAST(? AS varchar)
				FROM nhan_vien_ky_thuat LIMIT 1""", maDongHo, ky, chiSo, "Đã ghi nhận".equals(trangThai) ? chiSo : null,
				trangThai, "Chưa ghi nhận/Đồng hồ lỗi".equals(trangThai) ? "Đồng hồ hỏng" : null);
	}

	private static String seriMoi() {
		return "TS-" + System.nanoTime() + "-" + DEM.incrementAndGet();
	}

	private static Map<String, Object> thanBai(Object... capKhoaGiaTri) {
		Map<String, Object> body = new LinkedHashMap<>();
		for (int i = 0; i < capKhoaGiaTri.length; i += 2) {
			body.put((String) capKhoaGiaTri[i], capKhoaGiaTri[i + 1]);
		}
		return body;
	}

	private static Map<String, Object> body(String maCanHo, String maKhuVuc, String loai, String soSeri, Object chiSo) {
		return thanBai("maCanHo", maCanHo, "maKhuVuc", maKhuVuc, "loaiDongHo", loai, "viTriLapDat", "Hộp kỹ thuật",
				"soSeri", soSeri, "chiSoBanDau", chiSo);
	}

	private static String ma(ResultActions kq) throws Exception {
		return JSON.readTree(kq.andReturn().getResponse().getContentAsString()).get("data").get("maDongHo").asString();
	}

	private ResultActions lap(String token, Object body) throws Exception {
		return gui(post("/api/v1/meters"), token, body);
	}

	private ResultActions sua(String token, String ma, Object body) throws Exception {
		return gui(put("/api/v1/meters/" + ma), token, body);
	}

	private ResultActions ngung(String token, String ma, Object body) throws Exception {
		return gui(post("/api/v1/meters/" + ma + "/stop"), token, body);
	}

	private ResultActions thay(String token, String ma, Object body) throws Exception {
		return gui(post("/api/v1/meters/" + ma + "/replace"), token, body);
	}

	private ResultActions ds(String token, String thamSo) throws Exception {
		return this.mockMvc
			.perform(get("/api/v1/meters?maToaNha=" + this.toa + thamSo).cookie(new Cookie("access_token", token)));
	}

	private ResultActions xem(String token, String maCanHo) throws Exception {
		return this.mockMvc
			.perform(get("/api/v1/apartments/" + maCanHo + "/meters").cookie(new Cookie("access_token", token)));
	}

	private ResultActions gui(MockHttpServletRequestBuilder r, String token, Object body) throws Exception {
		return this.mockMvc.perform(r.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token))
			.contentType(MediaType.APPLICATION_JSON)
			.content(JSON.writeValueAsString(body)));
	}

	private interface Goi {

		ResultActions goi() throws Exception;

	}

	private static List<Integer> songSong(Goi mot, Goi hai) {
		CountDownLatch batDau = new CountDownLatch(1);
		List<CompletableFuture<Integer>> chay = List.of(mot, hai).stream().map(g -> {
			Supplier<Integer> viec = () -> {
				try {
					batDau.await();
					return g.goi().andReturn().getResponse().getStatus();
				}
				catch (Exception ex) {
					throw new IllegalStateException(ex);
				}
			};
			return CompletableFuture.supplyAsync(viec);
		}).toList();
		batDau.countDown();
		return chay.stream().map(CompletableFuture::join).toList();
	}

}
