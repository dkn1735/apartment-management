package vn.edu.hust.chungcu.hotro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.GreenMailTestConfiguration;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.auth.KhoaTamTestSupport;

/**
 * Tệp ảnh, video đính kèm phiếu hỗ trợ (spec 0039) trên PostgreSQL thật. Tòa thử có mã
 * bắt đầu bằng {@code T}; cư dân seed {@code 0900000007} ở căn thử.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class, GreenMailTestConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class TepPhieuHoTroIntegrationTest {

	private static final String BQL = "0900000002";

	private static final String KY_THUAT = "0900000003";

	private static final String KE_TOAN = "0900000004";

	private static final String BQT_CU_DAN = "0900000006";

	private static final String CU_DAN = "0900000007";

	private static final String BQL_TOA_B = "0900000011";

	private static final String TAI_LEN = "/api/v1/support-tickets/upload-attachment";

	private static final String CAU_KHONG_GAN = "Tệp đính kèm đã hết hạn hoặc không dùng được, vui lòng tải lại tệp.";

	/** Đủ byte đầu để được nhận là JPEG. */
	private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I',
			'F', 0, 1, 2, 3 };

	private static final byte[] MP4 = { 0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm', 0, 0, 2, 0, 9, 9, 9 };

	private static final byte[] MOV = { 0, 0, 0, 0x14, 'f', 't', 'y', 'p', 'q', 't', ' ', ' ', 0, 0, 2, 0, 7 };

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final AtomicInteger DEM = new AtomicInteger();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MutableClock clock;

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
		this.auth = new AuthApi(this.mockMvc);
		this.bql = this.auth.accessToken(BQL);
		this.maCan = taoCan();
		this.maToa = this.maCan.substring(0, this.maCan.indexOf("-0101"));
		choO(CU_DAN, this.maCan);
		this.toi = this.auth.accessToken(CU_DAN);
		this.hangXom = this.auth.accessToken(BQT_CU_DAN);
	}

	@AfterEach
	void tearDown() {
		this.jdbc.update("DELETE FROM lich_su_phieu_ho_tro WHERE ma_ticket IN "
				+ "(SELECT ma_ticket FROM phieu_yeu_cau_ho_tro WHERE ma_can_ho LIKE 'T%')");
		this.jdbc.update("DELETE FROM phieu_yeu_cau_ho_tro WHERE ma_can_ho LIKE 'T%'");
		this.jdbc.update(
				"DELETE FROM tep_luu_tru WHERE muc_dich = 'Minh chứng sự cố'" + " OR khoa_luu_tru LIKE 'tep/khac/%'");
		this.jdbc.update("DELETE FROM ho_so_cu_tru WHERE ma_can_ho LIKE 'T%'");
		this.jdbc.update("DELETE FROM can_ho WHERE ma_tang LIKE 'T%'");
		this.jdbc.update("DELETE FROM tang WHERE ma_toa_nha LIKE 'T%'");
		this.jdbc.update("DELETE FROM phan_cong_toa_nha WHERE ma_toa_nha LIKE 'T%'");
		this.jdbc.update("DELETE FROM toa_nha WHERE ma_toa_nha LIKE 'T%'");
		this.clock.reset();
	}

	// AC-2, AC-5, AC-8, AC-10, AC-11
	@Test
	void taiGuiVaXemAnhCungVideo() throws Exception {
		String anh = tai(this.toi, "anh.jpg", JPEG);
		String video = tai(this.toi, "video.mov", MOV);
		taiThucTe(this.toi, "mp4.mp4", MP4).andExpect(status().isCreated())
			.andExpect(jsonPath("$.message").value("Tải tệp đính kèm thành công"))
			.andExpect(jsonPath("$.data.loaiNoiDung").value("video/mp4"))
			.andExpect(jsonPath("$.data.dungLuongByte").value(MP4.length));

		MvcBody gui = guiPhieu(this.toi, List.of(video, anh));
		gui.ket()
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.tepDinhKem", hasSize(2)))
			.andExpect(jsonPath("$.data.tepDinhKem[0].loaiNoiDung").value("video/quicktime"))
			.andExpect(jsonPath("$.data.tepDinhKem[0].tenGoc").value("video.mov"))
			.andExpect(jsonPath("$.data.tepDinhKem[1].loaiNoiDung").value("image/jpeg"));
		String ticket = gui.json().get("data").get("maTicket").asString();
		String tepVideo = gui.json().get("data").get("tepDinhKem").get(0).get("maTep").asString();
		String tepAnh = gui.json().get("data").get("tepDinhKem").get(1).get("maTep").asString();
		assertThat(tepVideo).matches("TEP[0-9]{8}");
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM tep_luu_tru WHERE gan_luc IS NOT NULL AND muc_dich = 'Minh chứng sự cố'",
				Integer.class))
			.isEqualTo(2);

		for (String token : List.of(this.toi, this.bql)) {
			xem(token, ticket, tepVideo).andExpect(status().isOk())
				.andExpect(content().contentType("video/quicktime"))
				.andExpect(content().bytes(MOV))
				.andExpect(header().string("Content-Disposition", "inline; filename=\"tep-" + tepVideo + ".mov\""))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("Cache-Control", "private, no-store"))
				.andExpect(header().string("Content-Security-Policy", "default-src 'none'; sandbox"));
		}
		xem(this.toi, ticket, tepAnh).andExpect(status().isOk()).andExpect(content().bytes(JPEG));
		get("/api/v1/support-tickets/" + ticket, this.toi).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.tepDinhKem", hasSize(2)));
	}

	// AC-11: người ngoài phạm vi, vai trò khác và tệp của phiếu khác
	@Test
	void xemTepNgoaiPhamViTra404() throws Exception {
		String ma = tai(this.toi, "anh.jpg", JPEG);
		MvcBody gui = guiPhieu(this.toi, List.of(ma));
		String ticket = gui.json().get("data").get("maTicket").asString();
		String tep = gui.json().get("data").get("tepDinhKem").get(0).get("maTep").asString();
		String phieuKhac = guiPhieu(this.toi, List.of()).json().get("data").get("maTicket").asString();

		xem(this.hangXom, ticket, tep).andExpect(status().isNotFound());
		xem(this.auth.accessToken(BQL_TOA_B), ticket, tep).andExpect(status().isNotFound());
		xem(this.auth.accessToken(KE_TOAN), ticket, tep).andExpect(status().isForbidden());
		xem(this.toi, phieuKhac, tep).andExpect(status().isNotFound());
		xem(this.toi, ticket, "TEP99999999").andExpect(status().isNotFound());
		xem(this.toi, ticket, "TLT00000001").andExpect(status().isNotFound());
		xem(this.toi, "TK-1", tep).andExpect(status().isNotFound());
	}

	// AC-5, AC-6: quyền, loại, thiếu phần tep
	@Test
	void taiLenKiemQuyenVaNoiDung() throws Exception {
		taiThucTe(this.bql, "a.jpg", JPEG).andExpect(status().isForbidden());
		taiThucTe(this.auth.accessToken(KY_THUAT), "a.jpg", JPEG).andExpect(status().isForbidden());
		taiThucTe(this.toi, "a.mp4", "<html>".getBytes()).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("TEP_LOAI_KHONG_HO_TRO"))
			.andExpect(jsonPath("$.message").value("Chỉ nhận ảnh JPEG, PNG, WebP hoặc video MP4, MOV."));
		// HEIC đổi đuôi .mp4: brand heic không thuộc loại nào
		byte[] heic = { 0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'h', 'e', 'i', 'c', 0, 0, 0, 0 };
		taiThucTe(this.toi, "a.mp4", heic).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("TEP_LOAI_KHONG_HO_TRO"));
		taiThucTe(this.toi, "a.jpg", new byte[0]).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("tep"));
		this.mockMvc
			.perform(multipart(TAI_LEN).param("tep", "chu")
				.header("X-Requested-With", "XMLHttpRequest")
				.cookie(new Cookie("access_token", this.toi)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("tep"))
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn tệp"));
		this.mockMvc
			.perform(post(TAI_LEN).contentType(MediaType.APPLICATION_JSON)
				.content("{}")
				.header("X-Requested-With", "XMLHttpRequest")
				.cookie(new Cookie("access_token", this.toi)))
			.andExpect(status().isUnsupportedMediaType());
		this.mockMvc
			.perform(multipart(TAI_LEN).file(new MockMultipartFile("tep", "a.jpg", "image/jpeg", JPEG))
				.header("X-Requested-With", "XMLHttpRequest"))
			.andExpect(status().isUnauthorized());
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM tep_luu_tru WHERE muc_dich = 'Minh chứng sự cố'",
				Integer.class))
			.isZero();
	}

	// AC-3: MP4 vào endpoint ảnh chỉ số vẫn bị từ chối
	@Test
	void anhChiSoKhongNhanVideo() throws Exception {
		this.mockMvc
			.perform(multipart("/api/v1/meter-readings/photos")
				.file(new MockMultipartFile("tep", "a.mp4", "video/mp4", MP4))
				.header("X-Requested-With", "XMLHttpRequest")
				.cookie(new Cookie("access_token", this.auth.accessToken(KY_THUAT))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("TEP_LOAI_KHONG_HO_TRO"))
			.andExpect(jsonPath("$.message").value("Chỉ nhận ảnh JPEG, PNG hoặc WebP."));
	}

	// AC-4, AC-6, AC-6a: giới hạn 10 tệp chưa gắn và bỏ tệp
	@Test
	void gioiHanMuoiTepChuaGanVaBoTep() throws Exception {
		List<String> ma = new ArrayList<>();
		for (int i = 0; i < 10; i++) {
			ma.add(tai(this.toi, "a" + i + ".jpg", JPEG));
		}
		taiThucTe(this.toi, "a.jpg", JPEG).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.errorCode").value("TEP_QUA_NHIEU_CHUA_GAN"))
			.andExpect(jsonPath("$.message")
				.value("Bạn đã tải quá nhiều tệp chưa gửi kèm phiếu. Hãy bỏ bớt tệp, gửi phiếu hoặc thử lại sau."));
		// Người khác không bị đếm chung
		taiThucTe(this.hangXom, "a.jpg", JPEG).andExpect(status().isCreated());

		boTep(this.toi, ma.get(0)).andExpect(status().isNoContent());
		assertThat(
				this.jdbc.queryForObject("SELECT count(*) FROM tep_luu_tru WHERE ma_tep = ?", Integer.class, ma.get(0)))
			.isZero();
		// Gọi lại, tệp không có, sai chủ: vẫn 204 và không đổi gì
		boTep(this.toi, ma.get(0)).andExpect(status().isNoContent());
		boTep(this.toi, "TLT99999999").andExpect(status().isNoContent());
		boTep(this.auth.accessToken(BQT_CU_DAN), ma.get(1)).andExpect(status().isNoContent());
		boTep(this.toi, "abc").andExpect(status().isNotFound());
		assertThat(
				this.jdbc.queryForObject("SELECT count(*) FROM tep_luu_tru WHERE ma_tep = ?", Integer.class, ma.get(1)))
			.isEqualTo(1);
		tai(this.toi, "moi.jpg", JPEG);

		// Tệp đã gắn không xóa được
		MvcBody gui = guiPhieu(this.toi, List.of(ma.get(1)));
		gui.ket().andExpect(status().isCreated());
		boTep(this.toi, ma.get(1)).andExpect(status().isNoContent());
		assertThat(
				this.jdbc.queryForObject("SELECT count(*) FROM tep_luu_tru WHERE ma_tep = ?", Integer.class, ma.get(1)))
			.isEqualTo(1);
	}

	// AC-7
	@Test
	void kiemDauVaoMaTepDinhKem() throws Exception {
		List<Object> sau = List.of("TLT00000001", "TLT00000002", "TLT00000003", "TLT00000004", "TLT00000005",
				"TLT00000006");
		kiemLoi("chuoi", "Danh sách tệp đính kèm không hợp lệ");
		kiemLoi(sau, "Mỗi phiếu đính tối đa 5 tệp");
		kiemLoi(List.of("TLT1"), "Mã tệp không hợp lệ");
		kiemLoi(List.of(5), "Mã tệp không hợp lệ");
		kiemLoi(List.of("TLT00000001", "TLT00000001"), "Tệp đính kèm bị trùng");
		Map<String, Object> body = hopLe(List.of("TLT1"));
		body.put("tieuDe", "x");
		gui(post("/api/v1/support-tickets"), this.toi, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors", hasSize(2)));
		// Vắng, null, rỗng là không có tệp
		for (Object rong : new Object[] { null, List.of() }) {
			Map<String, Object> ok = hopLe(null);
			ok.put("maTepDinhKem", rong);
			gui(post("/api/v1/support-tickets"), this.toi, ok).andExpect(status().isCreated())
				.andExpect(jsonPath("$.data.tepDinhKem", hasSize(0)));
		}
	}

	// AC-8: một mã hỏng thì cả phiếu bị từ chối, tệp tốt vẫn chưa gắn
	@Test
	void ganSaiTraBaDuLieuVaRollback() throws Exception {
		String tot = tai(this.toi, "tot.jpg", JPEG);
		choO(BQT_CU_DAN, this.maCan);
		String saiChu = this.jdbc.queryForObject("""
				INSERT INTO tep_luu_tru (muc_dich, loai_noi_dung, dung_luong_byte, sha256, khoa_luu_tru, ma_nguoi_tai,
				    tai_luc)
				VALUES ('Ảnh chỉ số', 'image/jpeg', 1, repeat('a', 64), 'tep/khac/' || gen_random_uuid(),
				    (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?), now())
				RETURNING ma_tep""", String.class, CU_DAN);

		MvcBody gui = guiPhieu(this.toi, List.of(tot, "TLT99999999", saiChu));
		gui.ket()
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("TEP_KHONG_GAN_DUOC"))
			.andExpect(jsonPath("$.message").value(CAU_KHONG_GAN))
			.andExpect(jsonPath("$.errors", hasSize(2)))
			.andExpect(jsonPath("$.errors[0].field").value("maTepDinhKem[1]"))
			.andExpect(jsonPath("$.errors[1].field").value("maTepDinhKem[2]"));
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM phieu_yeu_cau_ho_tro WHERE ma_can_ho = ?",
				Integer.class, this.maCan))
			.isZero();
		assertThat(this.jdbc.queryForObject("SELECT gan_luc IS NULL FROM tep_luu_tru WHERE ma_tep = ?", Boolean.class,
				tot))
			.isTrue();
		// Tệp của người khác không gắn được bằng cách đoán mã
		String cuaToi = tai(this.toi, "toi.jpg", JPEG);
		guiPhieu(this.hangXom, List.of(cuaToi)).ket()
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errors[0].field").value("maTepDinhKem[0]"));
		// Sau khi sửa danh sách, gửi lại vẫn dùng được tệp tốt
		guiPhieu(this.toi, List.of(tot)).ket().andExpect(status().isCreated());
		// Đã gắn rồi thì phiếu thứ hai dùng lại mã bị từ chối
		guiPhieu(this.toi, List.of(tot)).ket()
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errors[0].field").value("maTepDinhKem[0]"));
	}

	// AC-8: lỗi phạm vi căn trước lỗi gắn tệp
	@Test
	void canNgoaiPhamViTra404TruocKhiGanTep() throws Exception {
		String ma = tai(this.toi, "a.jpg", JPEG);
		Map<String, Object> body = hopLe(List.of(ma));
		body.put("maCanHo", "KHAC-0101");
		gui(post("/api/v1/support-tickets"), this.toi, body).andExpect(status().isNotFound());
		assertThat(
				this.jdbc.queryForObject("SELECT gan_luc IS NULL FROM tep_luu_tru WHERE ma_tep = ?", Boolean.class, ma))
			.isTrue();
	}

	// AC-9: hai request chung mã, thứ tự ngược nhau, không deadlock, đúng một phiếu
	@Test
	void haiRequestChungMaChiMotThanhCong() throws Exception {
		String x = tai(this.toi, "x.jpg", JPEG);
		String y = tai(this.toi, "y.jpg", JPEG);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Callable<Integer> truoc = () -> guiPhieu(this.toi, List.of(x, y)).ket()
				.andReturn()
				.getResponse()
				.getStatus();
			Callable<Integer> sau = () -> guiPhieu(this.toi, List.of(y, x)).ket().andReturn().getResponse().getStatus();
			Future<Integer> a = pool.submit(truoc);
			Future<Integer> b = pool.submit(sau);
			assertThat(List.of(a.get(), b.get())).containsExactlyInAnyOrder(201, 422);
		}
		finally {
			pool.shutdownNow();
		}
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM phieu_yeu_cau_ho_tro WHERE ma_can_ho = ?",
				Integer.class, this.maCan))
			.isEqualTo(1);
		assertThat(this.jdbc.queryForObject(
				"""
						SELECT count(*) FROM tep_dinh_kem t JOIN phieu_yeu_cau_ho_tro p USING (ma_ticket) WHERE p.ma_can_ho = ?""",
				Integer.class, this.maCan))
			.isEqualTo(2);
	}

	// AC-10: chi tiết của phiếu không tệp có mảng rỗng, tệp không tên gốc
	@Test
	void chiTietKhongCoTepTraMangRong() throws Exception {
		MvcBody gui = guiPhieu(this.toi, List.of());
		gui.ket().andExpect(status().isCreated()).andExpect(jsonPath("$.data.tepDinhKem", hasSize(0)));
		String ticket = gui.json().get("data").get("maTicket").asString();
		get("/api/v1/support-tickets/" + ticket, this.toi).andExpect(jsonPath("$.data.tepDinhKem", hasSize(0)));
		String ma = tai(this.toi, "  ", JPEG);
		MvcBody co = guiPhieu(this.toi, List.of(ma));
		co.ket().andExpect(jsonPath("$.data.tepDinhKem[0].tenGoc").value(nullValue()));
	}

	/** Phản hồi đã thực thi, đọc lại được cả {@code ResultActions} lẫn JSON. */
	private record MvcBody(ResultActions ket, tools.jackson.databind.JsonNode json) {
	}

	private void kiemLoi(Object maTep, String cau) throws Exception {
		Map<String, Object> body = hopLe(null);
		body.put("maTepDinhKem", maTep);
		gui(post("/api/v1/support-tickets"), this.toi, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors", hasSize(1)))
			.andExpect(jsonPath("$.errors[0].field").value("maTepDinhKem"))
			.andExpect(jsonPath("$.errors[0].message").value(cau));
	}

	private MvcBody guiPhieu(String token, List<String> maTep) throws Exception {
		ResultActions ket = gui(post("/api/v1/support-tickets"), token, hopLe(maTep));
		String noiDung = ket.andReturn().getResponse().getContentAsString();
		return new MvcBody(ket, JSON.readTree(noiDung));
	}

	private Map<String, Object> hopLe(List<String> maTep) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("maCanHo", this.maCan);
		body.put("phanLoaiSuCo", "Kỹ thuật");
		body.put("tieuDe", "Hỏng bóng đèn hành lang");
		body.put("moTaChiTiet", "bong den hanh lang tang mot bi hong tu hom qua");
		if (maTep != null) {
			body.put("maTepDinhKem", maTep);
		}
		return body;
	}

	private String tai(String token, String ten, byte[] noiDung) throws Exception {
		String body = taiThucTe(token, ten, noiDung).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return JSON.readTree(body).get("data").get("maTep").asString();
	}

	private ResultActions taiThucTe(String token, String ten, byte[] noiDung) throws Exception {
		return this.mockMvc.perform(multipart(TAI_LEN).file(new MockMultipartFile("tep", ten, null, noiDung))
			.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token)));
	}

	private ResultActions boTep(String token, String maTep) throws Exception {
		return this.mockMvc.perform(delete(TAI_LEN + "/" + maTep).header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token)));
	}

	private ResultActions xem(String token, String ticket, String maTep) throws Exception {
		return get("/api/v1/support-tickets/" + ticket + "/attachments/" + maTep, token);
	}

	private ResultActions get(String url, String token) throws Exception {
		return this.mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url)
			.cookie(new Cookie("access_token", token)));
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
