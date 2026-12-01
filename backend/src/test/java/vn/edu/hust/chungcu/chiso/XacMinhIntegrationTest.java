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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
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
 * API báo sự cố, xác minh ngoại lệ và hàng đợi (spec 0019). Tòa thử có mã bắt đầu bằng
 * {@code X}; hôm nay của test là 2026-11-16.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class XacMinhIntegrationTest {

	private static final String BQL = "0900000002";

	private static final String KY_THUAT = "0900000003";

	private static final String KE_TOAN = "0900000004";

	private static final String CHO = "Chờ xác minh ngoại lệ";

	private static final String LOI = "Chưa ghi nhận/Đồng hồ lỗi";

	private static final String GHI_NHAN = "Đã ghi nhận";

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final AtomicInteger DEM = new AtomicInteger();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	NhatKyDb nhatKy;

	String bql;

	String kyThuat;

	String keToan;

	String toa;

	int soCan;

	@BeforeEach
	void setUp() throws Exception {
		this.clock.reset();
		KhoaTamTestSupport.datLai(this.jdbc);
		AuthApi auth = new AuthApi(this.mockMvc);
		this.nhatKy = new NhatKyDb(this.jdbc);
		this.bql = auth.accessToken(BQL);
		this.toa = "X" + (System.nanoTime() % 100_000) + "D" + DEM.incrementAndGet();
		this.soCan = 0;
		gui(post("/api/v1/buildings"), this.bql, Map.of("maToaNha", this.toa, "tenToaNha", "Tòa thử " + this.toa,
				"soTang", 1, "diaChiKhuVuc", "Khu thử"))
			.andExpect(status().isCreated());
		this.jdbc.update(
				"INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha) SELECT ma_nguoi_dung, ? FROM nguoi_dung_he_thong WHERE so_dien_thoai IN ('0900000003', '0900000005') ON CONFLICT DO NOTHING",
				this.toa);
		this.kyThuat = auth.accessToken(KY_THUAT);
		this.keToan = auth.accessToken(KE_TOAN);
	}

	@AfterEach
	void tearDown() {
		String cuaToaThu = "SELECT ma_dong_ho FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'X%'";
		this.jdbc.update("DELETE FROM bang_ghi_chi_so WHERE ma_dong_ho IN (" + cuaToaThu + ")");
		this.jdbc.update("DELETE FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'X%'");
		this.jdbc.update("DELETE FROM can_ho WHERE ma_tang LIKE 'X%'");
		this.jdbc.update("DELETE FROM tang WHERE ma_toa_nha LIKE 'X%'");
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_toa_nha LIKE 'X%'");
		this.jdbc.update("DELETE FROM toa_nha WHERE ma_toa_nha LIKE 'X%'");
		this.clock.reset();
	}

	// AC-2, AC-4, AC-10, AC-11, AC-12
	@Test
	void baoKhongTiepCanRoiGhiLai() throws Exception {
		String ma = dongHo(100);
		String banGhi = ma(
				baoSuCo(this.kyThuat, suCo(ma, "Không tiếp cận được", " Nhà khóa cửa ")).andExpect(status().isCreated())
					.andExpect(jsonPath("$.message").value("Báo sự cố đồng hồ thành công"))
					.andExpect(jsonPath("$.data.trangThaiGhi").value(LOI))
					.andExpect(jsonPath("$.data.loaiSuCo").value("Không tiếp cận được"))
					.andExpect(jsonPath("$.data.chiSoKyTruoc").value(100.0))
					.andExpect(jsonPath("$.data.chiSoHienTai").value(nullValue()))
					.andExpect(jsonPath("$.data.luongTieuThu").value(nullValue()))
					.andExpect(jsonPath("$.data.ghiChu").value("Nhà khóa cửa")));
		danhSachDongHo("Không ghi được").andExpect(jsonPath("$.data.items[*].maDongHo").value(contains(ma)));
		baoSuCo(this.kyThuat, suCo(ma, "Đồng hồ hỏng", "Lần hai")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DA_GHI_KY_NAY"));
		gui(post("/api/v1/meter-readings"), this.kyThuat,
				Map.of("maDongHo", ma, "kyGhiChiSo", "2026-11", "chiSoHienTai", 110))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DA_GHI_KY_NAY"));

		sua(this.kyThuat, banGhi, thanSua(110, "Đã vào được", "Nhà khóa cửa")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.trangThaiGhi").value(GHI_NHAN))
			.andExpect(jsonPath("$.data.luongTieuThu").value(10.0))
			.andExpect(jsonPath("$.data.loaiSuCo").value(nullValue()));

		var dong = this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi);
		assertThat(dong).extracting(d -> d.get("loai_thao_tac")).containsExactly("CHISO_BAO_SU_CO", "CHISO_SUA_CHI_SO");
		assertThat(NhatKyDb.chiTiet(dong.get(0)).propertyNames()).containsExactlyInAnyOrder("maDongHo", "kyGhiChiSo",
				"loaiSuCo", "chiSoKyTruoc", "trangThaiGhi", "ghiChu");
		JsonNode sua = NhatKyDb.chiTiet(dong.get(1));
		assertThat(sua.get("loaiSuCo").get("cu").asString()).isEqualTo("Không tiếp cận được");
		assertThat(sua.get("loaiSuCo").propertyNames()).containsExactly("cu");
		assertThat(sua.has("ketQuaXacMinh")).isFalse();
	}

	// AC-3, AC-4, AC-19
	@Test
	void baoSuCoKiemDuLieuQuyenVaKy() throws Exception {
		String ma = dongHo(0);
		baoSuCo(this.kyThuat, Map.of()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("maDongHo", "kyGhiChiSo", "loaiSuCo", "ghiChu")))
			.andExpect(jsonPath("$.errors[2].message").value("Vui lòng chọn loại sự cố"))
			.andExpect(jsonPath("$.errors[3].message").value("Vui lòng mô tả sự cố"));
		baoSuCo(this.kyThuat, suCo(ma, "Đứt niêm phong", "x")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng nhập chỉ số"));
		Map<String, Object> thua = suCo(ma, "Đồng hồ hỏng", "x");
		thua.put("chiSoHienTai", 5);
		baoSuCo(this.kyThuat, thua).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Chỉ nhập chỉ số khi đồng hồ đứt niêm phong"));
		baoSuCo(this.kyThuat, suCo(ma, "Mất", "x")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Loại sự cố không hợp lệ"));
		baoSuCo(this.bql, suCo(ma, "Đồng hồ hỏng", "x")).andExpect(status().isForbidden());
		baoSuCo(this.keToan, suCo(ma, "Đồng hồ hỏng", "x")).andExpect(status().isForbidden());
		baoSuCo(this.kyThuat, suCo("DH99999999", "Đồng hồ hỏng", "x")).andExpect(status().isNotFound());
		Map<String, Object> saiKy = suCo(ma, "Đồng hồ hỏng", "x");
		saiKy.put("kyGhiChiSo", "2026-10");
		baoSuCo(this.kyThuat, saiKy).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_SAI_KY"));
		gui(post("/api/v1/meters/" + ma + "/stop"), this.bql, Map.of("khongDocDuoc", true, "lyDo", "Hỏng"))
			.andExpect(status().isOk());
		baoSuCo(this.kyThuat, suCo(ma, "Đồng hồ hỏng", "x")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DONG_HO_DA_NGUNG"));
	}

	// AC-2, AC-7, AC-8, AC-10: đứt niêm phong luôn qua BQL
	@Test
	void dutNiemPhongTuChoiGhiLaiRoiDuyet() throws Exception {
		String ma = dongHo(100);
		Map<String, Object> bao = suCo(ma, "Đứt niêm phong", "Niêm phong bị cắt");
		bao.put("chiSoHienTai", 130);
		String anh = new AnhApi(this.mockMvc).maTep(this.kyThuat);
		bao.put("maTepAnh", anh);
		String banGhi = ma(baoSuCo(this.kyThuat, bao).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.trangThaiGhi").value(CHO))
			.andExpect(jsonPath("$.data.chiSoHienTai").value(130.0)));
		sua(this.kyThuat, banGhi, thanSua(131, "x", null)).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_CAN_GHI_CHU"))
			.andExpect(jsonPath("$.errors[0].field").value("ghiChu"));
		sua(this.kyThuat, banGhi, coAnh(thanSua(131, "x", "Đọc lại"), anh)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.trangThaiGhi").value(CHO))
			.andExpect(jsonPath("$.data.loaiSuCo").value("Đứt niêm phong"));

		xacMinh(this.bql, banGhi, tuChoi("Chụp lại số")).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Từ chối bản ghi thành công"))
			.andExpect(jsonPath("$.data.trangThaiGhi").value(LOI))
			.andExpect(jsonPath("$.data.chiSoHienTai").value(131.0))
			.andExpect(jsonPath("$.data.ketQuaXacMinh").value("Từ chối"))
			.andExpect(jsonPath("$.data.hoTenNguoiXacMinh").value("Trần Ban Quản Lý"))
			.andExpect(jsonPath("$.data.xacMinhLuc").value("2026-11-16T01:00:00Z"));
		xacMinh(this.bql, banGhi, tuChoi("Lần hai")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_KHONG_CHO_XAC_MINH"));
		// Ghi lại: luôn tính là có đổi dù số và ghi chú giữ nguyên, vẫn phải qua BQL
		sua(this.kyThuat, banGhi, coAnh(thanSua(131, "Gửi lại", "Đọc lại"), anh)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.trangThaiGhi").value(CHO))
			.andExpect(jsonPath("$.data.loaiSuCo").value("Đứt niêm phong"))
			.andExpect(jsonPath("$.data.ketQuaXacMinh").value(nullValue()))
			.andExpect(jsonPath("$.data.ghiChuXacMinh").value(nullValue()))
			.andExpect(jsonPath("$.data.hoTenNguoiXacMinh").value(nullValue()));

		xacMinh(this.bql, banGhi, duyet("Chấp nhận số đọc", Map.of())).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Duyệt ngoại lệ thành công"))
			.andExpect(jsonPath("$.data.trangThaiGhi").value(GHI_NHAN))
			.andExpect(jsonPath("$.data.luongTieuThu").value(31.0))
			.andExpect(jsonPath("$.data.loaiNgoaiLe").value("Chấp nhận số đọc"));
		sua(this.kyThuat, banGhi, thanSua(140, "x", "y")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DA_XAC_MINH"));
		var dong = this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi);
		assertThat(dong).extracting(d -> d.get("loai_thao_tac"))
			.containsExactly("CHISO_BAO_SU_CO", "CHISO_SUA_CHI_SO", "CHISO_XAC_MINH_NGOAI_LE", "CHISO_SUA_CHI_SO",
					"CHISO_XAC_MINH_NGOAI_LE");
		assertThat(NhatKyDb.chiTiet(dong.get(3)).get("ketQuaXacMinh").get("cu").asString()).isEqualTo("Từ chối");
		assertThat(NhatKyDb.chiTiet(dong.get(4)).propertyNames()).containsExactlyInAnyOrder("maDongHo", "kyGhiChiSo",
				"ketQua", "loaiNgoaiLe", "chiSoKyTruoc", "chiSoHienTai", "luongTieuThu", "ghiChuXacMinh");
	}

	// AC-6, AC-7, AC-8
	@Test
	void duyetTungLoaiVaDieuKienSai() throws Exception {
		String quayVong = banGhi(dongHo(0), "2026-10", "5000", "40", CHO);
		xacMinh(this.bql, quayVong, Map.of()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("ketQua", "ghiChuXacMinh")));
		xacMinh(this.bql, quayVong,
				Map.of("ketQua", "TU_CHOI", "loaiNgoaiLe", "Điều chỉnh", "luongTieuThu", 1, "ghiChuXacMinh", "x"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].message")
				.value(contains("Chỉ chọn loại ngoại lệ khi duyệt", "Trường này không dùng cho kết quả đã chọn")));
		xacMinh(this.bql, quayVong, duyet("Thay đồng hồ", Map.of("giaTriQuayVong", 0)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("giaTriQuayVong", "chiSoCuoiCu", "chiSoDauMoi")))
			.andExpect(jsonPath("$.errors[1].message").value("Vui lòng nhập giá trị"));
		xacMinh(this.bql, quayVong, duyet("Chấp nhận số đọc", Map.of())).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DAU_VAO_XAC_MINH"))
			.andExpect(jsonPath("$.errors[0].field").value("loaiNgoaiLe"));
		xacMinh(this.bql, quayVong, duyet("Quay vòng số", Map.of("giaTriQuayVong", 5000)))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errors[0].field").value("giaTriQuayVong"));
		xacMinh(this.bql, quayVong, duyet("Quay vòng số", Map.of("giaTriQuayVong", 10000))).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.luongTieuThu").value(5040.0))
			.andExpect(jsonPath("$.data.giaTriQuayVong").value(10000.0));

		String thay = banGhi(dongHo(0), "2026-10", "100", "30", CHO);
		xacMinh(this.bql, thay, duyet("Thay đồng hồ", Map.of("chiSoCuoiCu", 120, "chiSoDauMoi", 5)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.luongTieuThu").value(45.0))
			.andExpect(jsonPath("$.data.chiSoCuoiCu").value(120.0))
			.andExpect(jsonPath("$.data.chiSoDauMoi").value(5.0));

		String dieuChinh = banGhi(dongHo(0), "2026-10", "100", "95", CHO);
		xacMinh(this.bql, dieuChinh, duyet("Điều chỉnh", Map.of("luongTieuThu", 12.5))).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.luongTieuThu").value(12.5))
			.andExpect(jsonPath("$.data.chiSoHienTai").value(95.0));

		xacMinh(this.kyThuat, dieuChinh, tuChoi("x")).andExpect(status().isForbidden());
		xacMinh(this.keToan, dieuChinh, tuChoi("x")).andExpect(status().isForbidden());
		xacMinh(this.bql, "SAI", tuChoi("x")).andExpect(status().isNotFound());
		xacMinh(this.bql, "BG99999999", tuChoi("x")).andExpect(status().isNotFound());
	}

	// AC-7, AC-9, AC-12
	@Test
	void duyetKyCuTinhLaiBanGhiDaGhiNhanKeTiep() throws Exception {
		String ma = dongHo(0);
		banGhi(ma, "2026-08", "0", "100", GHI_NHAN);
		String thang9 = banGhi(ma, "2026-09", "100", "95", CHO);
		String thang10 = banGhi(ma, "2026-10", "100", "110", GHI_NHAN);
		xacMinh(this.bql, thang9, duyet("Điều chỉnh", Map.of("luongTieuThu", 3))).andExpect(status().isOk());
		assertThat(cot(thang10, "chi_so_ky_truoc")).isEqualTo("95.00");
		assertThat(cot(thang10, "luong_tieu_thu")).isEqualTo("15.00");
		assertThat(cot(thang10, "sua_luc")).isNull();
		JsonNode tinhLai = NhatKyDb.chiTiet(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + thang9).get(0))
			.get("banGhiTinhLai");
		assertThat(tinhLai.size()).isEqualTo(1);
		assertThat(tinhLai.get(0).get("maBanGhi").asString()).isEqualTo(thang10);
		assertThat(tinhLai.get(0).get("chiSoKyTruoc").get("moi").asDouble()).isEqualTo(95);
		assertThat(tinhLai.get(0).get("luongTieuThu").get("cu").asDouble()).isEqualTo(10);

		// Kỳ sau nhỏ hơn số đang duyệt: chặn, không đổi gì
		String khac = dongHo(0);
		String cho = banGhi(khac, "2026-09", "100", "150", CHO);
		String sau = banGhi(khac, "2026-10", "100", "120", GHI_NHAN);
		xacMinh(this.bql, cho, duyet("Chấp nhận số đọc", Map.of())).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_TINH_LAI_AM"));
		assertThat(cot(cho, "trang_thai_ghi")).isEqualTo(CHO);
		assertThat(cot(sau, "chi_so_ky_truoc")).isEqualTo("100.00");
		assertThat(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + cho)).isEmpty();
	}

	// AC-7, AC-8, AC-9: quay vòng thật, cả dây chuyền đang chờ
	@Test
	void duyetTheoThuTuKyVaDoiMocBanGhiCho() throws Exception {
		String ma = dongHo(0);
		String thang9 = banGhi(ma, "2026-09", "5000", "40", CHO);
		String thang10 = banGhi(ma, "2026-10", "5000", "60", CHO);
		xacMinh(this.bql, thang10, duyet("Quay vòng số", Map.of("giaTriQuayVong", 10000)))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_CON_BAN_GHI_CU_HON"))
			.andExpect(jsonPath("$.message")
				.value("Còn bản ghi chờ xác minh của kỳ 09/2026. Vui lòng xử lý kỳ đó trước."));
		xacMinh(this.bql, thang9, duyet("Quay vòng số", Map.of("giaTriQuayVong", 10000))).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.luongTieuThu").value(5040.0));
		assertThat(cot(thang10, "chi_so_ky_truoc")).isEqualTo("40.00");
		assertThat(cot(thang10, "trang_thai_ghi")).isEqualTo(CHO);
		xacMinh(this.bql, thang10, duyet("Chấp nhận số đọc", Map.of())).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.luongTieuThu").value(20.0));

		// Từ chối được kỳ sau khi kỳ trước còn chờ
		String khac = dongHo(0);
		banGhi(khac, "2026-09", "10", "5", CHO);
		String sau = banGhi(khac, "2026-10", "10", "6", CHO);
		xacMinh(this.bql, sau, tuChoi("x")).andExpect(status().isOk());
	}

	// AC-7, AC-8
	@Test
	void banGhiKhongCoSoVaDongHoDaNgung() throws Exception {
		String khongSo = banGhi(dongHo(0), "2026-10", "10", null, CHO);
		xacMinh(this.bql, khongSo, duyet("Điều chỉnh", Map.of("luongTieuThu", 1)))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_THIEU_CHI_SO"));
		xacMinh(this.bql, khongSo, tuChoi("Không có số")).andExpect(status().isOk());

		String ma = dongHo(0);
		String cho = banGhi(ma, "2026-10", "0", "80", CHO);
		gui(post("/api/v1/meters/" + ma + "/stop"), this.bql, Map.of("chiSoCuoi", 50, "lyDo", "Thay mới"))
			.andExpect(status().isOk());
		xacMinh(this.bql, cho, duyet("Chấp nhận số đọc", Map.of())).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_VUOT_CHI_SO_CUOI"))
			.andExpect(jsonPath("$.message").value("Chỉ số 80 lớn hơn chỉ số cuối lúc ngừng đồng hồ (50)"));
		xacMinh(this.bql, cho, tuChoi("x")).andExpect(status().isOk());
	}

	// AC-8
	@Test
	void haiBqlCungDuyetChiMotThanhCong() throws Exception {
		String cho = banGhi(dongHo(0), "2026-10", "0", "10", CHO);
		List<CompletableFuture<Integer>> chay = List.of(1, 2).stream().map(i -> CompletableFuture.supplyAsync(() -> {
			try {
				return xacMinh(this.bql, cho, duyet("Chấp nhận số đọc", Map.of())).andReturn()
					.getResponse()
					.getStatus();
			}
			catch (Exception ex) {
				throw new IllegalStateException(ex);
			}
		})).toList();
		assertThat(chay.stream().map(CompletableFuture::join).toList()).containsExactlyInAnyOrder(200, 409);
		assertThat(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + cho)).hasSize(1);
	}

	// AC-5, AC-19
	@Test
	void hangDoiLocSapXepVaQuyen() throws Exception {
		String mot = dongHo(0);
		String hai = dongHo(0);
		String cho10 = banGhi(mot, "2026-10", "0", "1", CHO);
		String cho09 = banGhi(hai, "2026-09", "0", "1", CHO);
		String conLoi = banGhi(dongHo(0), "2026-10", "0", null, LOI);
		String daCoKySau = dongHo(0);
		String loiCu = banGhi(daCoKySau, "2026-09", "0", null, LOI);
		banGhi(daCoKySau, "2026-10", "0", "2", GHI_NHAN);
		String daNgung = dongHo(0);
		String loiNgung = banGhi(daNgung, "2026-08", "0", null, LOI);
		gui(post("/api/v1/meters/" + daNgung + "/stop"), this.bql, Map.of("khongDocDuoc", true, "lyDo", "Hỏng"))
			.andExpect(status().isOk());

		hangDoi("").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy danh sách bản ghi thành công"))
			.andExpect(jsonPath("$.data.items[*].banGhi.maBanGhi").value(contains(cho09, cho10)))
			.andExpect(jsonPath("$.data.items[0].dongHo.maDongHo").value(hai))
			.andExpect(jsonPath("$.data.items[0].dongHo.maToaNha").value(this.toa))
			.andExpect(jsonPath("$.data.items[0].banGhi.hoTenNguoiGhi").isNotEmpty());
		hangDoi("&sort=noiLap,asc")
			.andExpect(jsonPath("$.data.items[*].banGhi.maBanGhi").value(contains(cho10, cho09)));
		hangDoi("&kyGhiChiSo=2026-10&trangThaiGhi=")
			.andExpect(jsonPath("$.data.items[*].banGhi.maBanGhi").value(contains(cho10)));
		hangDoi("&q=" + hai.toLowerCase())
			.andExpect(jsonPath("$.data.items[*].banGhi.maBanGhi").value(contains(cho09)));
		hangDoi("&loaiDongHo=Nước").andExpect(jsonPath("$.data.totalItems").value(0));
		hangDoi("&trangThaiGhi=" + LOI + "&trangThaiGhi=" + LOI)
			.andExpect(jsonPath("$.data.items[*].banGhi.maBanGhi").value(contains(loiNgung, loiCu, conLoi)));
		hangDoi("&trangThaiGhi=" + LOI + "&conLoi=true")
			.andExpect(jsonPath("$.data.items[*].banGhi.maBanGhi").value(contains(conLoi)));
		hangDoi("&conLoi=true").andExpect(jsonPath("$.data.totalItems").value(0));
		hangDoi("&size=1&page=2").andExpect(jsonPath("$.data.items[*].banGhi.maBanGhi").value(contains(cho10)))
			.andExpect(jsonPath("$.data.totalItems").value(2));
		hangDoi("&trangThaiGhi=X&loaiDongHo=Gas&kyGhiChiSo=11&conLoi=1&sort=maDongHo,asc&size=0")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field")
				.value(contains("trangThaiGhi", "loaiDongHo", "kyGhiChiSo", "conLoi", "size", "sort")));
		xem(this.bql, "/api/v1/meter-readings?maToaNha=KHONGCO").andExpect(status().isNotFound());
		xem(this.kyThuat, "/api/v1/meter-readings").andExpect(status().isForbidden());
		xem(this.keToan, "/api/v1/meter-readings").andExpect(status().isForbidden());
	}

	// AC-3, AC-6
	@Test
	void bodyKhongPhaiObjectTra400KhongKemDanhSachLoi() throws Exception {
		String cho = banGhi(dongHo(0), "2026-10", "0", "1", CHO);
		for (Object than : List.of(List.of(), "x")) {
			baoSuCo(this.kyThuat, than).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"))
				.andExpect(jsonPath("$.errors").isEmpty());
			xacMinh(this.bql, cho, than).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"))
				.andExpect(jsonPath("$.errors").isEmpty());
		}
	}

	// AC-4, AC-5: thứ tự kiểm khi một request sai nhiều chỗ
	@Test
	void thuTuKiemKhiRequestSaiNhieuCho() throws Exception {
		xem(this.bql, "/api/v1/meter-readings?maToaNha=KHONGCO&kyGhiChiSo=11").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("kyGhiChiSo"));

		String ma = dongHo(0);
		gui(post("/api/v1/meters/" + ma + "/stop"), this.bql, Map.of("khongDocDuoc", true, "lyDo", "Hỏng"))
			.andExpect(status().isOk());
		Map<String, Object> saiKy = suCo(ma, "Đồng hồ hỏng", "x");
		saiKy.put("kyGhiChiSo", "2026-10");
		baoSuCo(this.kyThuat, saiKy).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DONG_HO_DA_NGUNG"));
	}

	// AC-10: bản ghi đã duyệt của kỳ cũ báo đã xác minh, không báo hết kỳ sửa
	@Test
	void suaBanGhiKyCuDaDuyetBaoDaXacMinhTruocHetKySua() throws Exception {
		String cu = banGhi(dongHo(0), "2026-10", "0", "10", CHO);
		xacMinh(this.bql, cu, duyet("Chấp nhận số đọc", Map.of())).andExpect(status().isOk());

		sua(this.kyThuat, cu, thanSua(11, "x", null)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DA_XAC_MINH"));
	}

	// AC-10: bản ghi thường (không sự cố) bị từ chối được ghi lại và phân loại như mới
	@Test
	void ghiLaiBanGhiThuongBiTuChoiThiPhanLoaiLai() throws Exception {
		String banGhi = banGhi(dongHo(100), "2026-11", "100", "90", CHO);
		xacMinh(this.bql, banGhi, tuChoi("Đọc lại")).andExpect(status().isOk());

		sua(this.kyThuat, banGhi, thanSua(120, "Đã đọc lại", null)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.trangThaiGhi").value(GHI_NHAN))
			.andExpect(jsonPath("$.data.luongTieuThu").value(20.0))
			.andExpect(jsonPath("$.data.ketQuaXacMinh").value(nullValue()))
			.andExpect(jsonPath("$.data.xacMinhLuc").value(nullValue()));

		var dong = this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi);
		JsonNode sua = NhatKyDb.chiTiet(dong.get(1));
		assertThat(sua.get("ketQuaXacMinh").get("cu").asString()).isEqualTo("Từ chối");
		assertThat(sua.has("loaiSuCo")).isFalse();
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

	/** Chèn thẳng một bản ghi của kỳ bất kỳ; trả mã bản ghi. */
	private String banGhi(String maDongHo, String ky, String kyTruoc, String hienTai, String trangThai) {
		String luong = GHI_NHAN.equals(trangThai)
				? new java.math.BigDecimal(hienTai).subtract(new java.math.BigDecimal(kyTruoc)).toPlainString() : null;
		return this.jdbc.queryForObject("""
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, luong_tieu_thu, trang_thai_ghi, ghi_chu_bat_thuong, loai_su_co)
				SELECT ?, ma_nv, ?, CAST(? AS numeric), CAST(? AS numeric), CAST(? AS numeric), ?, 'Thử',
				    CAST(? AS varchar)
				FROM nhan_vien_ky_thuat LIMIT 1 RETURNING ma_ban_ghi""", String.class, maDongHo, ky, kyTruoc, hienTai,
				luong, trangThai, LOI.equals(trangThai) ? "Đồng hồ hỏng" : null);
	}

	private String cot(String maBanGhi, String cot) {
		return this.jdbc.queryForObject("SELECT " + cot + "::text FROM bang_ghi_chi_so WHERE ma_ban_ghi = ?",
				String.class, maBanGhi);
	}

	private static Map<String, Object> suCo(String maDongHo, String loai, String ghiChu) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("maDongHo", maDongHo);
		body.put("kyGhiChiSo", "2026-11");
		body.put("loaiSuCo", loai);
		body.put("ghiChu", ghiChu);
		return body;
	}

	private static Map<String, Object> coAnh(Map<String, Object> body, String maTep) {
		body.put("maTepAnh", maTep);
		return body;
	}

	private static Map<String, Object> thanSua(Object chiSo, String lyDo, String ghiChu) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("chiSoHienTai", chiSo);
		body.put("lyDo", lyDo);
		body.put("ghiChu", ghiChu);
		return body;
	}

	private static Map<String, Object> duyet(String loai, Map<String, Object> dauVao) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("ketQua", "DUYET");
		body.put("loaiNgoaiLe", loai);
		body.putAll(dauVao);
		body.put("ghiChuXacMinh", "Đã kiểm tra");
		return body;
	}

	private static Map<String, Object> tuChoi(String ghiChu) {
		return Map.of("ketQua", "TU_CHOI", "ghiChuXacMinh", ghiChu);
	}

	private static String ma(ResultActions kq) throws Exception {
		return JSON.readTree(kq.andReturn().getResponse().getContentAsString()).get("data").get("maBanGhi").asString();
	}

	private ResultActions baoSuCo(String token, Object body) throws Exception {
		return gui(post("/api/v1/meter-readings/exception-report"), token, body);
	}

	private ResultActions xacMinh(String token, String maBanGhi, Object body) throws Exception {
		return gui(put("/api/v1/meter-readings/{ma}/verify-exception", maBanGhi), token, body);
	}

	private ResultActions sua(String token, String maBanGhi, Object body) throws Exception {
		return gui(put("/api/v1/meter-readings/{ma}", maBanGhi), token, body);
	}

	private ResultActions hangDoi(String them) throws Exception {
		return xem(this.bql, "/api/v1/meter-readings?maToaNha=" + this.toa + them);
	}

	private ResultActions danhSachDongHo(String tinhTrang) throws Exception {
		return xem(this.bql, "/api/v1/meters?maToaNha=" + this.toa + "&tinhTrangKy=" + tinhTrang);
	}

	private ResultActions xem(String token, String duongDan) throws Exception {
		return this.mockMvc.perform(get(duongDan).cookie(new Cookie("access_token", token)));
	}

	private ResultActions gui(MockHttpServletRequestBuilder r, String token, Object body) throws Exception {
		return this.mockMvc.perform(r.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token))
			.contentType(MediaType.APPLICATION_JSON)
			.content(JSON.writeValueAsString(body)));
	}

}
