package vn.edu.hust.chungcu.chiso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.chiso.service.AnhBanGhiService;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.tep.DonTepChuaGan;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.TepService;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * Ảnh minh chứng chỉ số (spec 0021, AC-2 đến AC-9). Tòa thử có mã bắt đầu bằng {@code M};
 * hôm nay của test là 2026-11-16.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class AnhChiSoIntegrationTest {

	private static final String BQL = "0900000002";

	private static final String KY_THUAT = "0900000003";

	private static final String KE_TOAN = "0900000004";

	private static final String CU_DAN = "0900000007";

	private static final String CHO = "Chờ xác minh ngoại lệ";

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final AtomicInteger DEM = new AtomicInteger();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

	@Autowired
	AppProperties properties;

	@Autowired
	TepService tepService;

	@Autowired
	DonTepChuaGan donTep;

	@Autowired
	AnhBanGhiService anhService;

	@Autowired
	PlatformTransactionManager transactionManager;

	AuthApi auth;

	AnhApi anhApi;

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
		this.anhApi = new AnhApi(this.mockMvc);
		this.nhatKy = new NhatKyDb(this.jdbc);
		dangNhapLai();
		this.toa = "M" + (System.nanoTime() % 100_000) + "D" + DEM.incrementAndGet();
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
		String cuaToaThu = "SELECT ma_dong_ho FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'M%'";
		this.jdbc.update("DELETE FROM bang_ghi_chi_so WHERE ma_dong_ho IN (" + cuaToaThu + ")");
		this.jdbc.update("DELETE FROM tep_luu_tru");
		this.jdbc.update("DELETE FROM dong_ho_tieu_thu WHERE ma_can_ho LIKE 'M%'");
		this.jdbc.update("DELETE FROM can_ho WHERE ma_tang LIKE 'M%'");
		this.jdbc.update("DELETE FROM tang WHERE ma_toa_nha LIKE 'M%'");
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_toa_nha LIKE 'M%'");
		this.jdbc.update("DELETE FROM toa_nha WHERE ma_toa_nha LIKE 'M%'");
		this.clock.reset();
	}

	// AC-2, AC-4, AC-5, AC-7, AC-8
	@Test
	void taiLenGhiChiSoGiamRoiXemAnh() throws Exception {
		byte[] anh = AnhApi.JPEG;
		String maTep = data(this.anhApi.tai(this.kyThuat, AnhApi.tep("../../etc/passwd", anh))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.message").value("Tải ảnh lên thành công"))
			.andExpect(jsonPath("$.data.loaiNoiDung").value("image/jpeg"))
			.andExpect(jsonPath("$.data.dungLuongByte").value(anh.length))
			.andExpect(jsonPath("$.data.taiLuc").value("2026-11-16T01:00:00Z"))).get("maTep").asString();
		assertThat(maTep).matches("^TLT[0-9]{8}$");
		Map<String, Object> dong = this.jdbc.queryForMap("SELECT * FROM tep_luu_tru WHERE ma_tep = ?", maTep);
		assertThat(dong.get("ten_goc")).isEqualTo("passwd");
		assertThat(dong.get("gan_luc")).isNull();
		assertThat(dong.get("sha256"))
			.isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(anh)));
		assertThat((String) dong.get("khoa_luu_tru")).matches("2026/11/[0-9a-f-]{36}");
		assertThat(Files.readAllBytes(tepTrenDia(maTep))).isEqualTo(anh);

		String maDongHo = dongHo(100);
		String banGhi = data(ghi(coAnh(giam(maDongHo, 90), maTep)).andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.trangThaiGhi").value(CHO))
			.andExpect(jsonPath("$.data.maTepAnh").value(maTep))).get("maBanGhi").asString();
		assertThat(ganLuc(maTep)).isNotNull();
		assertThat(this.jdbc.queryForObject("SELECT anh_minh_chung FROM bang_ghi_chi_so WHERE ma_ban_ghi = ?",
				String.class, banGhi))
			.isEqualTo(maTep);
		assertThat(NhatKyDb.chiTiet(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi).get(0))
			.get("anhMinhChung")
			.asString()).isEqualTo(maTep);
		doc(this.bql, "/api/v1/meters/" + maDongHo + "/readings/previous")
			.andExpect(jsonPath("$.data.banGhiKyHienTai.maTepAnh").value(maTep));
		doc(this.bql, "/api/v1/meter-readings?maToaNha=" + this.toa)
			.andExpect(jsonPath("$.data.items[0].banGhi.maTepAnh").value(maTep));

		for (String token : List.of(this.bql, this.kyThuat)) {
			doc(token, "/api/v1/meter-readings/" + banGhi + "/photo").andExpect(status().isOk())
				.andExpect(content().bytes(anh))
				.andExpect(header().string("Content-Type", "image/jpeg"))
				.andExpect(header().longValue("Content-Length", anh.length))
				.andExpect(header().stringValues("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("Content-Disposition", "inline; filename=\"anh-" + banGhi + ".jpg\""))
				.andExpect(header().stringValues("Cache-Control", "private, no-store"))
				.andExpect(header().stringValues("Content-Security-Policy", "default-src 'none'; sandbox"));
		}
	}

	// AC-8: lỗi xem ảnh
	@Test
	void xemAnhTheoQuyenVaPhamVi() throws Exception {
		String maTep = this.anhApi.maTep(this.kyThuat);
		String coAnh = maBanGhi(ghi(coAnh(than(dongHo(0), 5), maTep)));
		String khongAnh = maBanGhi(ghi(than(dongHo(0), 5)));

		for (String sai : List.of(khongAnh, "SAI", "BG99999999")) {
			doc(this.bql, "/api/v1/meter-readings/" + sai + "/photo").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
		}
		for (String taiKhoan : List.of(KE_TOAN, CU_DAN)) {
			doc(this.auth.accessToken(taiKhoan), "/api/v1/meter-readings/" + coAnh + "/photo")
				.andExpect(status().isForbidden());
		}
		this.mockMvc.perform(get("/api/v1/meter-readings/{ma}/photo", coAnh)).andExpect(status().isUnauthorized());
		// Hiện mọi nhân viên phụ trách mọi tòa, nên ca ngoài phạm vi phải gọi thẳng
		// service
		PhamViTruyCap toaKhac = new PhamViTruyCap("ND00000002", Set.of(VaiTro.BAN_QUAN_LY), List.of(), List.of());
		assertThatThrownBy(() -> this.anhService.xem(toaKhac, coAnh)).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.getErrorCode()).isEqualTo("NOT_FOUND"));

		Files.delete(tepTrenDia(maTep));
		doc(this.bql, "/api/v1/meter-readings/" + coAnh + "/photo").andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"));
	}

	// AC-2, AC-3
	@Test
	void taiLenNhanDienTheoByteVaBaoLoi() throws Exception {
		byte[] png = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1 };
		this.anhApi.tai(this.bql, AnhApi.tep("gia.jpg", png))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.loaiNoiDung").value("image/png"));
		this.anhApi.tai(this.bql, AnhApi.tep("a", "RIFF1234WEBPxx".getBytes()))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.loaiNoiDung").value("image/webp"));
		long soDong = soTep();
		long soTrenDia = soTepTrenDia();

		this.anhApi.tai(this.bql, AnhApi.tep("a.jpg", "<html><body></body></html>".getBytes()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("TEP_LOAI_KHONG_HO_TRO"))
			.andExpect(jsonPath("$.message").value("Chỉ nhận ảnh JPEG, PNG hoặc WebP."));
		this.anhApi.tai(this.bql, AnhApi.tep("a.jpg", new byte[0]))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[*].field").value(contains("tep")));
		for (var thieu : List.of(multipart(AnhApi.DUONG_DAN),
				multipart(AnhApi.DUONG_DAN).file(new MockMultipartFile("sai", "a.jpg", "image/jpeg", AnhApi.JPEG)),
				multipart(AnhApi.DUONG_DAN).param("tep", "chữ"))) {
			this.mockMvc
				.perform(
						thieu.header("X-Requested-With", "XMLHttpRequest").cookie(new Cookie("access_token", this.bql)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[*].field").value(contains("tep")));
		}
		gui(post(AnhApi.DUONG_DAN), this.bql, Map.of()).andExpect(status().isUnsupportedMediaType())
			.andExpect(jsonPath("$.errorCode").value("UNSUPPORTED_MEDIA_TYPE"));
		this.anhApi.tai(this.bql, AnhApi.tep("a.jpg", Arrays.copyOf(AnhApi.JPEG, 10 * 1024 * 1024 + 1)))
			.andExpect(status().isContentTooLarge())
			.andExpect(jsonPath("$.errorCode").value("PAYLOAD_TOO_LARGE"));
		for (String taiKhoan : List.of(KE_TOAN, CU_DAN)) {
			this.anhApi.tai(this.auth.accessToken(taiKhoan), AnhApi.tep("a.jpg", AnhApi.JPEG))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
		}
		this.mockMvc
			.perform(multipart(AnhApi.DUONG_DAN).file(AnhApi.tep("a.jpg", AnhApi.JPEG))
				.header("X-Requested-With", "XMLHttpRequest"))
			.andExpect(status().isUnauthorized());
		assertThat(soTep()).isEqualTo(soDong);
		assertThat(soTepTrenDia()).isEqualTo(soTrenDia);

		this.anhApi.tai(this.bql, AnhApi.tep("a.jpg", Arrays.copyOf(AnhApi.JPEG, 10 * 1024 * 1024)))
			.andExpect(status().isCreated());
	}

	// AC-4: mã tệp là trường cuối của cả ba body
	@Test
	void maTepSaiDinhDang() throws Exception {
		for (Object sai : List.of("TLT1", "", " TLT00000001", 5)) {
			ghi(Map.of("maTepAnh", sai)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[*].field")
					.value(contains("maDongHo", "kyGhiChiSo", "chiSoHienTai", "maTepAnh")))
				.andExpect(jsonPath("$.errors[3].message").value("Mã ảnh không hợp lệ"));
		}
		baoSuCo(Map.of("maTepAnh", "x")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field")
				.value(contains("maDongHo", "kyGhiChiSo", "loaiSuCo", "ghiChu", "maTepAnh")));
		sua("BG99999999", Map.of("maTepAnh", "x")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("chiSoHienTai", "lyDo", "maTepAnh")));
	}

	// AC-4: gắn sai
	@Test
	void tepKhongGanDuoc() throws Exception {
		String cuaBql = this.anhApi.maTep(this.bql);
		String daGan = this.anhApi.maTep(this.kyThuat);
		ghi(coAnh(than(dongHo(0), 5), daGan)).andExpect(status().isCreated());
		String maDongHo = dongHo(0);

		for (String maTep : List.of(cuaBql, daGan, "TLT99999999")) {
			khongGanDuoc(ghi(coAnh(than(maDongHo, 5), maTep)));
			khongGanDuoc(baoSuCo(coAnh(suCo(maDongHo, "Đồng hồ hỏng"), maTep)));
		}
		assertThat(soBanGhi(maDongHo)).isZero();
		assertThat(ganLuc(cuaBql)).isNull();
	}

	// AC-4, AC-9: quá 24 giờ mà job chưa chạy thì vẫn gắn được, job chạy rồi thì không
	@Test
	void hanGanChiDoJobDon() throws Exception {
		String chuaDon = this.anhApi.maTep(this.kyThuat);
		troiQua(Duration.ofHours(25));
		ghi(coAnh(than(dongHo(0), 5), chuaDon)).andExpect(status().isCreated());

		String biDon = this.anhApi.maTep(this.kyThuat);
		troiQua(Duration.ofHours(25));
		this.donTep.chay();
		khongGanDuoc(ghi(coAnh(than(dongHo(0), 5), biDon)));
	}

	// AC-4: thao tác hỏng sau khi gắn thì tệp vẫn chưa gắn và gửi lại được
	@Test
	void rollbackTraTepVeChuaGan() throws Exception {
		String maTep = this.anhApi.maTep(this.kyThuat);
		String maDongHo = dongHo(0);
		this.jdbc.execute("CREATE FUNCTION thu_chan_ghi() RETURNS trigger LANGUAGE plpgsql AS "
				+ "'BEGIN RAISE EXCEPTION ''thu''; END'");
		this.jdbc.execute("CREATE TRIGGER thu_chan_ghi BEFORE INSERT ON bang_ghi_chi_so "
				+ "FOR EACH ROW EXECUTE FUNCTION thu_chan_ghi()");
		try {
			assertThat(ghi(coAnh(than(maDongHo, 5), maTep)).andReturn().getResponse().getStatus())
				.isGreaterThanOrEqualTo(400);
		}
		finally {
			this.jdbc.execute("DROP TRIGGER thu_chan_ghi ON bang_ghi_chi_so");
			this.jdbc.execute("DROP FUNCTION thu_chan_ghi()");
		}
		assertThat(ganLuc(maTep)).isNull();
		ghi(coAnh(than(maDongHo, 5), maTep)).andExpect(status().isCreated());
	}

	// AC-4: hai request song song cùng một tệp
	@Test
	void ganSongSongChiMotBenThang() throws Exception {
		for (int lan = 0; lan < 5; lan++) {
			String maTep = this.anhApi.maTep(this.kyThuat);
			Map<String, Object> mot = coAnh(than(dongHo(0), 5), maTep);
			Map<String, Object> hai = coAnh(than(dongHo(0), 5), maTep);
			CountDownLatch batDau = new CountDownLatch(1);
			List<CompletableFuture<Integer>> chay = Stream.of(mot, hai)
				.map(body -> CompletableFuture.supplyAsync(() -> {
					try {
						batDau.await();
						return ghi(body).andReturn().getResponse().getStatus();
					}
					catch (Exception ex) {
						throw new IllegalStateException(ex);
					}
				}))
				.toList();
			batDau.countDown();
			assertThat(chay.stream().map(CompletableFuture::join).toList()).containsExactlyInAnyOrder(201, 422);
		}
	}

	// AC-5
	@Test
	void anhBatBuocKhiKetQuaChoXacMinh() throws Exception {
		String maDongHo = dongHo(100);
		ghi(than(maDongHo, 90)).andExpect(jsonPath("$.errorCode").value("CHISO_CHI_SO_GIAM"));
		canAnh(ghi(giam(maDongHo, 90)));
		Map<String, Object> niemPhong = suCo(maDongHo, "Đứt niêm phong");
		niemPhong.put("chiSoHienTai", 130);
		canAnh(baoSuCo(niemPhong));
		assertThat(soBanGhi(maDongHo)).isZero();

		for (String loai : List.of("Đồng hồ hỏng", "Không tiếp cận được")) {
			baoSuCo(suCo(dongHo(0), loai)).andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.maTepAnh").value(nullValue()));
		}
		String maTep = this.anhApi.maTep(this.kyThuat);
		String banGhi = maBanGhi(baoSuCo(coAnh(niemPhong, maTep)).andExpect(jsonPath("$.data.maTepAnh").value(maTep)));
		// AC-6: nhật ký báo sự cố cũng ghi mã ảnh
		assertThat(chiTietCuoi(banGhi).get("anhMinhChung").asString()).isEqualTo(maTep);
	}

	// AC-5: bản ghi đã ghi nhận mà sửa thành chờ xác minh thì cũng phải có ảnh
	@Test
	void suaThanhChoXacMinhPhaiCoAnh() throws Exception {
		String banGhi = maBanGhi(ghi(than(dongHo(100), 110)));
		Map<String, Object> giamSo = thanSua(90);
		giamSo.put("ghiChu", "Quay vòng");
		giamSo.put("xacNhanBatThuong", true);

		canAnh(sua(banGhi, giamSo));

		assertThat(this.jdbc.queryForObject("SELECT trang_thai_ghi FROM bang_ghi_chi_so WHERE ma_ban_ghi = ?",
				String.class, banGhi))
			.isEqualTo("Đã ghi nhận");
		sua(banGhi, coAnh(giamSo, this.anhApi.maTep(this.kyThuat))).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.trangThaiGhi").value(CHO));
	}

	// AC-6: xác minh không nhận maTepAnh và không đổi ảnh
	@Test
	void xacMinhKhongDoiAnh() throws Exception {
		String anh = this.anhApi.maTep(this.kyThuat);
		String banGhi = maBanGhi(ghi(coAnh(giam(dongHo(100), 90), anh)));
		String anhLa = this.anhApi.maTep(this.bql);

		gui(put("/api/v1/meter-readings/{ma}/verify-exception", banGhi), this.bql,
				Map.of("ketQua", "TU_CHOI", "ghiChuXacMinh", "Ảnh mờ", "maTepAnh", anhLa))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.maTepAnh").value(anh));

		assertThat(ganLuc(anhLa)).isNull();
	}

	// AC-8: loại và đuôi tên theo nội dung của tệp
	@Test
	void xemAnhPngVaWebpDungLoaiVaDuoi() throws Exception {
		byte[] png = { (byte) 0x89, 'P', 'N', 'G', 13, 10, 0x1A, 10, 1 };
		byte[] webp = "RIFF1234WEBPxx".getBytes();
		for (var ca : List.of(Map.entry("png", png), Map.entry("webp", webp))) {
			String maTep = data(
					this.anhApi.tai(this.kyThuat, AnhApi.tep("a.jpg", ca.getValue())).andExpect(status().isCreated()))
				.get("maTep")
				.asString();
			String banGhi = maBanGhi(ghi(coAnh(than(dongHo(0), 5), maTep)));

			doc(this.bql, "/api/v1/meter-readings/" + banGhi + "/photo").andExpect(status().isOk())
				.andExpect(content().bytes(ca.getValue()))
				.andExpect(header().string("Content-Type", "image/" + ca.getKey()))
				.andExpect(header().string("Content-Disposition",
						"inline; filename=\"anh-" + banGhi + "." + ca.getKey() + "\""));
		}
	}

	// AC-5, AC-6: bản ghi chờ có từ trước, chưa có ảnh
	@Test
	void suaBanGhiChoCuPhaiThemAnh() throws Exception {
		String maDongHo = dongHo(100);
		this.jdbc.update("""
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, trang_thai_ghi, ghi_chu_bat_thuong)
				SELECT ?, ma_nv, '2026-11', 100, 90, 'Chờ xác minh ngoại lệ', 'Thử'
				FROM nhan_vien_ky_thuat LIMIT 1""", maDongHo);
		String banGhi = this.jdbc.queryForObject("SELECT ma_ban_ghi FROM bang_ghi_chi_so WHERE ma_dong_ho = ?",
				String.class, maDongHo);
		Map<String, Object> khongDoi = thanSua(90);
		khongDoi.put("ghiChu", "Thử");

		canAnh(sua(banGhi, khongDoi));
		khongDoi.put("xacNhanBatThuong", true);
		String maTep = this.anhApi.maTep(this.kyThuat);
		sua(banGhi, coAnh(khongDoi, maTep)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.maTepAnh").value(maTep))
			.andExpect(jsonPath("$.data.trangThaiGhi").value(CHO));
		// Bỏ ảnh khỏi bản ghi đang chờ bị chặn
		canAnh(sua(banGhi, khongDoi));
	}

	// AC-6: thay, giữ, bỏ ảnh
	@Test
	void suaThayToanBoAnh() throws Exception {
		String cu = this.anhApi.maTep(this.kyThuat);
		String banGhi = maBanGhi(ghi(coAnh(than(dongHo(0), 5), cu)));
		sua(banGhi, coAnh(thanSua(5), cu)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.lyDoChinhSua").value(nullValue()))
			.andExpect(jsonPath("$.data.maTepAnh").value(cu));
		assertThat(this.nhatKy.theoDoiTuong("BanGhiChiSo:" + banGhi)).hasSize(1);

		String moi = this.anhApi.maTep(this.kyThuat);
		sua(banGhi, coAnh(thanSua(5), moi)).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.maTepAnh").value(moi))
			.andExpect(jsonPath("$.data.lyDoChinhSua").value("Sửa"));
		JsonNode doi = chiTietCuoi(banGhi).get("anhMinhChung");
		assertThat(doi.get("cu").asString()).isEqualTo(cu);
		assertThat(doi.get("moi").asString()).isEqualTo(moi);
		assertThat(ganLuc(cu)).isNotNull();
		assertThat(tepTrenDia(cu)).exists();
		// Ảnh đã thay không gắn lại được
		khongGanDuoc(sua(banGhi, coAnh(thanSua(5), cu)));

		sua(banGhi, thanSua(6)).andExpect(status().isOk()).andExpect(jsonPath("$.data.maTepAnh").value(nullValue()));
		assertThat(chiTietCuoi(banGhi).get("anhMinhChung").propertyNames()).containsExactly("cu");
		// Không đổi ảnh thì nhật ký không có trường ảnh
		sua(banGhi, thanSua(7)).andExpect(status().isOk());
		assertThat(chiTietCuoi(banGhi).has("anhMinhChung")).isFalse();
	}

	// AC-9
	@Test
	void donChiXoaTepChuaGanQua24Gio() throws Exception {
		String cu = this.anhApi.maTep(this.kyThuat);
		String matNoiDung = this.anhApi.maTep(this.kyThuat);
		String daGan = this.anhApi.maTep(this.kyThuat);
		ghi(coAnh(than(dongHo(0), 5), daGan)).andExpect(status().isCreated());
		Path noiDungCu = tepTrenDia(cu);
		Files.delete(tepTrenDia(matNoiDung));
		troiQua(Duration.ofHours(2));
		String moi = this.anhApi.maTep(this.kyThuat);
		this.clock.advance(Duration.ofHours(23));

		this.donTep.chay();

		assertThat(this.jdbc.queryForList("SELECT ma_tep FROM tep_luu_tru", String.class))
			.containsExactlyInAnyOrder(daGan, moi);
		assertThat(noiDungCu).doesNotExist();
		assertThat(tepTrenDia(daGan)).exists();
		assertThat(tepTrenDia(moi)).exists();
	}

	// AC-9: đang gắn thì câu xóa của job chờ rồi không xóa gì
	@Test
	void donChoGiaoDichDangGan() throws Exception {
		String maTep = this.anhApi.maTep(this.kyThuat);
		String nguoiTai = this.jdbc.queryForObject("SELECT ma_nguoi_tai FROM tep_luu_tru WHERE ma_tep = ?",
				String.class, maTep);
		this.clock.advance(Duration.ofHours(25));

		CompletableFuture<Void> don = new TransactionTemplate(this.transactionManager).execute(status -> {
			this.tepService.gan(maTep, MucDichTep.ANH_CHI_SO, nguoiTai);
			CompletableFuture<Void> chay = CompletableFuture.runAsync(this.donTep::chay);
			assertThatThrownBy(() -> chay.get(700, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
			return chay;
		});
		don.get(10, TimeUnit.SECONDS);

		assertThat(ganLuc(maTep)).isNotNull();
		assertThat(tepTrenDia(maTep)).exists();
	}

	/** Access token sống 15 phút nên đổi giờ xa thì đăng nhập lại. */
	private void troiQua(Duration khoang) throws Exception {
		this.clock.advance(khoang);
		dangNhapLai();
	}

	private void dangNhapLai() throws Exception {
		this.bql = this.auth.accessToken(BQL);
		this.kyThuat = this.auth.accessToken(KY_THUAT);
	}

	private JsonNode chiTietCuoi(String maBanGhi) {
		var dong = this.nhatKy.theoDoiTuong("BanGhiChiSo:" + maBanGhi);
		return NhatKyDb.chiTiet(dong.get(dong.size() - 1));
	}

	private Path tepTrenDia(String maTep) {
		return Path.of(this.properties.tep().thuMuc())
			.resolve(this.jdbc.queryForObject("SELECT khoa_luu_tru FROM tep_luu_tru WHERE ma_tep = ?", String.class,
					maTep));
	}

	private long soTep() {
		return this.jdbc.queryForObject("SELECT count(*) FROM tep_luu_tru", Long.class);
	}

	/** Kể cả tệp tạm, để thấy tệp tạm còn sót. */
	private long soTepTrenDia() throws Exception {
		try (Stream<Path> duong = Files.walk(Path.of(this.properties.tep().thuMuc()))) {
			return duong.filter(Files::isRegularFile).count();
		}
	}

	private Object ganLuc(String maTep) {
		return this.jdbc.queryForMap("SELECT gan_luc FROM tep_luu_tru WHERE ma_tep = ?", maTep).get("gan_luc");
	}

	private int soBanGhi(String maDongHo) {
		return this.jdbc.queryForObject("SELECT count(*) FROM bang_ghi_chi_so WHERE ma_dong_ho = ?", Integer.class,
				maDongHo);
	}

	private String dongHo(int chiSoBanDau) throws Exception {
		int so = ++this.soCan;
		JsonNode canHo = data(gui(post("/api/v1/apartments"), this.bql,
				Map.of("maTang", this.toa + "-01", "soCan", so, "dienTich", 60))
			.andExpect(status().isCreated()));
		return data(gui(post("/api/v1/meters"), this.bql,
				Map.of("maCanHo", canHo.get("maCanHo").asString(), "loaiDongHo", "Điện", "viTriLapDat", "Hộp kỹ thuật",
						"chiSoBanDau", chiSoBanDau, "ngayLapDat", "2026-01-01"))
			.andExpect(status().isCreated())).get("maDongHo").asString();
	}

	private static Map<String, Object> than(String maDongHo, Object chiSo) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("maDongHo", maDongHo);
		body.put("kyGhiChiSo", "2026-11");
		body.put("chiSoHienTai", chiSo);
		return body;
	}

	private static Map<String, Object> giam(String maDongHo, Object chiSo) {
		Map<String, Object> body = than(maDongHo, chiSo);
		body.put("ghiChu", "Quay vòng");
		body.put("xacNhanBatThuong", true);
		return body;
	}

	private static Map<String, Object> suCo(String maDongHo, String loai) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("maDongHo", maDongHo);
		body.put("kyGhiChiSo", "2026-11");
		body.put("loaiSuCo", loai);
		body.put("ghiChu", "Thử");
		return body;
	}

	private static Map<String, Object> thanSua(Object chiSo) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("chiSoHienTai", chiSo);
		body.put("lyDo", "Sửa");
		return body;
	}

	/** Bản sao có thêm ảnh; không đổi body gốc. */
	private static Map<String, Object> coAnh(Map<String, Object> body, String maTep) {
		Map<String, Object> moi = new LinkedHashMap<>(body);
		moi.put("maTepAnh", maTep);
		return moi;
	}

	private static void khongGanDuoc(ResultActions kq) throws Exception {
		kq.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("TEP_KHONG_GAN_DUOC"))
			.andExpect(jsonPath("$.message").value("Ảnh đã hết hạn hoặc không dùng được, vui lòng tải lại ảnh."));
	}

	private static void canAnh(ResultActions kq) throws Exception {
		kq.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_CAN_ANH_MINH_CHUNG"))
			.andExpect(jsonPath("$.message").value("Bản ghi cần xác minh phải có ảnh chụp đồng hồ."))
			.andExpect(jsonPath("$.errors[0].field").value("maTepAnh"));
	}

	private static JsonNode data(ResultActions kq) throws Exception {
		return JSON.readTree(kq.andReturn().getResponse().getContentAsString()).get("data");
	}

	private static String maBanGhi(ResultActions kq) throws Exception {
		return data(kq.andExpect(status().isCreated())).get("maBanGhi").asString();
	}

	private ResultActions ghi(Object body) throws Exception {
		return gui(post("/api/v1/meter-readings"), this.kyThuat, body);
	}

	private ResultActions baoSuCo(Object body) throws Exception {
		return gui(post("/api/v1/meter-readings/exception-report"), this.kyThuat, body);
	}

	private ResultActions sua(String maBanGhi, Object body) throws Exception {
		return gui(put("/api/v1/meter-readings/{ma}", maBanGhi), this.kyThuat, body);
	}

	private ResultActions doc(String token, String duongDan) throws Exception {
		return this.mockMvc.perform(get(duongDan).cookie(new Cookie("access_token", token)));
	}

	private static MockHttpServletRequestBuilder coPhien(MockHttpServletRequestBuilder r, String token) {
		return r.header("X-Requested-With", "XMLHttpRequest").cookie(new Cookie("access_token", token));
	}

	private ResultActions gui(MockHttpServletRequestBuilder r, String token, Object body) throws Exception {
		return this.mockMvc
			.perform(coPhien(r, token).contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)));
	}

}
