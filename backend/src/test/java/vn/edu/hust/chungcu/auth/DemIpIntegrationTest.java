package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * Xem IP đang đếm (spec 0033): định nghĩa đang đếm, cờ sắp bị chặn, sắp xếp, phân trang,
 * lọc, phân quyền, chỉ đọc.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
class DemIpIntegrationTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private static final String IP_A = "203.0.113.7";

	private static final String IPV6 = "2001:db8:1:2:0:0:0:0/64";

	private static final String KE_TOAN = "0900000004";

	private static final String CU_DAN = "0900000007";

	private static final String SAI = "SaiMatKhau1";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	String admin;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		this.jdbc.update("TRUNCATE yeu_cau_dat_lai_ip");
		this.clock.reset();
		this.admin = new AuthApi(this.mockMvc).accessToken(TaiKhoanApi.ADMIN);
		// Đăng nhập của Quản trị viên để lại một dòng bộ đếm 0, dọn cho sạch
		this.jdbc.update("TRUNCATE dang_nhap_sai_ip");
	}

	// AC-1, AC-3: số lần, ngưỡng, mốc, thời gian còn lại, cờ từ 15 lần
	@Test
	void dangNhapSaiHienSoLanVaCo() throws Exception {
		dangNhapSai(12);
		Instant lanCuoi = this.clock.instant();
		danhSach("").andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.data.totalItems").value(1))
			.andExpect(jsonPath("$.data.items[0].loai").value("DANG_NHAP"))
			.andExpect(jsonPath("$.data.items[0].khoaIp").value(IP_A))
			.andExpect(jsonPath("$.data.items[0].soLan").value(12))
			.andExpect(jsonPath("$.data.items[0].nguong").value(20))
			.andExpect(jsonPath("$.data.items[0].lanCuoi").value(lanCuoi.toString()))
			.andExpect(jsonPath("$.data.items[0].hetDemLuc").value(lanCuoi.plus(Duration.ofMinutes(15)).toString()))
			.andExpect(jsonPath("$.data.items[0].conLaiGiay").value(900))
			.andExpect(jsonPath("$.data.items[0].sapBiChan").value(false));
		dangNhapSai(2);
		danhSach("").andExpect(jsonPath("$.data.items[0].sapBiChan").value(false));
		dangNhapSai(1);
		danhSach("").andExpect(jsonPath("$.data.items[0].soLan").value(15))
			.andExpect(jsonPath("$.data.items[0].sapBiChan").value(true));
	}

	// AC-1, AC-3: ngưỡng 10, cờ từ 8; một IP ở hai loại cho hai phần tử
	@Test
	void quenMatKhauVaHaiLoaiCungIp() throws Exception {
		dem("yeu_cau_dat_lai_ip", IP_A, 7);
		danhSach("").andExpect(jsonPath("$.data.items[0].nguong").value(10))
			.andExpect(jsonPath("$.data.items[0].conLaiGiay").value(3600))
			.andExpect(jsonPath("$.data.items[0].sapBiChan").value(false));
		this.jdbc.update("UPDATE yeu_cau_dat_lai_ip SET so_yeu_cau = 8");
		danhSach("").andExpect(jsonPath("$.data.items[0].sapBiChan").value(true));
		dem("dang_nhap_sai_ip", IP_A, 1);
		danhSach("").andExpect(jsonPath("$.data.totalItems").value(2));
	}

	// AC-2: đang chặn, bộ đếm 0, hết cửa sổ (kể cả đúng biên), mốc NULL không hiện
	@Test
	void loaiTruDongKhongDangDem() throws Exception {
		dem("dang_nhap_sai_ip", IP_A, 3);
		chen("dang_nhap_sai_ip", "192.0.2.1", 5, this.clock.instant().plus(Duration.ofHours(1)), this.clock.instant());
		chen("dang_nhap_sai_ip", "192.0.2.2", 0, this.clock.instant().minusSeconds(5), this.clock.instant());
		chen("yeu_cau_dat_lai_ip", "192.0.2.3", 4, null, null);
		danhSach("").andExpect(jsonPath("$.data.totalItems").value(1))
			.andExpect(jsonPath("$.data.items[0].khoaIp").value(IP_A));

		this.clock.advance(Duration.ofMinutes(15).minusNanos(1000));
		danhSach("").andExpect(jsonPath("$.data.totalItems").value(1))
			.andExpect(jsonPath("$.data.items[0].conLaiGiay").value(1));
		this.clock.advance(Duration.ofNanos(1000));
		danhSach("").andExpect(jsonPath("$.data.totalItems").value(0));
	}

	// AC-2: hết chặn mà chưa có lượt mới thì không hiện, có lượt mới thì hiện với số mới
	@Test
	void hetChanRoiMoiDemLai() throws Exception {
		dangNhapSai(20);
		danhSach("").andExpect(jsonPath("$.data.totalItems").value(0));
		this.clock.advance(Duration.ofMinutes(15));
		danhSach("").andExpect(jsonPath("$.data.totalItems").value(0));
		dangNhapSai(1);
		danhSach("").andExpect(jsonPath("$.data.items[0].soLan").value(1));
	}

	// AC-1: hoàn lượt đưa số lần và mốc về lần sai cuối, kể cả ở lượt thứ N
	@Test
	void hoanLuotGiuMocCuaLanSai() throws Exception {
		TaiKhoanThu.TaiKhoan tk = new TaiKhoanThu(this.jdbc).tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
		dangNhapSai(3);
		Instant lanSai = this.clock.instant();
		this.clock.advance(Duration.ofMinutes(1));
		dangNhap(tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).andExpect(status().isOk());
		danhSach("").andExpect(jsonPath("$.data.items[0].soLan").value(3))
			.andExpect(jsonPath("$.data.items[0].lanCuoi").value(lanSai.toString()))
			.andExpect(jsonPath("$.data.items[0].hetDemLuc").value(lanSai.plus(Duration.ofMinutes(15)).toString()));

		dangNhapSai(16);
		Instant lanSaiThu19 = this.clock.instant();
		this.clock.advance(Duration.ofMinutes(1));
		dangNhap(tk.soDienThoai(), AuthApi.MAT_KHAU_SEED).andExpect(status().isOk());
		danhSach("").andExpect(jsonPath("$.data.items[0].soLan").value(19))
			.andExpect(jsonPath("$.data.items[0].lanCuoi").value(lanSaiThu19.toString()));
	}

	// AC-1: dữ liệu vượt ngưỡng (chèn tay) vẫn trả nguyên giá trị
	@Test
	void vuotNguongVanHien() throws Exception {
		dem("dang_nhap_sai_ip", IP_A, 25);
		danhSach("").andExpect(jsonPath("$.data.items[0].soLan").value(25))
			.andExpect(jsonPath("$.data.items[0].sapBiChan").value(true));
	}

	// AC-4: mức độ so được hai loại, thứ tự phụ, hetDemLuc, sort sai
	@Test
	void sapXep() throws Exception {
		dem("yeu_cau_dat_lai_ip", "10.0.0.1", 7);
		dem("dang_nhap_sai_ip", "10.0.0.2", 16);
		this.clock.advance(Duration.ofMinutes(1));
		dem("dang_nhap_sai_ip", "10.0.0.3", 14);

		assertThat(khoaIp("")).containsExactly("10.0.0.2", "10.0.0.1", "10.0.0.3");
		assertThat(khoaIp("&sort=mucDo,asc")).containsExactly("10.0.0.1", "10.0.0.3", "10.0.0.2");
		assertThat(khoaIp("&sort=hetDemLuc,asc")).containsExactly("10.0.0.2", "10.0.0.3", "10.0.0.1");
		assertThat(khoaIp("&sort=hetDemLuc,desc")).containsExactly("10.0.0.1", "10.0.0.3", "10.0.0.2");
		danhSach("&sort=chanDen,desc").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("sort"));
	}

	// AC-4: 25 dòng chia hai trang ổn định
	@Test
	void phanTrangOnDinh() throws Exception {
		for (int i = 1; i <= 25; i++) {
			dem("dang_nhap_sai_ip", "10.0.0." + i, 3);
		}
		List<String> tatCa = new ArrayList<>(khoaIp("&size=20"));
		assertThat(tatCa).hasSize(20);
		tatCa.addAll(khoaIp("&size=20&page=2"));
		assertThat(tatCa).hasSize(25).doesNotHaveDuplicates().isSorted();
		danhSach("&page=9").andExpect(jsonPath("$.data.items.length()").value(0))
			.andExpect(jsonPath("$.data.totalItems").value(25));
	}

	// AC-5: lọc loại, tìm IP đầy đủ, cùng /64, chuỗi con, ký tự đặc biệt, thứ tự lỗi
	@Test
	void locVaTim() throws Exception {
		dem("dang_nhap_sai_ip", IP_A, 3);
		dem("yeu_cau_dat_lai_ip", IP_A, 3);
		dem("dang_nhap_sai_ip", IPV6, 3);
		danhSach("&loai=DANG_NHAP").andExpect(jsonPath("$.data.totalItems").value(2));
		danhSach("&loai=QUEN_MAT_KHAU").andExpect(jsonPath("$.data.totalItems").value(1));
		danhSach("&q=2001:db8:1:2::abcd").andExpect(jsonPath("$.data.items[0].khoaIp").value(IPV6));
		danhSach("&q=113.7").andExpect(jsonPath("$.data.totalItems").value(2));
		danhSach("&q=%25").andExpect(status().isOk()).andExpect(jsonPath("$.data.totalItems").value(0));
		danhSach("&q=_").andExpect(jsonPath("$.data.totalItems").value(0));
		danhSach("&loai=ABC&size=0").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[0].field").value("size"))
			.andExpect(jsonPath("$.errors[1].field").value("loai"));
	}

	// AC-6: chỉ Quản trị viên
	@Test
	void chiQuanTriVien() throws Exception {
		AuthApi auth = new AuthApi(this.mockMvc);
		for (String so : List.of(TaiKhoanApi.BQL, TaiKhoanApi.KY_THUAT, KE_TOAN, CU_DAN)) {
			String token = auth.accessToken(so);
			this.mockMvc.perform(get("/api/v1/ip-counters").cookie(new Cookie("access_token", token)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
		}
		this.mockMvc.perform(get("/api/v1/ip-counters"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.errorCode").value("UNAUTHENTICATED"));
	}

	// AC-7: xem không đổi cột nào và không ghi nhật ký
	@Test
	void chiDoc() throws Exception {
		dem("dang_nhap_sai_ip", IP_A, 16);
		dem("yeu_cau_dat_lai_ip", IP_A, 9);
		chen("dang_nhap_sai_ip", "192.0.2.1", 5, this.clock.instant().minusSeconds(60),
				this.clock.instant().minus(Duration.ofHours(2)));
		List<Map<String, Object>> dangNhap = toanBo("dang_nhap_sai_ip");
		List<Map<String, Object>> quenMatKhau = toanBo("yeu_cau_dat_lai_ip");
		NhatKyDb nhatKy = new NhatKyDb(this.jdbc);
		String maLog = nhatKy.maLogCuoi();

		danhSach("&q=203.0.113.7").andExpect(status().isOk());

		assertThat(toanBo("dang_nhap_sai_ip")).isEqualTo(dangNhap);
		assertThat(toanBo("yeu_cau_dat_lai_ip")).isEqualTo(quenMatKhau);
		assertThat(nhatKy.toanBoSau(maLog)).isEmpty();
	}

	private void dangNhapSai(int soLan) throws Exception {
		for (int i = 0; i < soLan; i++) {
			dangNhap(TaiKhoanApi.soMoi(), SAI);
		}
	}

	private ResultActions dangNhap(String taiKhoan, String matKhau) throws Exception {
		return this.mockMvc.perform(AuthApi.loginRequest(taiKhoan, matKhau).with((r) -> {
			r.setRemoteAddr(IP_A);
			return r;
		}));
	}

	/** Một dòng đang đếm, lượt cuối là lúc này. */
	private void dem(String bang, String khoa, int soLan) {
		chen(bang, khoa, soLan, null, this.clock.instant());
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

	private List<Map<String, Object>> toanBo(String bang) {
		return this.jdbc.queryForList("SELECT * FROM " + bang + " ORDER BY khoa_ip");
	}

	private ResultActions danhSach(String them) throws Exception {
		return this.mockMvc
			.perform(get("/api/v1/ip-counters?x=1" + them).cookie(new Cookie("access_token", this.admin)));
	}

	private List<String> khoaIp(String them) throws Exception {
		String body = danhSach(them).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		List<String> khoa = new ArrayList<>();
		for (JsonNode dong : JSON.readTree(body).get("data").get("items")) {
			khoa.add(dong.get("khoaIp").asString());
		}
		return khoa;
	}

}
