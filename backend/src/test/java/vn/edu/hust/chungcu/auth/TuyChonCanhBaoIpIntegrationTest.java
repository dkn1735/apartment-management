package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.util.GreenMail;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import jakarta.servlet.http.Cookie;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.chungcu.GreenMailTestConfiguration;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.common.config.AsyncConfig;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * Tùy chọn nhận cảnh báo IP và thư "đã bị chặn" (spec 0036) trên PostgreSQL thật và máy
 * chủ SMTP nhúng.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class, GreenMailTestConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
@ExtendWith(OutputCaptureExtension.class)
class TuyChonCanhBaoIpIntegrationTest {

	private static final String URL = "/api/v1/auth/profile/ip-alerts";

	private static final String IP = "203.0.113.7";

	private final List<String> quanTriThem = new ArrayList<>();

	@Autowired
	MockMvc mockMvc;

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	GreenMail greenMail;

	@Autowired
	@Qualifier(AsyncConfig.EMAIL_EXECUTOR)
	ThreadPoolTaskExecutor emailExecutor;

	private TaiKhoanThu taiKhoan;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		QuenMatKhauThu.datLai(this.jdbc, this.greenMail, this.emailExecutor);
		this.clock.reset();
		this.taiKhoan = new TaiKhoanThu(this.jdbc);
	}

	@AfterEach
	void donQuanTri() {
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		this.quanTriThem.forEach((ma) -> this.jdbc.update("DELETE FROM quan_tri_vien WHERE ma_nguoi_dung = ?", ma));
		this.quanTriThem.clear();
		this.jdbc.update(
				"UPDATE quan_tri_vien SET nhan_canh_bao_sap_chan = true, nhan_canh_bao_da_chan = false, nhan_tom_tat_canh_bao_ip = true");
	}

	// AC-1, AC-2, AC-3, AC-4
	@Test
	void doiTuyChonCuaChinhMinhVaGhiNhatKyMotLan() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		TaiKhoanThu.TaiKhoan b = themQuanTri();
		String tokenA = token(a.soDienThoai());
		String tokenB = token(b.soDienThoai());
		long truocKhiTat = soKhacNhanSapChan(tokenB);
		xem(tokenA).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nhanSapChan").value(true))
			.andExpect(jsonPath("$.data.nhanDaChan").value(false))
			.andExpect(jsonPath("$.data.toiLaNguoiNhanSapChan").value(true))
			.andExpect(jsonPath("$.data.toiLaNguoiNhanDaChan").value(false));
		NhatKyDb nhatKy = new NhatKyDb(this.jdbc);

		doi(tokenA, false, false).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nhanSapChan").value(false))
			.andExpect(jsonPath("$.data.toiLaNguoiNhanSapChan").value(false));
		doi(tokenA, false, false).andExpect(status().isOk());

		assertThat(soKhacNhanSapChan(tokenB)).isEqualTo(truocKhiTat - 1);
		List<Map<String, Object>> dong = nhatKy.cua(a.maNguoiDung())
			.stream()
			.filter((d) -> d.get("loai_thao_tac").equals("AUTH_DOI_TUY_CHON_CANH_BAO_IP"))
			.toList();
		assertThat(dong).hasSize(1);
		assertThat(NhatKyDb.chiTiet(dong.get(0)).path("truoc").path("nhanSapChan").booleanValue()).isTrue();
		assertThat(NhatKyDb.chiTiet(dong.get(0)).path("sau").path("nhanSapChan").booleanValue()).isFalse();
	}

	// AC-2, AC-3: vai trò khác, chưa đăng nhập, thiếu trường, vai trò vừa bị gỡ
	@Test
	void phanQuyenVaDuLieuVao() throws Exception {
		String bql = token(TaiKhoanApi.BQL);
		xem(bql).andExpect(status().isForbidden());
		doi(bql, true, true).andExpect(status().isForbidden());
		this.mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		String token = token(a.soDienThoai());
		this.mockMvc.perform(dat(token, "{\"nhanSapChan\":true}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
		this.mockMvc.perform(dat(token, "{\"nhanSapChan\":true,\"nhanDaChan\":true}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
		this.mockMvc.perform(dat(token, "{\"nhanSapChan\":true,\"nhanDaChan\":true,\"nhanTomTat\":null}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));

		this.jdbc.update("DELETE FROM quan_tri_vien WHERE ma_nguoi_dung = ?", a.maNguoiDung());
		xem(token).andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
		doi(token, true, true).andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
	}

	// Spec 0040, AC-4, AC-5, AC-6: công tắc tóm tắt, số đếm và nhật ký một dòng
	@Test
	void congTacTomTatDoiDemVaGhiNhatKyMotLan() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		TaiKhoanThu.TaiKhoan b = themQuanTri();
		String tokenA = token(a.soDienThoai());
		String tokenB = token(b.soDienThoai());
		xem(tokenA).andExpect(jsonPath("$.data.nhanTomTat").value(true))
			.andExpect(jsonPath("$.data.toiLaNguoiNhanTomTat").value(true));
		long truoc = soKhacNhanTomTat(tokenB);

		doi(tokenA, true, false, false).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.nhanTomTat").value(false))
			.andExpect(jsonPath("$.data.toiLaNguoiNhanTomTat").value(false));
		doi(tokenA, true, false, false).andExpect(status().isOk());

		assertThat(soKhacNhanTomTat(tokenB)).isEqualTo(truoc - 1);
		List<Map<String, Object>> dong = new NhatKyDb(this.jdbc).cua(a.maNguoiDung())
			.stream()
			.filter((d) -> d.get("loai_thao_tac").equals("AUTH_DOI_TUY_CHON_CANH_BAO_IP"))
			.toList();
		assertThat(dong).hasSize(1);
		assertThat(NhatKyDb.chiTiet(dong.get(0)).path("truoc").path("nhanTomTat").booleanValue()).isTrue();
		assertThat(NhatKyDb.chiTiet(dong.get(0)).path("sau").path("nhanTomTat").booleanValue()).isFalse();

		// đổi cả ba trong một PUT vẫn chỉ thêm một dòng
		doi(tokenA, false, true, true).andExpect(status().isOk());
		assertThat(new NhatKyDb(this.jdbc).cua(a.maNguoiDung())
			.stream()
			.filter((d) -> d.get("loai_thao_tac").equals("AUTH_DOI_TUY_CHON_CANH_BAO_IP"))
			.count()).isEqualTo(2);
	}

	// Spec 0040, AC-4: bật tóm tắt nhưng tắt cả hai mức thì không được đếm
	@Test
	void batTomTatNhungTatCaHaiMucKhongDuocDem() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		TaiKhoanThu.TaiKhoan b = themQuanTri();
		String tokenA = token(a.soDienThoai());
		long truoc = soKhacNhanTomTat(tokenA);
		datCongTac(b, false, false);

		assertThat(soKhacNhanTomTat(tokenA)).isEqualTo(truoc - 1);
		xem(token(b.soDienThoai())).andExpect(jsonPath("$.data.nhanTomTat").value(true))
			.andExpect(jsonPath("$.data.toiLaNguoiNhanTomTat").value(false));
	}

	// Spec 0040, AC-7: người nhận tóm tắt cuối cùng tắt thì có log WARN
	@Test
	void nguoiNhanTomTatCuoiTatThiLogWarn(CapturedOutput output) throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_tom_tat_canh_bao_ip = false WHERE ma_nguoi_dung <> ?",
				a.maNguoiDung());

		doi(token(a.soDienThoai()), true, false, false).andExpect(status().isOk());

		assertThat(output.getAll())
			.contains("Không còn Quản trị viên nào nhận thư tóm tắt cảnh báo IP sau khi " + a.maNguoiDung() + " tắt");
	}

	// AC-2: email rỗng và tài khoản bị khóa không phải người nhận, dù công tắc bật
	@Test
	void emailRongVaBiKhoaKhongTinhLaNguoiNhan() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		String tokenA = token(a.soDienThoai());
		long truoc = soKhacNhanSapChan(tokenA);
		TaiKhoanThu.TaiKhoan khongEmail = themQuanTri();
		TaiKhoanThu.TaiKhoan biKhoa = themQuanTri();
		String tokenKhongEmail = token(khongEmail.soDienThoai());
		this.taiKhoan.doiTrangThai(biKhoa.maNguoiDung(), "Tạm khóa");
		this.jdbc.update("UPDATE nguoi_dung_he_thong SET email = '' WHERE ma_nguoi_dung = ?", khongEmail.maNguoiDung());
		try {
			assertThat(soKhacNhanSapChan(tokenA)).isEqualTo(truoc);
			xem(tokenKhongEmail).andExpect(jsonPath("$.data.nhanSapChan").value(true))
				.andExpect(jsonPath("$.data.toiLaNguoiNhanSapChan").value(false));
		}
		finally {
			// email là UNIQUE: trả lại để test khác còn dùng được chuỗi rỗng
			this.jdbc.update("UPDATE nguoi_dung_he_thong SET email = ? WHERE ma_nguoi_dung = ?", khongEmail.email(),
					khongEmail.maNguoiDung());
		}
	}

	// AC-6: lượt 20 mà mật khẩu đúng thì không có thư
	@Test
	void luotCuoiDungMatKhauKhongCoThu() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		datCongTac(a, true, true);
		datDem(19);

		this.mockMvc.perform(tuIp(AuthApi.loginRequest(a.soDienThoai(), AuthApi.MAT_KHAU_SEED)))
			.andExpect(status().isOk());

		assertThat(soLichSu("DA_CHAN")).isZero();
	}

	// AC-4: người cuối cùng tắt thì có log WARN
	@Test
	void nguoiCuoiTatThiLogWarn(CapturedOutput output) throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_canh_bao_sap_chan = false WHERE ma_nguoi_dung <> ?",
				a.maNguoiDung());

		doi(token(a.soDienThoai()), false, false).andExpect(status().isOk());

		assertThat(output.getAll())
			.contains("Không còn Quản trị viên nào nhận cảnh báo IP sắp bị chặn sau khi " + a.maNguoiDung() + " tắt");
	}

	// AC-5
	@Test
	void thuSapBiChanChiToiNguoiDangBat() throws Exception {
		TaiKhoanThu.TaiKhoan tat = themQuanTri();
		TaiKhoanThu.TaiKhoan bat = themQuanTri();
		datCongTac(tat, false, false);
		datDem(14);

		dangNhapSai().andExpect(status().isUnauthorized());

		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(nguoiNhan()).contains(bat.email()).doesNotContain(tat.email());
	}

	// AC-6, AC-7, AC-9, AC-10: lượt 20 có thư, mỗi lần chặn một thư
	@Test
	void ipBiChanThiNguoiBatNhanMotThu() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		datCongTac(a, false, true);
		datDem(19);

		dangNhapSai().andExpect(status().isTooManyRequests());
		dangNhapSai().andExpect(status().isTooManyRequests());

		MimeMessage thu = QuenMatKhauThu.choEmail(this.greenMail, 1)[0];
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(nguoiNhan()).containsExactly(a.email());
		assertThat(thu.getSubject()).isEqualTo("Đã chặn: IP " + IP + " bị chặn đăng nhập");
		assertThat(QuenMatKhauThu.noiDung(thu).chuThuong()).contains("Đã chạm 20 lần trong 15 phút",
				"Bị chặn đến 08:15 16/11/2026", "http://localhost:3000/chan-ip?q=" + IP,
				"Bạn nhận thư này vì đang bật cảnh báo IP đã bị chặn.",
				"http://localhost:3000/ho-so#ho-so-canh-bao-ip");

		// Gỡ chặn rồi chặn lại thì có thư mới
		this.jdbc.update("DELETE FROM dang_nhap_sai_ip WHERE khoa_ip = ?", IP);
		datDem(19);
		dangNhapSai().andExpect(status().isTooManyRequests());
		assertThat(soLichSu("DA_CHAN")).isEqualTo(2);
	}

	// AC-6: quên mật khẩu, yêu cầu thứ 10
	@Test
	void quenMatKhauBiChanThiCoThu() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		datCongTac(a, false, true);
		this.jdbc.update("INSERT INTO yeu_cau_dat_lai_ip (khoa_ip, so_yeu_cau, lan_cuoi_luc) VALUES (?, 9, ?)", IP,
				Timestamp.from(this.clock.instant()));

		this.mockMvc.perform(tuIp(QuenMatKhauThu.yeuCau("khong-co@chungcu.test"))).andExpect(status().isOk());

		MimeMessage thu = QuenMatKhauThu.choEmail(this.greenMail, 1)[0];
		assertThat(thu.getSubject()).endsWith("bị chặn quên mật khẩu");
		assertThat(QuenMatKhauThu.noiDung(thu).chuThuong()).contains("Đã chạm 10 lần trong 60 phút");
	}

	// AC-8: không ai bật thì không ghi lịch sử
	@Test
	void khongAiBatThiKhongGhiLichSu() throws Exception {
		datDem(19);
		dangNhapSai().andExpect(status().isTooManyRequests());
		assertThat(soLichSu("DA_CHAN")).isZero();
	}

	// AC-8: trần riêng theo mức
	@Test
	void tranMoiMucDocLap(CapturedOutput output) throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri();
		datCongTac(a, true, true);
		themLichSu("SAP_CHAN", 10);
		datDem(19);
		dangNhapSai().andExpect(status().isTooManyRequests());
		assertThat(soLichSu("DA_CHAN")).isEqualTo(1);

		themLichSu("DA_CHAN", 9);
		this.jdbc.update("DELETE FROM dang_nhap_sai_ip WHERE khoa_ip = ?", IP);
		datDem(19);
		dangNhapSai().andExpect(status().isTooManyRequests());
		assertThat(soLichSu("DA_CHAN")).isEqualTo(10);
		assertThat(output.getAll()).contains("Bỏ cảnh báo IP đã bị chặn vì vượt trần: loai=DANG_NHAP, khoaIp=" + IP);
	}

	private TaiKhoanThu.TaiKhoan themQuanTri() {
		TaiKhoanThu.TaiKhoan moi = this.taiKhoan.tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
		this.jdbc.update("INSERT INTO quan_tri_vien (ma_nguoi_dung) VALUES (?)", moi.maNguoiDung());
		this.quanTriThem.add(moi.maNguoiDung());
		return moi;
	}

	private void datCongTac(TaiKhoanThu.TaiKhoan tk, boolean sapChan, boolean daChan) {
		this.jdbc.update("""
				UPDATE quan_tri_vien SET nhan_canh_bao_sap_chan = ?, nhan_canh_bao_da_chan = ?
				WHERE ma_nguoi_dung = ?""", sapChan, daChan, tk.maNguoiDung());
	}

	private String token(String soDienThoai) throws Exception {
		return new AuthApi(this.mockMvc).accessToken(soDienThoai);
	}

	private ResultActions xem(String token) throws Exception {
		return this.mockMvc.perform(get(URL).cookie(new Cookie("access_token", token)));
	}

	private ResultActions doi(String token, boolean sapChan, boolean daChan) throws Exception {
		return doi(token, sapChan, daChan, true);
	}

	private ResultActions doi(String token, boolean sapChan, boolean daChan, boolean tomTat) throws Exception {
		return this.mockMvc.perform(dat(token,
				"{\"nhanSapChan\":%s,\"nhanDaChan\":%s,\"nhanTomTat\":%s}".formatted(sapChan, daChan, tomTat)));
	}

	private static MockHttpServletRequestBuilder dat(String token, String body) {
		return put(URL).cookie(new Cookie("access_token", token))
			.header("X-Requested-With", "XMLHttpRequest")
			.contentType(MediaType.APPLICATION_JSON)
			.content(body);
	}

	private long soKhacNhanSapChan(String token) throws Exception {
		String body = xem(token).andReturn().getResponse().getContentAsString();
		return ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.data.soNguoiKhacNhanSapChan")).longValue();
	}

	private long soKhacNhanTomTat(String token) throws Exception {
		String body = xem(token).andReturn().getResponse().getContentAsString();
		return ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.data.soNguoiKhacNhanTomTat")).longValue();
	}

	private void datDem(int soLan) {
		this.jdbc.update("INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai, lan_sai_cuoi_luc) VALUES (?, ?, ?)", IP,
				soLan, Timestamp.from(this.clock.instant()));
	}

	private ResultActions dangNhapSai() throws Exception {
		return this.mockMvc.perform(tuIp(AuthApi.loginRequest(TaiKhoanApi.soMoi(), "SaiMatKhau1")));
	}

	private static MockHttpServletRequestBuilder tuIp(MockHttpServletRequestBuilder builder) {
		return builder.with((r) -> {
			r.setRemoteAddr(IP);
			return r;
		});
	}

	private void themLichSu(String muc, int soDong) {
		for (int i = 0; i < soDong; i++) {
			this.jdbc.update("""
					INSERT INTO canh_bao_ip_da_gui (muc, loai, khoa_ip, gui_luc)
					VALUES (?, 'DANG_NHAP', '198.51.100.1', ?)""", muc, Timestamp.from(this.clock.instant()));
		}
	}

	private int soLichSu(String muc) {
		return this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_da_gui WHERE muc = ?", Integer.class, muc);
	}

	private List<String> nguoiNhan() throws Exception {
		List<String> nguoiNhan = new ArrayList<>();
		for (MimeMessage m : this.greenMail.getReceivedMessages()) {
			nguoiNhan.add(m.getRecipients(Message.RecipientType.TO)[0].toString());
		}
		return nguoiNhan;
	}

}
