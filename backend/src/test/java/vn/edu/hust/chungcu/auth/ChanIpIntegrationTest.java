package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;

/**
 * Xem và gỡ sớm IP bị chặn (spec 0032): danh sách, lọc, gỡ có và không có tác dụng, kiểm
 * đầu vào, phân quyền, nhật ký, gỡ song song.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class ChanIpIntegrationTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final String IP_A = "203.0.113.7";

	private static final String IPV6 = "2001:db8:1:2:0:0:0:0/64";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	String admin;

	String maLogDau;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.jdbc.update("TRUNCATE yeu_cau_dat_lai_ip");
		this.clock.reset();
		this.admin = new AuthApi(this.mockMvc).accessToken(TaiKhoanApi.ADMIN);
		this.maLogDau = this.jdbc.queryForObject("SELECT coalesce(max(ma_log), '') FROM nhat_ky_he_thong",
				String.class);
	}

	// AC-1, AC-2: chỉ dòng đang chặn hiện ra, mới hết chặn muộn trước
	@Test
	void danhSachChiCoDongDangChan() throws Exception {
		chanDangNhap(IP_A, 15);
		chanQuenMatKhau(IP_A, 60);
		chanDangNhap("198.51.100.9", 5);
		this.jdbc.update("INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai) VALUES ('192.0.2.1', 3)");
		this.jdbc.update("INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai, khoa_tam_den) VALUES ('192.0.2.2', 20, ?)",
				java.sql.Timestamp.from(this.clock.instant().minusSeconds(5)));

		danhSach("").andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.data.totalItems").value(3))
			.andExpect(jsonPath("$.data.items[0].loai").value("QUEN_MAT_KHAU"))
			.andExpect(jsonPath("$.data.items[0].khoaIp").value(IP_A))
			.andExpect(jsonPath("$.data.items[0].conLaiGiay").value(3600))
			.andExpect(jsonPath("$.data.items[0].chanTu").value(this.clock.instant().toString()))
			.andExpect(jsonPath("$.data.items[1].loai").value("DANG_NHAP"))
			.andExpect(jsonPath("$.data.items[1].conLaiGiay").value(900))
			.andExpect(jsonPath("$.data.items[2].khoaIp").value("198.51.100.9"));

		this.clock.advance(Duration.ofMinutes(6));
		danhSach("").andExpect(jsonPath("$.data.totalItems").value(2));
	}

	// AC-3: lọc loại, tìm theo IP đầy đủ, IPv6 cùng /64, chuỗi con, ký tự đặc biệt
	@Test
	void locVaTim() throws Exception {
		chanDangNhap(IP_A, 15);
		chanQuenMatKhau(IP_A, 60);
		chanDangNhap(IPV6, 15);
		danhSach("&loai=DANG_NHAP").andExpect(jsonPath("$.data.totalItems").value(2));
		danhSach("&loai=QUEN_MAT_KHAU").andExpect(jsonPath("$.data.totalItems").value(1));
		danhSach("&q=2001:db8:1:2::abcd").andExpect(jsonPath("$.data.items[0].khoaIp").value(IPV6));
		danhSach("&q=2001:db8:1:2::/64").andExpect(jsonPath("$.data.totalItems").value(1));
		danhSach("&q=113.7").andExpect(jsonPath("$.data.totalItems").value(2));
		danhSach("&q=203").andExpect(jsonPath("$.data.totalItems").value(2));
		danhSach("&q=999.1.1.1").andExpect(status().isOk()).andExpect(jsonPath("$.data.totalItems").value(0));
		danhSach("&q=%25").andExpect(status().isOk()).andExpect(jsonPath("$.data.totalItems").value(0));
		danhSach("&q=_").andExpect(jsonPath("$.data.totalItems").value(0));
		danhSach("&loai=ABC&sort=khoaIp&q=" + "x".repeat(101)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors.length()").value(3));
	}

	// AC-2: 25 dòng chia hai trang ổn định
	@Test
	void phanTrangOnDinh() throws Exception {
		for (int i = 1; i <= 25; i++) {
			chanDangNhap("10.0.0." + i, 15);
		}
		String trang1 = danhSach("&size=20").andReturn().getResponse().getContentAsString();
		String trang2 = danhSach("&size=20&page=2").andReturn().getResponse().getContentAsString();
		assertThat(JSON.readTree(trang1).get("data").get("items").size()).isEqualTo(20);
		assertThat(JSON.readTree(trang2).get("data").get("items").size()).isEqualTo(5);
		assertThat(JSON.readTree(trang1).get("data").get("items").get(0).get("khoaIp").asString())
			.isEqualTo("10.0.0.1");
		assertThat(JSON.readTree(trang2).get("data").get("items").get(0).get("khoaIp").asString())
			.isEqualTo("10.0.0.5");
	}

	// AC-4, AC-8, AC-9: gỡ đăng nhập, đăng nhập được ngay, một dòng nhật ký
	@Test
	void goChanDangNhapRoiDangNhapDuoc() throws Exception {
		TaiKhoanThu.TaiKhoan tk = new TaiKhoanThu(this.jdbc).tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
		chanDangNhap(IP_A, 15);
		chanQuenMatKhau(IP_A, 60);
		this.mockMvc.perform(AuthApi.loginRequest(tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).with((r) -> {
			r.setRemoteAddr(IP_A);
			return r;
		})).andExpect(status().isTooManyRequests());

		goChan(this.admin, "DANG_NHAP", IP_A).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.daGo").value(true))
			.andExpect(jsonPath("$.message").value("Gỡ chặn IP thành công"));

		this.mockMvc.perform(AuthApi.loginRequest(tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).with((r) -> {
			r.setRemoteAddr(IP_A);
			return r;
		})).andExpect(status().isOk());
		assertThat(this.jdbc.queryForList("SELECT 1 FROM yeu_cau_dat_lai_ip WHERE khoa_ip = ?", IP_A)).hasSize(1);

		List<Map<String, Object>> nhatKy = nhatKyGo();
		assertThat(nhatKy).hasSize(1);
		assertThat(nhatKy.get(0).get("loai_thao_tac")).isEqualTo("AUTH_GO_CHAN_IP_DANG_NHAP");
		assertThat(nhatKy.get(0).get("ma_nguoi_dung")).isEqualTo(TaiKhoanApi.maTheoSo(this.jdbc, TaiKhoanApi.ADMIN));
		assertThat(JSON.readTree(nhatKy.get(0).get("chi_tiet_thay_doi").toString()).get("khoaIp").asString())
			.isEqualTo(IP_A);
	}

	// AC-4: gỡ quên mật khẩu IPv6, giữ dòng của loại kia
	@Test
	void goChanQuenMatKhauGiuLoaiKia() throws Exception {
		chanDangNhap(IPV6, 15);
		chanQuenMatKhau(IPV6, 60);
		goChan(this.admin, "QUEN_MAT_KHAU", IPV6).andExpect(jsonPath("$.data.daGo").value(true));
		assertThat(this.jdbc.queryForList("SELECT 1 FROM yeu_cau_dat_lai_ip")).isEmpty();
		assertThat(this.jdbc.queryForList("SELECT 1 FROM dang_nhap_sai_ip WHERE khoa_tam_den IS NOT NULL")).hasSize(1);
		assertThat(nhatKyGo().get(0).get("loai_thao_tac")).isEqualTo("AUTH_GO_CHAN_IP_DAT_LAI_MAT_KHAU");
	}

	// AC-5: không có tác dụng thì daGo false, không đụng bộ đếm, không nhật ký
	@Test
	void goKhongCoTacDung() throws Exception {
		this.jdbc.update("INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai) VALUES (?, 7)", IP_A);
		chanDangNhap("192.0.2.2", -5);
		goChan(this.admin, "DANG_NHAP", IP_A).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.daGo").value(false))
			.andExpect(jsonPath("$.message").value("IP này không còn bị chặn"));
		goChan(this.admin, "DANG_NHAP", "192.0.2.2").andExpect(jsonPath("$.data.daGo").value(false));
		goChan(this.admin, "QUEN_MAT_KHAU", "192.0.2.3").andExpect(jsonPath("$.data.daGo").value(false));
		assertThat(this.jdbc.queryForObject("SELECT so_lan_sai FROM dang_nhap_sai_ip WHERE khoa_ip = ?", Integer.class,
				IP_A))
			.isEqualTo(7);
		assertThat(nhatKyGo()).isEmpty();
	}

	// AC-6: kiểm đầu vào
	@Test
	void kiemDauVao() throws Exception {
		goChan(this.admin, "ABC", null).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("loai"))
			.andExpect(jsonPath("$.errors[1].field").value("khoaIp"));
		goChan(this.admin, "DANG_NHAP", "x".repeat(46)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("khoaIp"));
		goChan(this.admin, "DANG_NHAP", "2001:DB8::/64").andExpect(status().isBadRequest());
		goChan(this.admin, "DANG_NHAP", " 203.0.113.7").andExpect(status().isBadRequest());
		goChan(this.admin, "DANG_NHAP", "2001:db8::/64").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.daGo").value(false));
	}

	// AC-7: chỉ Quản trị viên
	@Test
	void chiQuanTriVien() throws Exception {
		chanDangNhap(IP_A, 15);
		AuthApi auth = new AuthApi(this.mockMvc);
		for (String so : List.of(TaiKhoanApi.BQL, TaiKhoanApi.KY_THUAT)) {
			String token = auth.accessToken(so);
			this.mockMvc.perform(get("/api/v1/ip-blocks").cookie(new Cookie("access_token", token)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
			goChan(token, "DANG_NHAP", IP_A).andExpect(status().isForbidden());
		}
		this.mockMvc.perform(get("/api/v1/ip-blocks")).andExpect(status().isUnauthorized());
		assertThat(this.jdbc.queryForList("SELECT 1 FROM dang_nhap_sai_ip WHERE khoa_tam_den IS NOT NULL")).hasSize(1);
		assertThat(nhatKyGo()).isEmpty();
	}

	// AC-10: hai DELETE song song, đúng một request gỡ được và một dòng nhật ký
	@Test
	void goSongSong() throws Exception {
		chanDangNhap(IP_A, 15);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Callable<String> viec = () -> goChan(this.admin, "DANG_NHAP", IP_A).andReturn()
				.getResponse()
				.getContentAsString();
			Future<String> a = pool.submit(viec);
			Future<String> b = pool.submit(viec);
			String ketQua = a.get() + b.get();
			assertThat(ketQua.split("\"daGo\":true", -1)).hasSize(2);
			assertThat(ketQua.split("\"daGo\":false", -1)).hasSize(2);
		}
		finally {
			pool.shutdownNow();
		}
		assertThat(nhatKyGo()).hasSize(1);
	}

	private void chanDangNhap(String khoa, int phut) {
		this.jdbc.update(
				"INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai, khoa_tam_den, lan_sai_cuoi_luc)"
						+ " VALUES (?, 20, ?, ?)",
				khoa, java.sql.Timestamp.from(han(phut)), java.sql.Timestamp.from(this.clock.instant()));
	}

	private void chanQuenMatKhau(String khoa, int phut) {
		this.jdbc.update(
				"INSERT INTO yeu_cau_dat_lai_ip (khoa_ip, so_yeu_cau, khoa_tam_den, lan_cuoi_luc)"
						+ " VALUES (?, 10, ?, ?)",
				khoa, java.sql.Timestamp.from(han(phut)), java.sql.Timestamp.from(this.clock.instant()));
	}

	private Instant han(int phut) {
		return this.clock.instant().plus(Duration.ofMinutes(phut));
	}

	private ResultActions danhSach(String them) throws Exception {
		return this.mockMvc.perform(get("/api/v1/ip-blocks?x=1" + them).cookie(new Cookie("access_token", this.admin)));
	}

	private ResultActions goChan(String token, String loai, String khoaIp) throws Exception {
		MockHttpServletRequestBuilder r = delete("/api/v1/ip-blocks/" + loai)
			.header("X-Requested-With", "XMLHttpRequest")
			.cookie(new Cookie("access_token", token));
		if (khoaIp != null) {
			r.param("khoaIp", khoaIp);
		}
		return this.mockMvc.perform(r);
	}

	private List<Map<String, Object>> nhatKyGo() {
		return this.jdbc.queryForList(
				"SELECT * FROM nhat_ky_he_thong WHERE loai_thao_tac LIKE 'AUTH_GO_CHAN_IP%' AND ma_log > ? ORDER BY ma_log",
				this.maLogDau);
	}

}
