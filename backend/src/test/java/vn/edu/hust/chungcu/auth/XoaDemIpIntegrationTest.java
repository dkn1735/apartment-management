package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.sql.Connection;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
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

/**
 * Xóa sớm bộ đếm của một IP đang đếm (spec 0034): đếm lại từ đầu, ca không có tác dụng,
 * kiểm đầu vào, phân quyền, nhật ký, log, song song.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
@ExtendWith(OutputCaptureExtension.class)
class XoaDemIpIntegrationTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final String IP_A = "203.0.113.7";

	private static final String SAI = "SaiMatKhau1";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	DataSource dataSource;

	String admin;

	String maLogDau;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.jdbc.update("TRUNCATE yeu_cau_dat_lai_ip");
		this.clock.reset();
		this.admin = new AuthApi(this.mockMvc).accessToken(TaiKhoanApi.ADMIN);
		this.jdbc.update("TRUNCATE dang_nhap_sai_ip");
		this.maLogDau = this.jdbc.queryForObject("SELECT coalesce(max(ma_log), '') FROM nhat_ky_he_thong",
				String.class);
	}

	// AC-1, AC-2, AC-6, AC-7
	@Test
	void xoaRoiDemLaiTuDau(CapturedOutput output) throws Exception {
		dangNhapSai(12, 401);
		Instant lanCuoi = this.clock.instant();

		xoa(this.admin, "DANG_NHAP", IP_A).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.ketQua").value("DA_XOA"))
			.andExpect(jsonPath("$.message").value("Đã xóa bộ đếm của IP"));
		assertThat(this.jdbc.queryForList("SELECT 1 FROM dang_nhap_sai_ip")).isEmpty();

		List<Map<String, Object>> nhatKy = nhatKyXoa();
		assertThat(nhatKy).hasSize(1);
		assertThat(nhatKy.get(0).get("loai_thao_tac")).isEqualTo("AUTH_XOA_DEM_IP_DANG_NHAP");
		assertThat(nhatKy.get(0).get("ma_nguoi_dung")).isEqualTo(TaiKhoanApi.maTheoSo(this.jdbc, TaiKhoanApi.ADMIN));
		JsonNode chiTiet = JSON.readTree(nhatKy.get(0).get("chi_tiet_thay_doi").toString());
		assertThat(chiTiet.get("khoaIp").asString()).isEqualTo(IP_A);
		assertThat(chiTiet.get("soLan").asInt()).isEqualTo(12);
		assertThat(chiTiet.get("nguong").asInt()).isEqualTo(20);
		assertThat(Instant.parse(chiTiet.get("lanCuoi").asString())).isEqualTo(lanCuoi);
		assertThat(output).containsOnlyOnce("Xóa bộ đếm IP: loai=DANG_NHAP, khoaIp=" + IP_A + ", soLan=12, lanCuoi="
				+ lanCuoi + ", maNguoiThucHien=");

		dangNhapSai(19, 401);
		assertThat(this.jdbc.queryForObject("SELECT so_lan_sai FROM dang_nhap_sai_ip", Integer.class)).isEqualTo(19);
		// Lượt thứ 20 đặt chặn và trả 429 ngay (spec 0030)
		dangNhapSai(1, 429);
	}

	// AC-1: chỉ đúng loại được chỉ định
	@Test
	void xoaQuenMatKhauGiuLoaiKia() throws Exception {
		chen("yeu_cau_dat_lai_ip", IP_A, 8, null, this.clock.instant());
		chen("dang_nhap_sai_ip", IP_A, 3, null, this.clock.instant());

		xoa(this.admin, "QUEN_MAT_KHAU", IP_A).andExpect(jsonPath("$.data.ketQua").value("DA_XOA"));

		assertThat(this.jdbc.queryForList("SELECT 1 FROM yeu_cau_dat_lai_ip")).isEmpty();
		assertThat(this.jdbc.queryForObject("SELECT so_lan_sai FROM dang_nhap_sai_ip", Integer.class)).isEqualTo(3);
		assertThat(nhatKyXoa().get(0).get("loai_thao_tac")).isEqualTo("AUTH_XOA_DEM_IP_DAT_LAI_MAT_KHAU");
	}

	// AC-3: đang chặn, bộ đếm 0, mốc NULL, không có dòng, đúng biên và quá cửa sổ
	@Test
	void khongCoTacDung(CapturedOutput output) throws Exception {
		chen("dang_nhap_sai_ip", "192.0.2.1", 5, this.clock.instant().plus(Duration.ofHours(1)), this.clock.instant());
		chen("dang_nhap_sai_ip", "192.0.2.2", 0, this.clock.instant().minusSeconds(5), this.clock.instant());
		chen("dang_nhap_sai_ip", "192.0.2.3", 4, null, null);
		chen("dang_nhap_sai_ip", IP_A, 3, null, this.clock.instant());

		xoa(this.admin, "DANG_NHAP", "192.0.2.1").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.ketQua").value("DANG_CHAN"))
			.andExpect(jsonPath("$.message").value("IP này đang bị chặn, hãy gỡ ở tab Đang chặn"));
		for (String khoa : List.of("192.0.2.2", "192.0.2.3", "192.0.2.4")) {
			xoa(this.admin, "DANG_NHAP", khoa).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.ketQua").value("KHONG_CON_DEM"))
				.andExpect(jsonPath("$.message").value("IP này không còn đang đếm"));
		}
		this.clock.advance(Duration.ofMinutes(15));
		// Access token đã hết hạn theo đồng hồ test, đăng nhập lại
		this.admin = new AuthApi(this.mockMvc).accessToken(TaiKhoanApi.ADMIN);
		xoa(this.admin, "DANG_NHAP", IP_A).andExpect(jsonPath("$.data.ketQua").value("KHONG_CON_DEM"));
		this.clock.advance(Duration.ofMinutes(1));
		xoa(this.admin, "DANG_NHAP", IP_A).andExpect(jsonPath("$.data.ketQua").value("KHONG_CON_DEM"));

		assertThat(this.jdbc.queryForList("SELECT 1 FROM dang_nhap_sai_ip WHERE khoa_ip <> '127.0.0.1'")).hasSize(4);
		assertThat(nhatKyXoa()).isEmpty();
		assertThat(output).doesNotContain("Xóa bộ đếm IP:");
	}

	// AC-3: đúng mốc cửa sổ không còn đang đếm, lúc sớm hơn một microgiây thì còn đang
	// đếm
	@Test
	void bienCuaSoTruotDungChoCaHaiLoai() throws Exception {
		Instant lanCuoiDangNhap = this.clock.instant();
		chen("dang_nhap_sai_ip", IP_A, 12, null, lanCuoiDangNhap);

		this.clock.advance(Duration.ofMinutes(15).minusNanos(1000));
		xoa(this.admin, "DANG_NHAP", IP_A).andExpect(jsonPath("$.data.ketQua").value("DA_XOA"));
		this.clock.reset();

		Instant lanCuoiQuenMatKhau = this.clock.instant();
		chen("yeu_cau_dat_lai_ip", IP_A, 8, null, lanCuoiQuenMatKhau);
		this.clock.advance(Duration.ofMinutes(60).minusNanos(1000));
		this.admin = new AuthApi(this.mockMvc).accessToken(TaiKhoanApi.ADMIN);
		xoa(this.admin, "QUEN_MAT_KHAU", IP_A).andExpect(jsonPath("$.data.ketQua").value("DA_XOA"));
		this.clock.reset();

		chen("dang_nhap_sai_ip", IP_A, 12, null, lanCuoiDangNhap);
		this.clock.advance(Duration.ofMinutes(15));
		xoa(this.admin, "DANG_NHAP", IP_A).andExpect(jsonPath("$.data.ketQua").value("KHONG_CON_DEM"));
		this.jdbc.update("TRUNCATE dang_nhap_sai_ip");

		chen("yeu_cau_dat_lai_ip", IP_A, 8, null, lanCuoiQuenMatKhau);
		this.clock.advance(Duration.ofMinutes(60));
		xoa(this.admin, "QUEN_MAT_KHAU", IP_A).andExpect(jsonPath("$.data.ketQua").value("KHONG_CON_DEM"));
	}

	// AC-4
	@Test
	void kiemDauVao() throws Exception {
		xoa(this.admin, "ABC", null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[0].field").value("loai"))
			.andExpect(jsonPath("$.errors[1].field").value("khoaIp"));
		for (String khoa : List.of("x".repeat(46), "2001:DB8::/64", " 203.0.113.7")) {
			xoa(this.admin, "DANG_NHAP", khoa).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].field").value("khoaIp"));
		}
	}

	// AC-5
	@Test
	void chiQuanTriVien() throws Exception {
		chen("dang_nhap_sai_ip", IP_A, 3, null, this.clock.instant());
		AuthApi auth = new AuthApi(this.mockMvc);
		for (String so : List.of(TaiKhoanApi.BQL, TaiKhoanApi.KY_THUAT, "0900000004", "0900000007")) {
			xoa(auth.accessToken(so), "DANG_NHAP", IP_A).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
		}
		this.mockMvc
			.perform(delete("/api/v1/ip-counters/DANG_NHAP").param("khoaIp", IP_A)
				.header("X-Requested-With", "XMLHttpRequest"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
		assertThat(this.jdbc.queryForList("SELECT 1 FROM dang_nhap_sai_ip WHERE khoa_ip = ?", IP_A)).hasSize(1);
		assertThat(nhatKyXoa()).isEmpty();
	}

	// AC-8: hai DELETE song song, đúng một request xóa được
	@Test
	void xoaSongSong() throws Exception {
		chen("dang_nhap_sai_ip", IP_A, 3, null, this.clock.instant());
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Callable<String> viec = () -> noiDung(xoa(this.admin, "DANG_NHAP", IP_A));
			Future<String> a = pool.submit(viec);
			Future<String> b = pool.submit(viec);
			assertThat(List.of(ketQua(a.get()), ketQua(b.get()))).containsExactlyInAnyOrder("DA_XOA", "KHONG_CON_DEM");
		}
		finally {
			pool.shutdownNow();
		}
		assertThat(nhatKyXoa()).hasSize(1);
	}

	// AC-8: lượt thứ 20 đặt chặn trong lúc xóa, DELETE chờ khóa dòng rồi kiểm lại điều
	// kiện
	@Test
	void dongVuaBiChanThiKhongXoa() throws Exception {
		chen("dang_nhap_sai_ip", IP_A, 19, null, this.clock.instant());
		ExecutorService pool = Executors.newSingleThreadExecutor();
		try (Connection ketNoi = this.dataSource.getConnection()) {
			ketNoi.setAutoCommit(false);
			try (Statement cau = ketNoi.createStatement()) {
				cau.executeUpdate("UPDATE dang_nhap_sai_ip SET so_lan_sai = 0, khoa_tam_den = '"
						+ this.clock.instant().plus(Duration.ofMinutes(15)) + "' WHERE khoa_ip = '" + IP_A + "'");
			}
			Future<String> xoa = pool.submit(() -> noiDung(xoa(this.admin, "DANG_NHAP", IP_A)));
			assertThatThrownBy(() -> xoa.get(1, TimeUnit.SECONDS)).isInstanceOf(TimeoutException.class);
			ketNoi.commit();
			assertThat(ketQua(xoa.get(10, TimeUnit.SECONDS))).isEqualTo("DANG_CHAN");
		}
		finally {
			pool.shutdownNow();
		}
		assertThat(this.jdbc.queryForList("SELECT 1 FROM dang_nhap_sai_ip WHERE khoa_tam_den IS NOT NULL")).hasSize(1);
		assertThat(nhatKyXoa()).isEmpty();
	}

	private void dangNhapSai(int soLan, int maHttp) throws Exception {
		for (int i = 0; i < soLan; i++) {
			this.mockMvc.perform(AuthApi.loginRequest(TaiKhoanApi.soMoi(), SAI).with((r) -> {
				r.setRemoteAddr(IP_A);
				return r;
			})).andExpect(status().is(maHttp));
		}
	}

	private void chen(String bang, String khoa, int soLan, Instant khoaTamDen, Instant lanCuoi) {
		boolean dangNhap = "dang_nhap_sai_ip".equals(bang);
		String cotDem = dangNhap ? "so_lan_sai" : "so_yeu_cau";
		String cotMoc = dangNhap ? "lan_sai_cuoi_luc" : "lan_cuoi_luc";
		this.jdbc.update(
				"INSERT INTO " + bang + " (khoa_ip, " + cotDem + ", khoa_tam_den, " + cotMoc + ") VALUES (?, ?, ?, ?)",
				khoa, soLan, (khoaTamDen != null) ? Timestamp.from(khoaTamDen) : null,
				(lanCuoi != null) ? Timestamp.from(lanCuoi) : null);
	}

	private ResultActions xoa(String token, String loai, String khoaIp) throws Exception {
		MockHttpServletRequestBuilder r = delete("/api/v1/ip-counters/" + loai)
			.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token));
		if (khoaIp != null) {
			r.param("khoaIp", khoaIp);
		}
		return this.mockMvc.perform(r);
	}

	private static String noiDung(ResultActions ketQua) throws Exception {
		return ketQua.andReturn().getResponse().getContentAsString();
	}

	private static String ketQua(String body) {
		return JSON.readTree(body).get("data").get("ketQua").asString();
	}

	private List<Map<String, Object>> nhatKyXoa() {
		return this.jdbc.queryForList(
				"SELECT * FROM nhat_ky_he_thong WHERE loai_thao_tac LIKE 'AUTH_XOA_DEM_IP%' AND ma_log > ? ORDER BY ma_log",
				this.maLogDau);
	}

}
