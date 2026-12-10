package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.util.GreenMail;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import java.sql.Timestamp;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.GreenMailTestConfiguration;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.service.CanhBaoIpDaXep;
import vn.edu.hust.chungcu.auth.service.CanhBaoIpCleanupJob;
import vn.edu.hust.chungcu.common.config.AsyncConfig;
import vn.edu.hust.chungcu.nhatky.NhatKyDb;

/**
 * Cảnh báo IP sắp bị chặn (spec 0035) trên PostgreSQL thật và máy chủ SMTP nhúng. Bộ đếm
 * được đặt sẵn bằng SQL để mỗi kịch bản chỉ cần một hai request.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class, GreenMailTestConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
@ExtendWith(OutputCaptureExtension.class)
class CanhBaoIpIntegrationTest {

	private static final String IP_A = "203.0.113.7";

	private static final String SAI = "SaiMatKhau1";

	private final List<String> quanTriThem = new ArrayList<>();

	@Autowired
	CanhBaoIpCleanupJob donDep;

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

	@Autowired
	ApplicationEventPublisher suKien;

	@Autowired
	PlatformTransactionManager transactionManager;

	private TaiKhoanThu taiKhoan;

	private TaiKhoanThu.TaiKhoan tk;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		QuenMatKhauThu.datLai(this.jdbc, this.greenMail, this.emailExecutor);
		this.clock.reset();
		this.taiKhoan = new TaiKhoanThu(this.jdbc);
		this.tk = this.taiKhoan.tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
	}

	@AfterEach
	void goQuanTriThem() {
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		this.quanTriThem.forEach((ma) -> this.jdbc.update("DELETE FROM quan_tri_vien WHERE ma_nguoi_dung = ?", ma));
		this.quanTriThem.clear();
	}

	// AC-1, AC-3, AC-6, AC-7: lần 15 có thư, mỗi Quản trị viên hoạt động một thư; sau đó
	// không thêm
	@Test
	void chamMucThiMoiQuanTriVienNhanMotThu() throws Exception {
		TaiKhoanThu.TaiKhoan quanTri = themQuanTri("Hoạt động");
		TaiKhoanThu.TaiKhoan biKhoa = themQuanTri("Tạm khóa");
		datDemDangNhap(IP_A, 13);
		dangNhapSai(IP_A);
		assertThat(soCanhBao()).isZero();

		dangNhapSai(IP_A);
		assertThat(soCanhBao()).isEqualTo(1);
		int soNguoiNhan = soQuanTriHoatDong();
		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, soNguoiNhan);
		List<String> nguoiNhan = new ArrayList<>();
		for (MimeMessage m : thu) {
			assertThat(m.getRecipients(Message.RecipientType.TO)).hasSize(1);
			nguoiNhan.add(m.getRecipients(Message.RecipientType.TO)[0].toString());
		}
		assertThat(nguoiNhan).contains(quanTri.email()).doesNotContain(biKhoa.email());
		assertThat(thu[0].getSubject()).isEqualTo("Cảnh báo: IP " + IP_A + " sắp bị chặn đăng nhập");
		String link = "http://localhost:3000/chan-ip?che-do=dang-dem&q=" + IP_A;
		QuenMatKhauThu.NoiDung noiDung = QuenMatKhauThu.noiDung(thu[0]);
		// MutableClock đứng ở 08:00 giờ Việt Nam, cửa sổ đăng nhập 15 phút
		assertThat(noiDung.chuThuong()).contains("15 / 20 lần", "08:15 16/11/2026", "Đăng nhập sai", link);
		assertThat(noiDung.html()).contains("15 / 20 lần", "che-do=dang-dem&amp;q=" + IP_A);

		for (int i = 0; i < 4; i++) {
			dangNhapSai(IP_A);
		}
		assertThat(soCanhBao()).isEqualTo(1);
	}

	// AC-1: lượt được hoàn không cảnh báo, kể cả nhánh 403
	@Test
	void luotDuocHoanKhongCanhBao() throws Exception {
		datDemDangNhap(IP_A, 14);
		goi(AuthApi.loginRequest(this.tk.soDienThoai(), AuthApi.MAT_KHAU_SEED), IP_A).andExpect(status().isOk());
		this.taiKhoan.doiTrangThai(this.tk.maNguoiDung(), "Tạm khóa");
		goi(AuthApi.loginRequest(this.tk.soDienThoai(), AuthApi.MAT_KHAU_SEED), IP_A).andExpect(status().isForbidden());
		assertThat(soCanhBao()).isZero();
	}

	// AC-3: đợt mới sau khi hết cửa sổ và sau khi xóa dòng
	@Test
	void dotMoiThiCanhBaoLai() throws Exception {
		datDemDangNhap(IP_A, 14);
		dangNhapSai(IP_A);
		assertThat(soCanhBao()).isEqualTo(1);

		this.clock.advance(Duration.ofMinutes(15));
		dangNhapSai(IP_A);
		assertThat(this.jdbc.queryForObject("SELECT canh_bao_luc FROM dang_nhap_sai_ip WHERE khoa_ip = ?",
				Timestamp.class, IP_A))
			.isNull();
		datDemDangNhap(IP_A, 14);
		dangNhapSai(IP_A);
		assertThat(soCanhBao()).isEqualTo(2);

		this.jdbc.update("DELETE FROM dang_nhap_sai_ip WHERE khoa_ip = ?", IP_A);
		datDemDangNhap(IP_A, 14);
		dangNhapSai(IP_A);
		assertThat(soCanhBao()).isEqualTo(3);
	}

	// AC-4: lượt đặt chặn không bao giờ gửi
	@Test
	void luotDatChanKhongCanhBao() throws Exception {
		datDemDangNhap(IP_A, 19);
		goi(AuthApi.loginRequest(TaiKhoanApi.soMoi(), SAI), IP_A).andExpect(status().isTooManyRequests());
		goi(AuthApi.loginRequest(TaiKhoanApi.soMoi(), SAI), IP_A).andExpect(status().isTooManyRequests());
		assertThat(soCanhBao()).isZero();
	}

	// AC-2, AC-3: quên mật khẩu có cảnh báo riêng với đăng nhập của cùng IP
	@Test
	void quenMatKhauCanhBaoRiengVoiDangNhap() throws Exception {
		this.jdbc.update("INSERT INTO yeu_cau_dat_lai_ip (khoa_ip, so_yeu_cau, lan_cuoi_luc) VALUES (?, 7, ?)", IP_A,
				Timestamp.from(this.clock.instant()));
		goi(QuenMatKhauThu.yeuCau("khong-co@chungcu.test"), IP_A).andExpect(status().isOk());
		assertThat(this.jdbc.queryForList("SELECT loai FROM canh_bao_ip_da_gui", String.class))
			.containsExactly("QUEN_MAT_KHAU");
		MimeMessage thu = QuenMatKhauThu.choEmail(this.greenMail, soQuanTriHoatDong())[0];
		assertThat(thu.getSubject()).endsWith("sắp bị chặn quên mật khẩu");
		assertThat(QuenMatKhauThu.noiDung(thu).chuThuong()).contains("8 / 10 lần", "09:00 16/11/2026")
			.doesNotContain("khong-co@chungcu.test");

		datDemDangNhap(IP_A, 14);
		dangNhapSai(IP_A);
		assertThat(this.jdbc.queryForList("SELECT loai FROM canh_bao_ip_da_gui ORDER BY ma", String.class))
			.containsExactly("QUEN_MAT_KHAU", "DANG_NHAP");
	}

	// AC-9, AC-10: yêu cầu có kèm cảnh báo trả y hệt yêu cầu không cảnh báo, không thêm
	// nhật ký
	@Test
	void canhBaoKhongDoiPhanHoiQuenMatKhau() throws Exception {
		this.jdbc.update("INSERT INTO yeu_cau_dat_lai_ip (khoa_ip, so_yeu_cau, lan_cuoi_luc) VALUES (?, 6, ?)", IP_A,
				Timestamp.from(this.clock.instant()));
		NhatKyDb nhatKy = new NhatKyDb(this.jdbc);
		String maLog = nhatKy.maLogCuoi();
		Map<String, Object> khong = QuenMatKhauTestBase
			.phanHoi(goi(QuenMatKhauThu.yeuCau("khong-co@chungcu.test"), IP_A).andReturn());
		assertThat(soCanhBao()).isZero();
		Map<String, Object> co = QuenMatKhauTestBase
			.phanHoi(goi(QuenMatKhauThu.yeuCau("khong-co@chungcu.test"), IP_A).andReturn());
		assertThat(soCanhBao()).isEqualTo(1);
		assertThat(co).isEqualTo(khong);
		assertThat(nhatKy.toanBoSau(maLog)).isEmpty();
	}

	// AC-3: hai request song song cùng đạt mức thì đúng một cảnh báo
	@Test
	void songSongCungIpChiMotCanhBao() throws Exception {
		datDemDangNhap(IP_A, 14);
		AuthApi.songSong(this.mockMvc, saiTu(IP_A), saiTu(IP_A));
		assertThat(soCanhBao()).isEqualTo(1);
	}

	// AC-5: 12 IP cùng chạm mức thì đúng 10 cảnh báo, IP bị bỏ được xét lại khi trần
	// trống
	@Test
	void tranMuoiCanhBaoMoiGio(CapturedOutput output) throws Exception {
		List<String> ip = IntStream.range(1, 13).mapToObj((i) -> "198.51.100." + i).toList();
		ip.forEach((khoa) -> datDemDangNhap(khoa, 14));
		AuthApi.songSong(this.mockMvc, ip.stream().map(this::saiTu).toArray(RequestBuilder[]::new));
		assertThat(soCanhBao()).isEqualTo(10);
		assertThat(output.getAll().lines().filter((d) -> d.contains("Bỏ cảnh báo IP sắp bị chặn vì vượt trần")))
			.hasSize(2);

		String biBo = this.jdbc.queryForObject(
				"SELECT khoa_ip FROM dang_nhap_sai_ip WHERE canh_bao_luc IS NULL ORDER BY khoa_ip LIMIT 1",
				String.class);
		this.clock.advance(Duration.ofMinutes(60));
		this.jdbc.update("UPDATE dang_nhap_sai_ip SET so_lan_sai = 15, lan_sai_cuoi_luc = ? WHERE khoa_ip = ?",
				Timestamp.from(this.clock.instant()), biBo);
		dangNhapSai(biBo);
		assertThat(soCanhBao()).isEqualTo(11);
	}

	// AC-8: sự kiện trong transaction bị rollback thì không gửi email
	@Test
	void rollbackKhongGuiEmail() {
		TransactionTemplate transaction = new TransactionTemplate(this.transactionManager);
		transaction.executeWithoutResult((status) -> {
			this.suKien.publishEvent(new CanhBaoIpDaXep(LoaiChanIp.DANG_NHAP, IP_A, 15, 20,
					this.clock.instant().plus(Duration.ofMinutes(15)), List.of("admin@chungcu.test")));
			status.setRollbackOnly();
		});

		assertThat(this.greenMail.getReceivedMessages()).isEmpty();
	}

	// AC-12: dọn dòng cũ hơn 1 ngày, giữ dòng mới
	@Test
	void donDepXoaLichSuCu() throws Exception {
		datDemDangNhap(IP_A, 14);
		dangNhapSai(IP_A);
		this.clock.advance(Duration.ofHours(24));
		this.donDep.chay();
		assertThat(soCanhBao()).isEqualTo(1);
		this.clock.advance(Duration.ofSeconds(1));
		this.donDep.chay();
		assertThat(soCanhBao()).isZero();
	}

	private TaiKhoanThu.TaiKhoan themQuanTri(String trangThai) {
		TaiKhoanThu.TaiKhoan moi = this.taiKhoan.tao(this.passwordEncoder.encode("x"), trangThai);
		this.jdbc.update("INSERT INTO quan_tri_vien (ma_nguoi_dung) VALUES (?)", moi.maNguoiDung());
		this.quanTriThem.add(moi.maNguoiDung());
		return moi;
	}

	private int soQuanTriHoatDong() {
		return this.jdbc.queryForObject("""
				SELECT count(*) FROM quan_tri_vien q
				JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = q.ma_nguoi_dung
				WHERE n.trang_thai_tai_khoan = 'Hoạt động' AND btrim(n.email) <> ''""", Integer.class);
	}

	private void datDemDangNhap(String khoaIp, int soLan) {
		this.jdbc.update("""
				INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai, lan_sai_cuoi_luc) VALUES (?, ?, ?)
				ON CONFLICT (khoa_ip) DO UPDATE
				SET so_lan_sai = excluded.so_lan_sai, lan_sai_cuoi_luc = excluded.lan_sai_cuoi_luc""", khoaIp, soLan,
				Timestamp.from(this.clock.instant()));
	}

	private int soCanhBao() {
		return this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_da_gui", Integer.class);
	}

	private void dangNhapSai(String ip) throws Exception {
		this.mockMvc.perform(saiTu(ip)).andExpect(status().isUnauthorized());
	}

	private MockHttpServletRequestBuilder saiTu(String ip) {
		return tu(AuthApi.loginRequest(TaiKhoanApi.soMoi(), SAI), ip);
	}

	private ResultActions goi(MockHttpServletRequestBuilder request, String ip) throws Exception {
		return this.mockMvc.perform(tu(request, ip));
	}

	private static MockHttpServletRequestBuilder tu(MockHttpServletRequestBuilder builder, String ip) {
		return builder.with((r) -> {
			r.setRemoteAddr(ip);
			return r;
		});
	}

}
