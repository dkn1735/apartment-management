package vn.edu.hust.chungcu.chiso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mockingDetails;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;
import vn.edu.hust.chungcu.chiso.repository.TongHopKyQuery;
import vn.edu.hust.chungcu.chiso.service.TongHopKyService;

/**
 * API tổng hợp chỉ số cho kế toán (spec 0020). Tòa thử có mã bắt đầu bằng {@code X}; hôm
 * nay của test là 2026-11-16.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class TongHopChiSoIntegrationTest {

	private static final String BQL = "0900000002";

	private static final String KE_TOAN = "0900000004";

	private static final String CHO = "Chờ xác minh ngoại lệ";

	private static final String LOI = "Chưa ghi nhận/Đồng hồ lỗi";

	private static final String GHI_NHAN = "Đã ghi nhận";

	private static final String KY = "2026-10";

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final AtomicInteger DEM = new AtomicInteger();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@Autowired
	TongHopKyService tongHop;

	@Autowired
	TongHopKyQuery query;

	@MockitoSpyBean
	JdbcClient jdbcClient;

	String bql;

	String keToan;

	String toa;

	int soCan;

	@BeforeEach
	void setUp() throws Exception {
		this.clock.reset();
		KhoaTamTestSupport.datLai(this.jdbc);
		AuthApi auth = new AuthApi(this.mockMvc);
		this.bql = auth.accessToken(BQL);
		this.keToan = auth.accessToken(KE_TOAN);
		this.toa = "X" + (System.nanoTime() % 100_000) + "T" + DEM.incrementAndGet();
		this.soCan = 0;
		gui(post("/api/v1/buildings"), this.bql, Map.of("maToaNha", this.toa, "tenToaNha", "Tòa thử " + this.toa,
				"soTang", 1, "diaChiKhuVuc", "Khu thử"))
			.andExpect(status().isCreated());
		this.jdbc.update(
				"INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha) SELECT ma_nguoi_dung, ? FROM nguoi_dung_he_thong WHERE so_dien_thoai IN ('0900000003', '0900000005') ON CONFLICT DO NOTHING",
				this.toa);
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

	// AC-1, AC-2, AC-4, AC-5, AC-6
	@Test
	void danhSachLocSapPhanTrangVaTomTatKhop() throws Exception {
		String mot = canHo();
		String hai = canHo();
		String ba = canHo();
		banGhi(dongHo(hai, "Điện"), KY, "0", "30", GHI_NHAN);
		banGhi(dongHo(mot, "Nước"), KY, "0", "5.25", GHI_NHAN);
		banGhi(dongHo(mot, "Điện"), KY, "0", "10", GHI_NHAN);
		dongHo(ba, "Điện");

		tongHop("").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Tổng hợp chỉ số tiêu thụ phục vụ tính phí thành công"))
			.andExpect(jsonPath("$.data.totalItems").value(4))
			.andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(mot, mot, hai, ba)))
			.andExpect(jsonPath("$.data.items[*].loaiDongHo").value(contains("Điện", "Nước", "Điện", "Điện")))
			.andExpect(jsonPath("$.data.items[*].luongTieuThu").value(contains(10.0, 5.25, 30.0, 0)))
			.andExpect(jsonPath("$.data.items[*].tinhTrang").value(contains("Đủ số", "Đủ số", "Đủ số", "Chưa ghi")))
			.andExpect(jsonPath("$.data.items[0].maToaNha").value(this.toa))
			.andExpect(jsonPath("$.data.items[0].coTheTinhLai").value(false))
			.andExpect(jsonPath("$.data.items[0].doan[0].nguon").value("BAN_GHI"))
			.andExpect(jsonPath("$.data.items[0].doan[0].chiSoCuoi").value(10.0));
		tongHopOk("&sort=maCanHo").andExpect(jsonPath("$.data.items[0].maCanHo").value(mot));
		// Chỉ khóa chính đổi chiều, "Điện" vẫn trước "Nước"
		tongHopOk("&sort=maCanHo,desc")
			.andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(ba, hai, mot, mot)))
			.andExpect(jsonPath("$.data.items[2].loaiDongHo").value("Điện"));
		tongHopOk("&sort=luongTieuThu,desc")
			.andExpect(jsonPath("$.data.items[*].luongTieuThu").value(contains(30.0, 10.0, 5.25, 0)));
		tongHopOk("&loaiDongHo=Nước").andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(mot)));
		tongHopOk("&tinhTrang=Chưa ghi&tinhTrang=Chờ xác minh")
			.andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(ba)));
		tongHopOk("&q=" + hai.toLowerCase()).andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(hai)));
		tongHopOk("&size=2&page=2").andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(hai, ba)))
			.andExpect(jsonPath("$.data.totalItems").value(4))
			.andExpect(jsonPath("$.data.totalPages").value(2));

		tomTat("?maToaNha=" + this.toa).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy tóm tắt chỉ số kỳ thành công"))
			.andExpect(jsonPath("$.data.kyGhiChiSo").value(KY))
			.andExpect(jsonPath("$.data.kyHienTai").value("2026-11"))
			.andExpect(jsonPath("$.data.tamTinh").value(false))
			.andExpect(jsonPath("$.data.theoLoai[*].loaiDongHo").value(contains("Điện", "Nước")))
			.andExpect(jsonPath("$.data.theoLoai[0].tongLuongTieuThu").value(40.0))
			.andExpect(jsonPath("$.data.theoLoai[0].soDong").value(3))
			.andExpect(jsonPath("$.data.theoLoai[0].soDongTheoTinhTrang.duSo").value(2))
			.andExpect(jsonPath("$.data.theoLoai[0].soDongTheoTinhTrang.chuaGhi").value(1))
			.andExpect(jsonPath("$.data.theoLoai[1].tongLuongDuSo").value(5.25));
		tomTat("?kyGhiChiSo=2026-11&maToaNha=" + this.toa).andExpect(jsonPath("$.data.tamTinh").value(true));
	}

	// AC-2, AC-4, AC-6: thay đồng hồ giữa kỳ, đọc được và không đọc được số lúc tháo
	@Test
	void thayDongHoGiuaKy() throws Exception {
		String can = canHo();
		String cu = dongHo(can, "Điện");
		banGhi(cu, KY, "0", null, LOI);
		ngung(cu, "2026-10-15", "50");
		String moi = dongHo(can, "Điện", "2026-10-15");
		banGhi(moi, KY, "0", "7", GHI_NHAN);

		tongHop("").andExpect(jsonPath("$.data.items[0].tinhTrang").value("Đủ số"))
			.andExpect(jsonPath("$.data.items[0].luongTieuThu").value(57.0))
			.andExpect(jsonPath("$.data.items[0].doan[*].maDongHo").value(contains(cu, cu, moi)))
			.andExpect(jsonPath("$.data.items[0].doan[*].nguon").value(contains("BAN_GHI", "DOAN_NGUNG", "BAN_GHI")))
			.andExpect(jsonPath("$.data.items[0].doan[0].tinhTrang").value("Không ghi được"))
			.andExpect(jsonPath("$.data.items[0].doan[0].loaiSuCo").value("Đồng hồ hỏng"))
			.andExpect(jsonPath("$.data.items[0].doan[1].ngayNgung").value("2026-10-15"))
			.andExpect(jsonPath("$.data.items[0].doan[1].luongTieuThu").value(50.0));

		this.jdbc.update("UPDATE dong_ho_tieu_thu SET chi_so_cuoi = NULL WHERE ma_dong_ho = ?", cu);
		tongHop("").andExpect(jsonPath("$.data.items[0].tinhTrang").value("Không ghi được"))
			.andExpect(jsonPath("$.data.items[0].luongTieuThu").value(7.0))
			.andExpect(jsonPath("$.data.items[0].doan[1].tinhTrang").value("Không đọc được"));
		tomTat("?maToaNha=" + this.toa).andExpect(jsonPath("$.data.theoLoai[0].tongLuongTieuThu").value(7.0))
			.andExpect(jsonPath("$.data.theoLoai[0].tongLuongDuSo").value(0))
			.andExpect(jsonPath("$.data.theoLoai[0].soDongTheoTinhTrang.khongGhiDuoc").value(1));
	}

	// AC-2, AC-4: đoạn ngừng chờ bản ghi chờ sau kỳ ghi nhận gần nhất
	@Test
	void doanNgungChoXacMinh() throws Exception {
		String ma = dongHo(canHo(), "Điện");
		String cho = banGhi(ma, "2026-08", "0", "80", CHO);
		ngung(ma, "2026-10-15", "50");

		tongHop("").andExpect(jsonPath("$.data.items[0].tinhTrang").value("Chờ xác minh"))
			.andExpect(jsonPath("$.data.items[0].doan[0].nguon").value("DOAN_NGUNG"))
			.andExpect(jsonPath("$.data.items[0].doan[0].kyChoTinhLai").value("2026-08"))
			.andExpect(jsonPath("$.data.items[0].doan[0].luongTieuThu").value(nullValue()))
			.andExpect(jsonPath("$.data.items[0].coTheTinhLai").value(false));
		tuChoi(cho);
		tongHop("").andExpect(jsonPath("$.data.items[0].tinhTrang").value("Đủ số"))
			.andExpect(jsonPath("$.data.items[0].doan[0].luongTieuThu").value(50.0));

		// Bản ghi chờ cũ hơn kỳ ghi nhận gần nhất không giữ đoạn ngừng
		String khac = dongHo(canHo(), "Điện");
		banGhi(khac, "2026-07", "0", "99", CHO);
		banGhi(khac, "2026-08", "0", "20", GHI_NHAN);
		ngung(khac, "2026-10-15", "50");
		// Bản ghi chờ chính là bản ghi kỳ ngừng: hai đoạn cùng chờ
		String baDoan = dongHo(canHo(), "Điện");
		banGhi(baDoan, KY, "0", "80", CHO);
		ngung(baDoan, "2026-10-15", "50");
		tongHop("").andExpect(jsonPath("$.data.items[1].doan[0].tinhTrang").value("Hợp lệ"))
			.andExpect(jsonPath("$.data.items[1].doan[0].chiSoDau").value(20.0))
			.andExpect(jsonPath("$.data.items[1].doan[0].luongTieuThu").value(30.0))
			.andExpect(jsonPath("$.data.items[2].doan[*].tinhTrang").value(contains("Chờ xác minh", "Chờ xác minh")));
	}

	// AC-3, AC-4: dây chuyền của kỳ chờ
	@Test
	void coTheTinhLaiVaMatNhanSauKhiDuyet() throws Exception {
		String ma = dongHo(canHo(), "Điện");
		banGhi(ma, "2026-08", "0", "100", GHI_NHAN);
		String thang9 = banGhi(ma, "2026-09", "100", "105", CHO);
		banGhi(ma, KY, "100", "110", GHI_NHAN);
		// Kỳ 8 chờ nhưng kỳ 9 đã ghi nhận: kỳ 10 không nằm trong dây chuyền của kỳ 8
		String khac = dongHo(canHo(), "Điện");
		banGhi(khac, "2026-08", "0", "10", CHO);
		banGhi(khac, "2026-09", "0", "20", GHI_NHAN);
		banGhi(khac, KY, "20", "30", GHI_NHAN);

		tongHop("").andExpect(jsonPath("$.data.items[0].tinhTrang").value("Đủ số"))
			.andExpect(jsonPath("$.data.items[0].coTheTinhLai").value(true))
			.andExpect(jsonPath("$.data.items[0].luongTieuThu").value(10.0))
			.andExpect(jsonPath("$.data.items[0].doan[0].kyChoTinhLai").value("2026-09"))
			.andExpect(jsonPath("$.data.items[1].coTheTinhLai").value(false));
		tongHop("&coTheTinhLai=true").andExpect(jsonPath("$.data.totalItems").value(1));
		tongHop("&coTheTinhLai=false").andExpect(jsonPath("$.data.totalItems").value(1));
		tomTat("?maToaNha=" + this.toa).andExpect(jsonPath("$.data.theoLoai[0].soDongCoTheTinhLai").value(1));

		gui(put("/api/v1/meter-readings/{ma}/verify-exception", thang9), this.bql,
				Map.of("ketQua", "DUYET", "loaiNgoaiLe", "Chấp nhận số đọc", "ghiChuXacMinh", "Đã kiểm tra"))
			.andExpect(status().isOk());
		tongHop("").andExpect(jsonPath("$.data.items[0].luongTieuThu").value(5.0))
			.andExpect(jsonPath("$.data.items[0].coTheTinhLai").value(false))
			.andExpect(jsonPath("$.data.items[0].doan[0].kyChoTinhLai").value(nullValue()));
	}

	// AC-3: nhãn đọc đúng cột
	@Test
	void nhanCuaBanGhi() throws Exception {
		String tang = banGhi(dongHo(canHo(), "Điện"), KY, "0", "90", GHI_NHAN);
		this.jdbc.update("UPDATE bang_ghi_chi_so SET tang_bat_thuong = true, sua_luc = now(), ma_nguoi_sua ="
				+ " (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?) WHERE ma_ban_ghi = ?", BQL,
				tang);
		String quayVong = banGhi(dongHo(canHo(), "Điện"), KY, "5000", "40", CHO);
		gui(put("/api/v1/meter-readings/{ma}/verify-exception", quayVong), this.bql, Map.of("ketQua", "DUYET",
				"loaiNgoaiLe", "Quay vòng số", "giaTriQuayVong", 10000, "ghiChuXacMinh", "Đã kiểm tra"))
			.andExpect(status().isOk());
		tuChoi(banGhi(dongHo(canHo(), "Điện"), KY, "100", "90", CHO));

		tongHop("").andExpect(jsonPath("$.data.items[0].doan[0].tangBatThuong").value(true))
			.andExpect(jsonPath("$.data.items[0].doan[0].daSua").value(true))
			.andExpect(jsonPath("$.data.items[0].doan[0].maBanGhi").value(tang))
			.andExpect(jsonPath("$.data.items[1].doan[0].loaiNgoaiLe").value("Quay vòng số"))
			.andExpect(jsonPath("$.data.items[1].doan[0].ghiChuXacMinh").value(nullValue()))
			.andExpect(jsonPath("$.data.items[1].luongTieuThu").value(5040.0))
			.andExpect(jsonPath("$.data.items[2].doan[0].biTuChoi").value(true))
			.andExpect(jsonPath("$.data.items[2].doan[0].ghiChuXacMinh").value("Chụp lại số"))
			.andExpect(jsonPath("$.data.items[2].tinhTrang").value("Không ghi được"));
	}

	// AC-1, AC-2
	@Test
	void tapDongTheoNgayLapVaNgayNgung() throws Exception {
		dongHo(canHo(), "Điện", "2026-11-01");
		String ngungTruoc = dongHo(canHo(), "Điện");
		ngung(ngungTruoc, "2026-09-30", "5");
		String ngungSau = canHo();
		ngung(dongHo(ngungSau, "Điện"), "2026-11-01", "5");
		String ngungTrong = canHo();
		ngung(dongHo(ngungTrong, "Điện"), "2026-10-01", "5");
		canHo();

		tongHop("").andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(ngungSau, ngungTrong)))
			.andExpect(jsonPath("$.data.items[0].tinhTrang").value("Chưa ghi"))
			.andExpect(jsonPath("$.data.items[0].doan[*].nguon").value(contains("BAN_GHI")))
			.andExpect(jsonPath("$.data.items[1].doan[*].nguon").value(contains("DOAN_NGUNG")));
	}

	// AC-5, AC-6, AC-9
	@Test
	void kiemThamSo() throws Exception {
		xem(this.keToan, "/api/v1/meter-readings/batch").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn kỳ"));
		xem(this.keToan,
				"/api/v1/meter-readings/batch?maToaNha=KHONGCO&kyGhiChiSo=2026-12&tinhTrang=X&sort=createdAt,desc")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[*].field").value(contains("kyGhiChiSo", "tinhTrang", "sort")));
		xem(this.keToan, "/api/v1/meter-readings/batch?kyGhiChiSo=2026-10&maToaNha=KHONGCO")
			.andExpect(status().isNotFound());
		xem(this.keToan, "/api/v1/meter-readings/batch/summary?kyGhiChiSo=11&maToaNha=KHONGCO")
			.andExpect(status().isBadRequest());
		xem(this.keToan, "/api/v1/meter-readings/batch/summary?maToaNha=KHONGCO").andExpect(status().isNotFound());
		xem(this.keToan, "/api/v1/meter-readings/batch?kyGhiChiSo=2026-10&maToaNha=" + this.toa.toLowerCase())
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items").value(empty()));
		tomTat("?maToaNha=" + this.toa).andExpect(jsonPath("$.data.theoLoai[*].soDong").value(contains(0, 0)));
	}

	// AC-9
	@Test
	void chiKeToanDuocGoi() throws Exception {
		AuthApi auth = new AuthApi(this.mockMvc);
		for (String so : List.of("0900000001", BQL, "0900000003", "0900000005", "0900000006", "0900000007")) {
			String token = auth.accessToken(so);
			xem(token, "/api/v1/meter-readings/batch").andExpect(status().isForbidden());
			xem(token, "/api/v1/meter-readings/batch/summary").andExpect(status().isForbidden());
		}
	}

	// AC-7, AC-8
	@Test
	void serviceDungChungVaSoCauSqlKhongTangTheoSoDong() throws Exception {
		YearMonth ky = YearMonth.parse(KY);
		banGhi(dongHo(canHo(), "Điện"), KY, "0", "1", GHI_NHAN);
		dongHo(canHo(), "Điện");
		clearInvocations(this.jdbcClient);
		assertThat(this.tongHop.theoKy(ky, List.of(this.toa))).hasSize(2);
		long hai = soCau();
		dongHo(canHo(), "Điện");
		dongHo(canHo(), "Nước");
		clearInvocations(this.jdbcClient);
		List<DongTongHop> dong = this.tongHop.theoKy(ky, List.of(this.toa));
		assertThat(dong).hasSize(4);
		assertThat(soCau()).isEqualTo(hai).isEqualTo(3);

		List<String> quaApi = new ArrayList<>();
		for (int trang = 1; trang <= 2; trang++) {
			String than = tongHop("&size=2&page=" + trang).andReturn().getResponse().getContentAsString();
			JSON.readTree(than)
				.get("data")
				.get("items")
				.forEach(d -> quaApi.add(d.get("maCanHo").asString() + d.get("loaiDongHo").asString()));
		}
		assertThat(quaApi).containsExactlyElementsOf(dong.stream().map(d -> d.maCanHo() + d.loaiDongHo()).toList());

		clearInvocations(this.jdbcClient);
		assertThat(this.tongHop.theoKy(ky, List.of())).isEmpty();
		assertThat(soCau()).isZero();
		assertThatThrownBy(() -> this.tongHop.theoKy(YearMonth.of(2026, 12), List.of(this.toa)))
			.isInstanceOf(IllegalArgumentException.class);
	}

	// AC-8: mã căn đi trong một tham số mảng
	@Test
	void vaiNghinMaCanTrongMotMang() throws Exception {
		String can = canHo();
		String ma = dongHo(can, "Điện");
		List<String> maCanHo = new ArrayList<>(IntStream.range(0, 40_000).mapToObj(i -> "Z-" + i).toList());
		maCanHo.add(can);
		assertThat(this.query.dongHoCuaKy(YearMonth.parse(KY), maCanHo)).singleElement()
			.satisfies(d -> assertThat(d.maDongHo()).isEqualTo(ma));
	}

	// AC-5, AC-6: kỳ hiện tại tính theo múi giờ ứng dụng, không theo UTC
	@Test
	void kyHienTaiTheoMuiGioUngDung() throws Exception {
		// 00:30 ngày 01/12 giờ Việt Nam, vẫn là 30/11 theo UTC
		this.clock.set(Instant.parse("2026-11-30T17:30:00Z"));
		// Đăng nhập lại: token lấy ở setUp đã hết hạn sau khi tua giờ
		this.keToan = new AuthApi(this.mockMvc).accessToken(KE_TOAN);
		tomTat("").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.kyHienTai").value("2026-12"))
			.andExpect(jsonPath("$.data.kyGhiChiSo").value("2026-11"))
			.andExpect(jsonPath("$.data.tamTinh").value(false));
		xem(this.keToan, "/api/v1/meter-readings/batch?kyGhiChiSo=2026-12&maToaNha=" + this.toa)
			.andExpect(status().isOk());

		this.clock.set(Instant.parse("2026-11-30T16:59:59Z"));
		this.keToan = new AuthApi(this.mockMvc).accessToken(KE_TOAN);
		tomTat("").andExpect(jsonPath("$.data.kyHienTai").value("2026-11"))
			.andExpect(jsonPath("$.data.kyGhiChiSo").value("2026-10"));
		xem(this.keToan, "/api/v1/meter-readings/batch?kyGhiChiSo=2026-12&maToaNha=" + this.toa)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Kỳ không được sau kỳ hiện tại"));
	}

	// AC-5: cùng lượng thì mã căn tăng dần rồi "Điện" trước "Nước", dù đang sắp giảm
	@Test
	void sapTheoLuongGiuKhoaPhuTangDan() throws Exception {
		String mot = canHo();
		String hai = canHo();
		banGhi(dongHo(hai, "Điện"), KY, "0", "10", GHI_NHAN);
		banGhi(dongHo(mot, "Nước"), KY, "0", "10", GHI_NHAN);
		banGhi(dongHo(mot, "Điện"), KY, "0", "10", GHI_NHAN);

		for (String chieu : List.of("asc", "desc")) {
			tongHopOk("&sort=luongTieuThu," + chieu)
				.andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(mot, mot, hai)))
				.andExpect(jsonPath("$.data.items[*].loaiDongHo").value(contains("Điện", "Nước", "Điện")));
		}
		// q so chuỗi thường, ký tự đại diện của LIKE không có nghĩa gì
		tongHopOk("&q=%").andExpect(jsonPath("$.data.items").value(empty()));
	}

	// AC-2, AC-3: nhiều kỳ chờ thì lấy kỳ nhỏ nhất, kể cả khi chưa có kỳ ghi nhận nào
	// trước đó
	@Test
	void kyChoTinhLaiLaKyChoNhoNhat() throws Exception {
		String chuaCoMoc = dongHo(canHo(), "Điện");
		banGhi(chuaCoMoc, "2026-08", "0", "10", CHO);
		banGhi(chuaCoMoc, "2026-09", "0", "20", CHO);
		banGhi(chuaCoMoc, KY, "0", "30", GHI_NHAN);
		String ngungCho = dongHo(canHo(), "Điện");
		banGhi(ngungCho, "2026-07", "0", "5", GHI_NHAN);
		banGhi(ngungCho, "2026-08", "5", "10", CHO);
		banGhi(ngungCho, "2026-09", "5", "20", CHO);
		ngung(ngungCho, "2026-10-15", "50");

		tongHop("").andExpect(jsonPath("$.data.items[0].doan[0].kyChoTinhLai").value("2026-08"))
			.andExpect(jsonPath("$.data.items[0].coTheTinhLai").value(true))
			.andExpect(jsonPath("$.data.items[1].doan[0].tinhTrang").value("Chờ xác minh"))
			.andExpect(jsonPath("$.data.items[1].doan[0].chiSoDau").value(5.0))
			.andExpect(jsonPath("$.data.items[1].doan[0].kyChoTinhLai").value("2026-08"));
	}

	// AC-1, AC-8: trạng thái căn không ảnh hưởng; đọc không ghi nhật ký; không trả ghi
	// chú của kỹ thuật
	@Test
	void chiDocVaKhongLoGhiChuKyThuat() throws Exception {
		String can = canHo();
		banGhi(dongHo(can, "Điện"), KY, "0", "3", GHI_NHAN);
		this.jdbc.update("UPDATE can_ho SET trang_thai_su_dung = 'Đang sửa chữa' WHERE ma_can_ho = ?", can);
		long nhatKy = demNhatKy();

		String than = tongHopOk("").andExpect(jsonPath("$.data.items[*].maCanHo").value(contains(can)))
			.andReturn()
			.getResponse()
			.getContentAsString();
		tomTat("?maToaNha=" + this.toa).andExpect(status().isOk());

		assertThat(than).doesNotContain("ghiChuBatThuong", "\"Thử\"");
		assertThat(demNhatKy()).isEqualTo(nhatKy);
	}

	// AC-9
	@Test
	void chuaDangNhapNhan401() throws Exception {
		this.mockMvc.perform(get("/api/v1/meter-readings/batch?kyGhiChiSo=" + KY)).andExpect(status().isUnauthorized());
		this.mockMvc.perform(get("/api/v1/meter-readings/batch/summary")).andExpect(status().isUnauthorized());
	}

	// AC-13: chỉ kiểm các dòng được nêu tên
	@Test
	void duLieuMau() {
		List<DongTongHop> thang6 = this.tongHop.theoKy(YearMonth.of(2026, 6), List.of("A"));
		DongTongHop thay = dong(thang6, "A-0301", "Điện");
		assertThat(thay.tinhTrang()).isEqualTo("Chưa ghi");
		assertThat(thay.luongTieuThu()).isEqualByComparingTo(new BigDecimal("155.50"));
		assertThat(thay.doan()).extracting(d -> d.soSeri() + " " + d.nguon() + " " + d.tinhTrang())
			.containsExactly("SEED-DH-005 DOAN_NGUNG Hợp lệ", "SEED-DH-009 BAN_GHI Chưa ghi");
		assertThat(thay.doan().get(0).ngayNgung()).isEqualTo(LocalDate.of(2026, 6, 15));

		List<DongTongHop> thang7 = this.tongHop.theoKy(YearMonth.of(2026, 7), List.of("A"));
		DongTongHop khongDoc = dong(thang7, "A-0103", "Nước");
		assertThat(khongDoc.tinhTrang()).isEqualTo("Không ghi được");
		assertThat(khongDoc.doan()).extracting(d -> d.soSeri() + " " + d.tinhTrang())
			.containsExactly("SEED-DH-006 Không đọc được");

		assertThat(List.of(thang6, thang7)).flatMap(d -> d)
			.flatExtracting(DongTongHop::doan)
			.extracting(d -> d.soSeri())
			.doesNotContain("SEED-DH-007", "SEED-DH-008");
	}

	private static DongTongHop dong(List<DongTongHop> dong, String maCanHo, String loai) {
		return dong.stream()
			.filter(d -> d.maCanHo().equals(maCanHo) && d.loaiDongHo().equals(loai))
			.findFirst()
			.orElseThrow();
	}

	private long demNhatKy() {
		return this.jdbc.queryForObject("SELECT count(*) FROM nhat_ky_he_thong", Long.class);
	}

	private long soCau() {
		return mockingDetails(this.jdbcClient).getInvocations()
			.stream()
			.filter(i -> i.getMethod().getName().equals("sql"))
			.count();
	}

	private String canHo() throws Exception {
		int so = ++this.soCan;
		gui(post("/api/v1/apartments"), this.bql, Map.of("maTang", this.toa + "-01", "soCan", so, "dienTich", 60))
			.andExpect(status().isCreated());
		return this.toa + "-010" + so;
	}

	private String dongHo(String maCanHo, String loai) throws Exception {
		return dongHo(maCanHo, loai, "2026-01-01");
	}

	private String dongHo(String maCanHo, String loai, String ngayLap) throws Exception {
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
	private void ngung(String maDongHo, String ngay, String chiSoCuoi) {
		this.jdbc.update(
				"UPDATE dong_ho_tieu_thu SET trang_thai_dong_ho = 'Ngừng sử dụng', ly_do_ngung = 'Thử',"
						+ " ngay_ngung = CAST(? AS date), chi_so_cuoi = CAST(? AS numeric) WHERE ma_dong_ho = ?",
				ngay, chiSoCuoi, maDongHo);
	}

	/** Chèn thẳng một bản ghi của kỳ bất kỳ; trả mã bản ghi. */
	private String banGhi(String maDongHo, String ky, String kyTruoc, String hienTai, String trangThai) {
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

	private void tuChoi(String maBanGhi) throws Exception {
		gui(put("/api/v1/meter-readings/{ma}/verify-exception", maBanGhi), this.bql,
				Map.of("ketQua", "TU_CHOI", "ghiChuXacMinh", "Chụp lại số"))
			.andExpect(status().isOk());
	}

	private ResultActions tongHop(String them) throws Exception {
		return xem(this.keToan, "/api/v1/meter-readings/batch?kyGhiChiSo=" + KY + "&maToaNha=" + this.toa + them);
	}

	private ResultActions tongHopOk(String them) throws Exception {
		return tongHop(them).andExpect(status().isOk());
	}

	private ResultActions tomTat(String thamSo) throws Exception {
		return xem(this.keToan, "/api/v1/meter-readings/batch/summary" + thamSo);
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
