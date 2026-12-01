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
 * API ghi chỉ số hằng tháng (spec 0018, AC-2 đến AC-12). Tòa thử có mã bắt đầu bằng
 * {@code G}; hôm nay của test là 2026-11-16.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class GhiChiSoIntegrationTest {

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

	String kyThuat;

	String toa;

	int soCan;

	@BeforeEach
	void setUp() throws Exception {
		this.clock.reset();
		KhoaTamTestSupport.datLai(this.jdbc);
		this.auth = new AuthApi(this.mockMvc);
		this.nhatKy = new NhatKyDb(this.jdbc);
		this.bql = this.auth.accessToken(BQL);
		this.toa = "G" + (System.nanoTime() % 100_000) + "D" + DEM.incrementAndGet();
		this.soCan = 0;
		gui(post("/api/v1/buildings"), this.bql, Map.of("maToaNha", this.toa, "tenToaNha", "Tòa thử " + this.toa,
				"soTang", 1, "diaChiKhuVuc", "Khu thử"))
			.andExpect(status().isCreated());
		this.jdbc.update(
				"INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha) SELECT ma_nguoi_dung, ? FROM nguoi_dung_he_thong WHERE so_dien_thoai IN ('0900000003', '0900000005') ON CONFLICT DO NOTHING",
				this.toa);
		this.kyThuat = this.auth.accessToken(KY_THUAT);
	}

	@AfterEach
	void tearDown() {
		String cuaToaThu = "SELECT ma_dong_ho FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'G%'";
		this.jdbc.update("DELETE FROM bang_ghi_chi_so WHERE ma_dong_ho IN (" + cuaToaThu + ")");
		this.jdbc.update("DELETE FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'G%'");
		this.jdbc.update("DELETE FROM can_ho WHERE ma_tang LIKE 'G%'");
		this.jdbc.update("DELETE FROM tang WHERE ma_toa_nha LIKE 'G%'");
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_toa_nha LIKE 'G%'");
		this.jdbc.update("DELETE FROM toa_nha WHERE ma_toa_nha LIKE 'G%'");
		this.clock.reset();
	}

	// AC-2, AC-3, AC-5, AC-6, AC-10, AC-12
	@Test
	void ghiBinhThuongRoiDocLai() throws Exception {
		String ma = dongHo(100);
		xem(this.kyThuat, " " + ma.toLowerCase()).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy thông tin ghi chỉ số thành công"))
			.andExpect(jsonPath("$.data.dongHo.maDongHo").value(ma))
			.andExpect(jsonPath("$.data.dongHo.maToaNha").value(this.toa))
			.andExpect(jsonPath("$.data.kyHienTai").value("2026-11"))
			.andExpect(jsonPath("$.data.chiSoKyTruoc").value(100.0))
			.andExpect(jsonPath("$.data.kyTruoc").value(nullValue()))
			.andExpect(jsonPath("$.data.mucSoSanh").value(nullValue()))
			.andExpect(jsonPath("$.data.banGhiKyHienTai").value(nullValue()));
		String banGhi = ma(ghi(this.kyThuat, than(ma.toLowerCase(), 120.5)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.message").value("Ghi nhận chỉ số thành công"))
			.andExpect(jsonPath("$.data.chiSoKyTruoc").value(100.0))
			.andExpect(jsonPath("$.data.chiSoHienTai").value(120.5))
			.andExpect(jsonPath("$.data.luongTieuThu").value(20.5))
			.andExpect(jsonPath("$.data.trangThaiGhi").value("Đã ghi nhận"))
			.andExpect(jsonPath("$.data.tangBatThuong").value(false))
			.andExpect(jsonPath("$.data.hoTenNguoiGhi").isNotEmpty())
			.andExpect(jsonPath("$.data.thoiGianGhi").value("2026-11-16T01:00:00Z"))
			.andExpect(jsonPath("$.data.hoTenNguoiSua").value(nullValue()))
			.andExpect(jsonPath("$.data.suaLuc").value(nullValue())));
		xem(this.bql, ma).andExpect(jsonPath("$.data.banGhiKyHienTai.maBanGhi").value(banGhi))
			.andExpect(jsonPath("$.data.chiSoKyTruoc").value(100.0))
			.andExpect(jsonPath("$.data.dongHo.tinhTrangKy").value("Đã ghi"));
		// Số bình thường kèm cờ xác nhận vẫn qua luật trùng kỳ
		ghi(this.kyThuat, than(ma, 130)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DA_GHI_KY_NAY"));
		assertThat(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi)).extracting(d -> d.get("loai_thao_tac"))
			.containsExactly("CHISO_GHI_CHI_SO");
		assertThat(NhatKyDb.chiTiet(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi).get(0)).propertyNames())
			.containsExactlyInAnyOrder("maDongHo", "kyGhiChiSo", "chiSoKyTruoc", "chiSoHienTai", "luongTieuThu",
					"trangThaiGhi", "tangBatThuong");
		String chua = dongHo(0);
		this.mockMvc
			.perform(get("/api/v1/meters").param("maToaNha", this.toa)
				.param("tinhTrangKy", "Đã ghi", "Chờ xác minh", "Không ghi được")
				.cookie(new Cookie("access_token", this.bql)))
			.andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(ma)));
		this.mockMvc
			.perform(get("/api/v1/meters").param("maToaNha", this.toa)
				.param("tinhTrangKy", "Chưa ghi")
				.cookie(new Cookie("access_token", this.bql)))
			.andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(chua)));
	}

	// AC-2, AC-3, AC-5: chỉ số giảm
	@Test
	void chiSoGiamCanXacNhanRoiChoXacMinh() throws Exception {
		String ma = dongHo(0);
		lichSu(ma, "2026-09", "1000", "1234.5");
		choXacMinh(ma, "2026-10", "1234.5", "5");
		// Bản ghi chờ xác minh không làm chỉ số kỳ trước
		xem(this.kyThuat, ma).andExpect(jsonPath("$.data.chiSoKyTruoc").value(1234.5))
			.andExpect(jsonPath("$.data.kyTruoc").value("2026-09"))
			.andExpect(jsonPath("$.data.mucSoSanh").value(234.5));
		ghi(this.kyThuat, than(ma, 1200)).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_CHI_SO_GIAM"))
			.andExpect(jsonPath("$.errors[0].field").value("chiSoHienTai"))
			.andExpect(jsonPath("$.errors[0].message").value(
					"Chỉ số mới nhỏ hơn chỉ số kỳ trước (1.234,5). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú."));
		assertThat(soBanGhiKyNay(ma)).isZero();
		Map<String, Object> thieuGhiChu = than(ma, 1200);
		thieuGhiChu.put("xacNhanBatThuong", true);
		thieuGhiChu.put("ghiChu", "  ");
		ghi(this.kyThuat, thieuGhiChu).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("ghiChu")))
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng ghi chú lý do bất thường"));
		Map<String, Object> coAnh = xacNhan(ma, 1200, " Quay vòng số ");
		coAnh.put("maTepAnh", new AnhApi(this.mockMvc).maTep(this.kyThuat));
		ghi(this.kyThuat, coAnh).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.trangThaiGhi").value("Chờ xác minh ngoại lệ"))
			.andExpect(jsonPath("$.data.chiSoHienTai").value(1200.0))
			.andExpect(jsonPath("$.data.luongTieuThu").value(nullValue()))
			.andExpect(jsonPath("$.data.ghiChu").value("Quay vòng số"));
		xem(this.kyThuat, ma).andExpect(jsonPath("$.data.chiSoKyTruoc").value(1234.5));
	}

	// AC-5: tăng vọt theo trung bình ba kỳ gần nhất
	@Test
	void tangVotCanXacNhan() throws Exception {
		String ma = dongHo(0);
		lichSu(ma, "2026-06", "0", "100");
		lichSu(ma, "2026-07", "100", "110");
		lichSu(ma, "2026-08", "110", "120");
		lichSu(ma, "2026-10", "120", "131");
		xem(this.kyThuat, ma).andExpect(jsonPath("$.data.mucSoSanh").value(10.33));
		ghi(this.kyThuat, than(ma, 162)).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_TANG_BAT_THUONG"))
			.andExpect(jsonPath("$.errors[0].message").value("Lượng tiêu thụ 31 cao hơn 3 lần mức trung bình (10,33). "
					+ "Kiểm tra lại, nếu đúng thì xác nhận và ghi chú."));
		assertThat(soBanGhiKyNay(ma)).isZero();
		ghi(this.kyThuat, xacNhan(ma, 162, "Nhà có khách")).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.trangThaiGhi").value("Đã ghi nhận"))
			.andExpect(jsonPath("$.data.luongTieuThu").value(31.0))
			.andExpect(jsonPath("$.data.tangBatThuong").value(true));

		// Trung bình bằng 0 không bao giờ tăng vọt; cờ thừa bị bỏ qua
		String dungYen = dongHo(5);
		lichSu(dungYen, "2026-10", "5", "5");
		ghi(this.kyThuat, xacNhan(dungYen, 9999, "Thừa")).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.tangBatThuong").value(false))
			.andExpect(jsonPath("$.data.ghiChu").value("Thừa"));
	}

	// AC-4, AC-5, AC-11
	@Test
	void kiemDuLieuQuyenVaKy() throws Exception {
		String ma = dongHo(10);
		ghi(this.kyThuat, Map.of()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"))
			.andExpect(jsonPath("$.errors[*].field").value(contains("maDongHo", "kyGhiChiSo", "chiSoHienTai")))
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn đồng hồ"))
			.andExpect(jsonPath("$.errors[1].message").value("Kỳ ghi không hợp lệ"))
			.andExpect(jsonPath("$.errors[2].message").value("Vui lòng nhập chỉ số"));
		ghi(this.kyThuat,
				Map.of("maDongHo", 1, "kyGhiChiSo", "11/2026", "chiSoHienTai", 1.001, "ghiChu", "a".repeat(501),
						"xacNhanBatThuong", "true"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field")
				.value(contains("maDongHo", "kyGhiChiSo", "chiSoHienTai", "ghiChu", "xacNhanBatThuong")))
			.andExpect(jsonPath("$.errors[0].message").value("Giá trị không hợp lệ"))
			.andExpect(jsonPath("$.errors[3].message").value("Tối đa 500 ký tự"));
		ghi(this.kyThuat, List.of(1)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors").isEmpty());
		ghi(this.kyThuat, than("SAI", 20)).andExpect(status().isNotFound());
		ghi(this.kyThuat, than("DH99999999", 20)).andExpect(status().isNotFound());
		xem(this.kyThuat, "SAI").andExpect(status().isNotFound());
		ghi(this.bql, than(ma, 20)).andExpect(status().isForbidden());
		String keToan = this.auth.accessToken(KE_TOAN);
		ghi(keToan, than(ma, 20)).andExpect(status().isForbidden());
		xem(keToan, ma).andExpect(status().isForbidden());
		matDongKyThuat(() -> ghi(this.kyThuat, Map.of()).andExpect(status().isForbidden()));

		this.clock.set(Instant.parse("2026-11-30T17:30:00Z"));
		String sau = this.auth.accessToken(KY_THUAT);
		ghi(sau, than(ma, 20)).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_SAI_KY"))
			.andExpect(jsonPath("$.message").value("Kỳ ghi đã chuyển sang 12/2026. Vui lòng tải lại để ghi kỳ mới."));
		this.clock.reset();

		gui(post("/api/v1/meters/" + ma + "/stop"), this.bql, Map.of("khongDocDuoc", true, "lyDo", "Hỏng"))
			.andExpect(status().isOk());
		ghi(this.kyThuat, than(ma, 20)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DONG_HO_DA_NGUNG"));
		xem(this.kyThuat, ma).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.dongHo.trangThaiDongHo").value("Ngừng sử dụng"));
		assertThat(soBanGhiKyNay(ma)).isZero();

		// Chưa đăng nhập -> 401; Cư dân -> 403 ở cả 3 endpoint
		this.mockMvc.perform(get("/api/v1/meters/{ma}/readings/previous", ma)).andExpect(status().isUnauthorized());
		this.mockMvc
			.perform(post("/api/v1/meter-readings").header("X-Requested-With", "XMLHttpRequest")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
			.andExpect(status().isUnauthorized());
		this.mockMvc
			.perform(put("/api/v1/meter-readings/BG00000001").header("X-Requested-With", "XMLHttpRequest")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}"))
			.andExpect(status().isUnauthorized());
		String cuDan = this.auth.accessToken(CU_DAN);
		xem(cuDan, ma).andExpect(status().isForbidden());
		ghi(cuDan, than(ma, 20)).andExpect(status().isForbidden());
		sua(cuDan, "BG00000001", thanSua(20, "x")).andExpect(status().isForbidden());
	}

	// AC-2: đồng hồ thay thế mới lấy chiSoBanDau của chính nó
	@Test
	void dongHoThayTheMoiLayChiSoBanDauCuaChinhNo() throws Exception {
		String cu = dongHo(10);
		lichSu(cu, "2026-10", "10", "85");
		ResultActions thay = gui(post("/api/v1/meters/" + cu + "/replace"), this.bql,
				Map.of("chiSoCuoi", 85, "lyDo", "Thay đồng hồ mới", "chiSoBanDau", 500))
			.andExpect(status().isCreated());
		String moi = JSON.readTree(thay.andReturn().getResponse().getContentAsString())
			.get("data")
			.get("maDongHo")
			.asString();
		xem(this.kyThuat, moi).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.chiSoKyTruoc").value(500.0))
			.andExpect(jsonPath("$.data.kyTruoc").value(nullValue()))
			.andExpect(jsonPath("$.data.mucSoSanh").value(nullValue()));
	}

	// Key invariants: các request chạy song song
	@Test
	void ghiSongSong() throws Exception {
		String ma = dongHo(0);
		assertThat(songSong(() -> ghi(this.kyThuat, than(ma, 5)), () -> ghi(this.kyThuat, than(ma, 6))))
			.containsExactlyInAnyOrder(201, 409);
		assertThat(soBanGhiKyNay(ma)).isEqualTo(1);

		String khac = dongHo(0);
		List<Integer> kq = songSong(() -> ghi(this.kyThuat, than(khac, 5)),
				() -> gui(post("/api/v1/meters/" + khac + "/stop"), this.bql,
						Map.of("khongDocDuoc", true, "lyDo", "Hỏng")));
		assertThat(kq.get(1)).isEqualTo(200);
		assertThat(kq.get(0)).isIn(201, 409);
		assertThat(soBanGhiKyNay(khac)).isEqualTo(kq.get(0) == 201 ? 1 : 0);
	}

	// AC-7, AC-8, AC-9, AC-12
	@Test
	void suaGhiNhatKyCuMoiVaDoiTrangThaiHaiChieu() throws Exception {
		String ma = dongHo(100);
		String banGhi = ma(ghi(this.kyThuat, than(ma, 120)).andExpect(status().isCreated()));
		this.clock.set(Instant.parse("2026-11-16T01:05:00Z"));
		sua(this.bql, " " + banGhi.toLowerCase(), thanSua(90, "Gõ nhầm")).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_CHI_SO_GIAM"));
		Map<String, Object> giam = thanSua(90, "Gõ nhầm");
		giam.put("ghiChu", "Quay vòng");
		giam.put("xacNhanBatThuong", true);
		String anh = new AnhApi(this.mockMvc).maTep(this.bql);
		giam.put("maTepAnh", anh);
		sua(this.bql, banGhi, giam).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Cập nhật chỉ số thành công"))
			.andExpect(jsonPath("$.data.trangThaiGhi").value("Chờ xác minh ngoại lệ"))
			.andExpect(jsonPath("$.data.luongTieuThu").value(nullValue()))
			.andExpect(jsonPath("$.data.chiSoKyTruoc").value(100.0))
			.andExpect(jsonPath("$.data.lyDoChinhSua").value("Gõ nhầm"))
			.andExpect(jsonPath("$.data.hoTenNguoiSua").value("Trần Ban Quản Lý"))
			.andExpect(jsonPath("$.data.suaLuc").value("2026-11-16T01:05:00Z"))
			.andExpect(jsonPath("$.data.thoiGianGhi").value("2026-11-16T01:00:00Z"));
		// Gửi lại đúng bản ghi bất thường: không cần xác nhận, không ghi gì, bỏ lý do
		Map<String, Object> giuNguyen = thanSua(90.0, "Lý do bị bỏ");
		giuNguyen.put("ghiChu", " Quay vòng ");
		giuNguyen.put("maTepAnh", anh);
		sua(this.kyThuat, banGhi, giuNguyen).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.lyDoChinhSua").value("Gõ nhầm"));
		// Chờ xác minh thành đã ghi nhận; ghiChu vắng là xóa ghi chú
		sua(this.kyThuat, banGhi, thanSua(125, "Đọc lại")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.trangThaiGhi").value("Đã ghi nhận"))
			.andExpect(jsonPath("$.data.luongTieuThu").value(25.0))
			.andExpect(jsonPath("$.data.ghiChu").value(nullValue()));
		var dong = this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi);
		assertThat(dong).extracting(d -> d.get("loai_thao_tac"))
			.containsExactly("CHISO_GHI_CHI_SO", "CHISO_SUA_CHI_SO", "CHISO_SUA_CHI_SO");
		JsonNode chiTiet = NhatKyDb.chiTiet(dong.get(1));
		assertThat(chiTiet.propertyNames()).containsExactlyInAnyOrder("maDongHo", "kyGhiChiSo", "lyDo", "chiSoHienTai",
				"luongTieuThu", "trangThaiGhi", "ghiChu", "anhMinhChung");
		assertThat(chiTiet.get("chiSoHienTai").get("cu").asDouble()).isEqualTo(120);
		assertThat(chiTiet.get("chiSoHienTai").get("moi").asDouble()).isEqualTo(90);
		assertThat(chiTiet.get("luongTieuThu").propertyNames()).containsExactly("cu");
		assertThat(chiTiet.get("ghiChu").propertyNames()).containsExactly("moi");
	}

	// AC-7, AC-8, AC-11
	@Test
	void suaKiemDuLieuQuyenVaKy() throws Exception {
		String ma = dongHo(0);
		lichSu(ma, "2026-10", "0", "10");
		String cu = this.jdbc.queryForObject("SELECT ma_ban_ghi FROM bang_ghi_chi_so WHERE ma_dong_ho = ?",
				String.class, ma);
		String banGhi = ma(ghi(this.kyThuat, than(ma, 20)).andExpect(status().isCreated()));
		// Sai mã vẫn kiểm body trước
		sua(this.kyThuat, "SAI", Map.of()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("chiSoHienTai", "lyDo")))
			.andExpect(jsonPath("$.errors[1].message").value("Vui lòng nhập lý do sửa"));
		sua(this.kyThuat, "SAI", thanSua(1, "x")).andExpect(status().isNotFound());
		sua(this.kyThuat, "BG99999999", thanSua(1, "x")).andExpect(status().isNotFound());
		sua(this.auth.accessToken(KE_TOAN), banGhi, thanSua(1, "x")).andExpect(status().isForbidden());
		matDongKyThuat(() -> sua(this.kyThuat, banGhi, Map.of()).andExpect(status().isForbidden()));
		// Mức so sánh lúc sửa không tính chính bản ghi đang sửa
		sua(this.kyThuat, banGhi, thanSua(41, "x")).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_TANG_BAT_THUONG"));
		// Sửa giữ nguyên giá trị số (khác scale) trên bản ghi bình thường -> không ghi
		// nhật ký
		int soLogTruoc = this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi).size();
		sua(this.kyThuat, banGhi, thanSua(20.00, "Lý do không lưu")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.lyDoChinhSua").value(nullValue()));
		assertThat(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi)).hasSize(soLogTruoc);
		sua(this.kyThuat, cu, thanSua(11, "x")).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_HET_KY_SUA"));
		gui(post("/api/v1/meters/" + ma + "/stop"), this.bql, Map.of("khongDocDuoc", true, "lyDo", "Hỏng"))
			.andExpect(status().isOk());
		sua(this.kyThuat, banGhi, thanSua(11, "x")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DONG_HO_DA_NGUNG"));
	}

	// AC-9: hai lần sửa đồng thời đều chạy và đều có nhật ký
	@Test
	void suaSongSong() throws Exception {
		String ma = dongHo(0);
		String banGhi = ma(ghi(this.kyThuat, than(ma, 5)).andExpect(status().isCreated()));
		assertThat(songSong(() -> sua(this.kyThuat, banGhi, thanSua(6, "a")),
				() -> sua(this.bql, banGhi, thanSua(7, "b"))))
			.containsExactly(200, 200);
		assertThat(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi)).hasSize(3);
	}

	private ResultActions sua(String token, String maBanGhi, Object body) throws Exception {
		return gui(put("/api/v1/meter-readings/{ma}", maBanGhi), token, body);
	}

	private static Map<String, Object> thanSua(Object chiSo, String lyDo) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("chiSoHienTai", chiSo);
		body.put("lyDo", lyDo);
		return body;
	}

	private String dongHo(int chiSoBanDau) throws Exception {
		int so = ++this.soCan;
		gui(post("/api/v1/apartments"), this.bql, Map.of("maTang", this.toa + "-01", "soCan", so, "dienTich", 60))
			.andExpect(status().isCreated());
		ResultActions kq = gui(post("/api/v1/meters"), this.bql, Map.of("maCanHo", this.toa + "-010" + so, "loaiDongHo",
				"Điện", "viTriLapDat", "Hộp kỹ thuật", "chiSoBanDau", chiSoBanDau, "ngayLapDat", "2026-01-01"))
			.andExpect(status().isCreated());
		return JSON.readTree(kq.andReturn().getResponse().getContentAsString()).get("data").get("maDongHo").asString();
	}

	private void lichSu(String maDongHo, String ky, String kyTruoc, String hienTai) {
		this.jdbc.update("""
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, luong_tieu_thu)
				SELECT ?, ma_nv, ?, CAST(? AS numeric), CAST(? AS numeric), CAST(? AS numeric) - CAST(? AS numeric)
				FROM nhan_vien_ky_thuat LIMIT 1""", maDongHo, ky, kyTruoc, hienTai, hienTai, kyTruoc);
	}

	private void choXacMinh(String maDongHo, String ky, String kyTruoc, String hienTai) {
		this.jdbc.update("""
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, trang_thai_ghi, ghi_chu_bat_thuong)
				SELECT ?, ma_nv, ?, CAST(? AS numeric), CAST(? AS numeric), 'Chờ xác minh ngoại lệ', 'Thử'
				FROM nhan_vien_ky_thuat LIMIT 1""", maDongHo, ky, kyTruoc, hienTai);
	}

	private int soBanGhiKyNay(String maDongHo) {
		return this.jdbc.queryForObject(
				"SELECT count(*) FROM bang_ghi_chi_so WHERE ma_dong_ho = ? AND ky_ghi_chi_so = '2026-11'",
				Integer.class, maDongHo);
	}

	/** Chuyển dòng kỹ thuật viên sang người khác trong lúc chạy: token còn vai trò cũ. */
	private void matDongKyThuat(Goi viec) throws Exception {
		String doiSo = """
				UPDATE nhan_vien_ky_thuat SET ma_nguoi_dung =
				    (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?)
				WHERE ma_nguoi_dung = (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?)""";
		this.jdbc.update(doiSo, CU_DAN, KY_THUAT);
		try {
			viec.goi();
		}
		finally {
			this.jdbc.update(doiSo, KY_THUAT, CU_DAN);
		}
	}

	private static Map<String, Object> than(String maDongHo, Object chiSo) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("maDongHo", maDongHo);
		body.put("kyGhiChiSo", "2026-11");
		body.put("chiSoHienTai", chiSo);
		return body;
	}

	private static Map<String, Object> xacNhan(String maDongHo, Object chiSo, String ghiChu) {
		Map<String, Object> body = than(maDongHo, chiSo);
		body.put("ghiChu", ghiChu);
		body.put("xacNhanBatThuong", true);
		return body;
	}

	private static String ma(ResultActions kq) throws Exception {
		JsonNode data = JSON.readTree(kq.andReturn().getResponse().getContentAsString()).get("data");
		return data.get("maBanGhi").asString();
	}

	private ResultActions ghi(String token, Object body) throws Exception {
		return gui(post("/api/v1/meter-readings"), token, body);
	}

	private ResultActions xem(String token, String maDongHo) throws Exception {
		return this.mockMvc
			.perform(get("/api/v1/meters/{ma}/readings/previous", maDongHo).cookie(new Cookie("access_token", token)));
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

	/** Trả trạng thái HTTP theo đúng thứ tự hai việc. */
	private static List<Integer> songSong(Goi mot, Goi hai) {
		CountDownLatch batDau = new CountDownLatch(1);
		List<CompletableFuture<Integer>> chay = List.of(mot, hai)
			.stream()
			.map(g -> CompletableFuture.supplyAsync(() -> {
				try {
					batDau.await();
					return g.goi().andReturn().getResponse().getStatus();
				}
				catch (Exception ex) {
					throw new IllegalStateException(ex);
				}
			}))
			.toList();
		batDau.countDown();
		return chay.stream().map(CompletableFuture::join).toList();
	}

}
