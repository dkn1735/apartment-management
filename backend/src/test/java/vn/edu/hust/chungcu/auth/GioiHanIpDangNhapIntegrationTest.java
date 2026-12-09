package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * Giới hạn đăng nhập theo IP (spec 0030, AC-1 tới AC-10, AC-12): giữ lượt trước mọi bước,
 * hoàn lượt khi mật khẩu khớp, cửa sổ đếm, song song, nhật ký.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class GioiHanIpDangNhapIntegrationTest {

	private static final String IP_A = "203.0.113.7";

	private static final String KHOA_A = "203.0.113.7";

	private static final String IP_B = "198.51.100.9";

	private static final String SAI = "SaiMatKhau1";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@MockitoSpyBean
	PasswordEncoder passwordEncoder;

	@BeforeEach
	void setUp() {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.clock.reset();
		clearInvocations(this.passwordEncoder);
	}

	// AC-1, AC-2, AC-6: lượt 20 trên 20 định danh khác nhau thì 429; IP khác vẫn vào
	@Test
	void haiMuoiLanSaiThiChanIpNhungIpKhacVanVao() throws Exception {
		TaiKhoanThu.TaiKhoan tk = taoTaiKhoan();
		for (int i = 0; i < 19; i++) {
			login(IP_A, TaiKhoanApi.soMoi(), SAI).andExpect(status().isUnauthorized());
		}
		expectChan(login(IP_A, TaiKhoanApi.soMoi(), SAI), 900);
		assertThat(dongIp(KHOA_A).get("khoa_tam_den")).isNotNull();

		clearInvocations(this.passwordEncoder);
		expectChan(login(IP_A, tk.soDienThoai(), AuthApi.MAT_KHAU_SEED), 900)
			.andExpect(result -> assertThat(AuthApi.setCookies(result)).isEmpty());
		expectChan(login(IP_A, "khong-phai-dinh-danh", SAI), 900);
		verify(this.passwordEncoder, never()).matches(any(), anyString());

		login(IP_B, tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).andExpect(status().isOk());
	}

	// AC-2: IP đang chặn thì không tiêu lượt của tài khoản, không ghi nhật ký
	@Test
	void ipDangChanKhongTieuLuotTaiKhoanVaKhongGhiNhatKy() throws Exception {
		TaiKhoanThu.TaiKhoan tk = taoTaiKhoan();
		chan(IP_A);
		String maLog = new NhatKyDb(this.jdbc).maLogCuoi();
		for (int i = 0; i < 10; i++) {
			expectChan(login(IP_A, tk.soDienThoai(), SAI), 900);
		}
		assertThat(KhoaTamTestSupport.cua(this.jdbc, tk.maNguoiDung()).soLanSai()).isZero();
		assertThat(new NhatKyDb(this.jdbc).toanBoSau(maLog)).isEmpty();
		// Lần thử trong lúc chặn không kéo dài thời gian chặn
		this.clock.advance(Duration.ofMinutes(10));
		expectChan(login(IP_A, tk.soDienThoai(), SAI), 300);
	}

	// AC-1: body hỏng (400) không giữ lượt và không bị chặn kể cả khi IP đang chặn
	@Test
	void bodyThieuMatKhauKhongTinhLuot() throws Exception {
		taoTaiKhoan();
		login(IP_A, TaiKhoanApi.soMoi(), SAI);
		int truoc = soLanSai(KHOA_A);
		this.mockMvc
			.perform(thietLap(post("/api/v1/auth/login"), IP_A).header("X-Requested-With", "XMLHttpRequest")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"taiKhoan\":\"0912345678\"}"))
			.andExpect(status().isBadRequest());
		assertThat(soLanSai(KHOA_A)).isEqualTo(truoc);
		chan(IP_A);
		this.mockMvc
			.perform(thietLap(post("/api/v1/auth/login"), IP_A).header("X-Requested-With", "XMLHttpRequest")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"taiKhoan\":\"0912345678\"}"))
			.andExpect(status().isBadRequest());
	}

	// AC-3: sai 19, đúng 1, sai 1 thì bị chặn ngay lần sai đó
	@Test
	void dangNhapDungKhongDuaBoDemVeKhong() throws Exception {
		TaiKhoanThu.TaiKhoan tk = taoTaiKhoan();
		for (int i = 0; i < 19; i++) {
			login(IP_A, TaiKhoanApi.soMoi(), SAI).andExpect(status().isUnauthorized());
		}
		login(IP_A, tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).andExpect(status().isOk());
		assertThat(soLanSai(KHOA_A)).isEqualTo(19);
		expectChan(login(IP_A, TaiKhoanApi.soMoi(), SAI), 900);
	}

	// AC-3: lượt thứ 20 mà mật khẩu khớp thì không chặn, không có dòng AUTH_CHAN_IP
	@Test
	void luotThu20MatKhauKhopThiHoanLuot() throws Exception {
		TaiKhoanThu.TaiKhoan tk = taoTaiKhoan();
		for (int i = 0; i < 19; i++) {
			login(IP_A, TaiKhoanApi.soMoi(), SAI).andExpect(status().isUnauthorized());
		}
		NhatKyDb nhatKy = new NhatKyDb(this.jdbc);
		String maLog = nhatKy.maLogCuoi();
		login(IP_A, tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).andExpect(status().isOk());
		Map<String, Object> dong = dongIp(KHOA_A);
		assertThat(dong.get("khoa_tam_den")).isNull();
		assertThat(dong.get("so_lan_sai")).isEqualTo(19);
		assertThat(nhatKy.toanBoSau(maLog)).doesNotContain("AUTH_CHAN_IP_DANG_NHAP");
	}

	// AC-3: nhánh 403 cũng hoàn lượt
	@Test
	void nhanhTaiKhoanKhoaCungHoanLuot() throws Exception {
		TaiKhoanThu.TaiKhoan tk = taoTaiKhoan();
		new TaiKhoanThu(this.jdbc).doiTrangThai(tk.maNguoiDung(), "Tạm khóa");
		login(IP_A, tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).andExpect(status().isForbidden());
		assertThat(soLanSai(KHOA_A)).isZero();
	}

	// AC-3: đăng nhập đúng không giữ bộ đếm sống
	@Test
	void dangNhapDungKhongGiuBoDemSong() throws Exception {
		TaiKhoanThu.TaiKhoan tk = taoTaiKhoan();
		login(IP_A, TaiKhoanApi.soMoi(), SAI);
		this.clock.advance(Duration.ofMinutes(10));
		login(IP_A, tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).andExpect(status().isOk());
		this.clock.advance(Duration.ofMinutes(6));
		login(IP_A, TaiKhoanApi.soMoi(), SAI);
		assertThat(soLanSai(KHOA_A)).isEqualTo(1);
	}

	// AC-4, AC-5, AC-10: lượt 20 trùng lượt thứ 5 của tài khoản
	@Test
	void luotThu20TrungLuotCuoiCuaTaiKhoan() throws Exception {
		TaiKhoanThu.TaiKhoan tk = taoTaiKhoan();
		for (int i = 0; i < 15; i++) {
			login(IP_A, TaiKhoanApi.soMoi(), SAI);
		}
		for (int i = 0; i < 4; i++) {
			login(IP_A, tk.soDienThoai(), SAI).andExpect(status().isUnauthorized());
		}
		NhatKyDb nhatKy = new NhatKyDb(this.jdbc);
		String maLog = nhatKy.maLogCuoi();
		expectChan(login(IP_A, tk.soDienThoai(), SAI), 900);
		assertThat(KhoaTamTestSupport.cua(this.jdbc, tk.maNguoiDung()).khoaTamDen()).isNotNull();
		List<String> loai = this.jdbc.queryForList(
				"SELECT loai_thao_tac FROM nhat_ky_he_thong WHERE ma_log > ? ORDER BY ma_log", String.class, maLog);
		assertThat(loai).containsExactly("AUTH_DANG_NHAP_THAT_BAI", "AUTH_KHOA_TAM_DANG_NHAP",
				"AUTH_CHAN_IP_DANG_NHAP");
		Map<String, Object> chanIp = nhatKy.theoDoiTuong("DiaChiIp").getLast();
		assertThat(chanIp.get("ma_nguoi_dung")).isNull();
		assertThat(chanIp.get("dia_chi_ip")).isEqualTo(IP_A);
		assertThat(NhatKyDb.chiTiet(chanIp).get("khoaIp").asString()).isEqualTo(KHOA_A);
		assertThat(chanIp.get("chi_tiet").toString()).doesNotContain(tk.soDienThoai(), AuthApi.MAT_KHAU_SEED, SAI);
	}

	// AC-4: lượt bị khóa tạm tài khoản chặn vẫn tính một lượt IP
	@Test
	void luotBiKhoaTamTaiKhoanVanTinhLuotIp() throws Exception {
		TaiKhoanThu.TaiKhoan tk = taoTaiKhoan();
		for (int i = 0; i < 5; i++) {
			login(IP_A, tk.soDienThoai(), SAI);
		}
		int truoc = soLanSai(KHOA_A);
		login(IP_A, tk.soDienThoai(), SAI).andExpect(status().isTooManyRequests());
		assertThat(soLanSai(KHOA_A)).isEqualTo(truoc + 1);
	}

	// AC-7: cửa sổ đếm
	@Test
	void cuaSoDem() throws Exception {
		for (int i = 0; i < 19; i++) {
			login(IP_A, TaiKhoanApi.soMoi(), SAI);
		}
		this.clock.advance(Duration.ofMinutes(15));
		login(IP_A, TaiKhoanApi.soMoi(), SAI).andExpect(status().isUnauthorized());
		assertThat(soLanSai(KHOA_A)).isEqualTo(1);

		KhoaTamTestSupport.datLai(this.jdbc);
		this.clock.reset();
		for (int i = 0; i < 19; i++) {
			login(IP_A, TaiKhoanApi.soMoi(), SAI);
		}
		this.clock.advance(Duration.ofMinutes(14).plusSeconds(59));
		expectChan(login(IP_A, TaiKhoanApi.soMoi(), SAI), 900);

		// Hết khoa_tam_den thì vào lại, bộ đếm từ 1
		this.clock.advance(Duration.ofMinutes(15));
		login(IP_A, TaiKhoanApi.soMoi(), SAI).andExpect(status().isUnauthorized());
		assertThat(soLanSai(KHOA_A)).isEqualTo(1);
	}

	// AC-8: 40 request song song, đúng 20 lần bcrypt
	@Test
	void songSong40Request() throws Exception {
		List<String> thatList = IntStream.range(0, 3).mapToObj((i) -> taoTaiKhoan().soDienThoai()).toList();
		clearInvocations(this.passwordEncoder);
		RequestBuilder[] requests = IntStream.range(0, 40)
			.mapToObj((i) -> thietLap(AuthApi.loginRequest((i < 3) ? thatList.get(i) : TaiKhoanApi.soMoi(), SAI + i),
					IP_A))
			.toArray(RequestBuilder[]::new);
		List<MvcResult> ketQua = AuthApi.songSong(this.mockMvc, requests);
		Map<Integer, Long> theoStatus = ketQua.stream()
			.collect(Collectors.groupingBy((r) -> r.getResponse().getStatus(), Collectors.counting()));
		long chan = ketQua.stream().filter(GioiHanIpDangNhapIntegrationTest::laChanIp).count();
		assertThat(chan).isEqualTo(21);
		assertThat(theoStatus.getOrDefault(401, 0L)).isEqualTo(19);
		verify(this.passwordEncoder, times(20)).matches(any(), anyString());
		assertThat(dongIp(KHOA_A).get("khoa_tam_den")).isNotNull();
	}

	// AC-12: job dọn xóa dòng hết tác dụng, giữ dòng đang chặn
	@Test
	void donDepXoaDongHetTacDung(@Autowired vn.edu.hust.chungcu.auth.service.GioiHanIpDangNhapService service)
			throws Exception {
		login(IP_B, TaiKhoanApi.soMoi(), SAI);
		chan(IP_A);
		this.clock.advance(Duration.ofMinutes(16));
		assertThat(service.donDep()).isEqualTo(2);
		chan(IP_A);
		this.clock.advance(Duration.ofMinutes(1));
		assertThat(service.donDep()).isZero();
		assertThat(dongIp(KHOA_A)).isNotNull();
	}

	private static boolean laChanIp(MvcResult ketQua) {
		try {
			return ketQua.getResponse().getContentAsString().contains("AUTH_IP_RATE_LIMITED");
		}
		catch (java.io.UnsupportedEncodingException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private TaiKhoanThu.TaiKhoan taoTaiKhoan() {
		return new TaiKhoanThu(this.jdbc).tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
	}

	private void chan(String ip) throws Exception {
		for (int i = 0; i < 20; i++) {
			login(ip, TaiKhoanApi.soMoi(), SAI);
		}
	}

	private ResultActions login(String ip, String taiKhoan, String matKhau) throws Exception {
		return this.mockMvc.perform(thietLap(AuthApi.loginRequest(taiKhoan, matKhau), ip));
	}

	private static MockHttpServletRequestBuilder thietLap(MockHttpServletRequestBuilder builder, String ip) {
		return builder.with((r) -> {
			r.setRemoteAddr(ip);
			return r;
		});
	}

	private static ResultActions expectChan(ResultActions actions, int retryAfter) throws Exception {
		return actions.andExpect(status().isTooManyRequests())
			.andExpect(header().string("Retry-After", Integer.toString(retryAfter)))
			.andExpect(jsonPath("$.errorCode").value("AUTH_IP_RATE_LIMITED"))
			.andExpect(jsonPath("$.errors").isEmpty())
			.andExpect(jsonPath("$.data").doesNotExist());
	}

	private Map<String, Object> dongIp(String khoa) {
		return this.jdbc.queryForList("SELECT * FROM dang_nhap_sai_ip WHERE khoa_ip = ?", khoa)
			.stream()
			.findFirst()
			.orElse(null);
	}

	private int soLanSai(String khoa) {
		Map<String, Object> dong = dongIp(khoa);
		return (dong != null) ? (Integer) dong.get("so_lan_sai") : 0;
	}

}
