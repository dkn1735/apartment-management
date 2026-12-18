package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.icegreen.greenmail.util.GreenMail;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.service.CanhBaoIpCleanupJob;
import vn.edu.hust.chungcu.auth.service.CanhBaoIpGhi;
import vn.edu.hust.chungcu.auth.service.TomTatCanhBaoIpGhi;
import vn.edu.hust.chungcu.auth.service.TomTatCanhBaoIpJob;
import vn.edu.hust.chungcu.common.config.AsyncConfig;

/**
 * Thư tóm tắt khi cảnh báo IP vượt trần (spec 0037) trên PostgreSQL thật và máy chủ SMTP
 * nhúng. Cron tắt; test gọi {@code tomTat(now)} trực tiếp với {@link MutableClock}.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class, GreenMailTestConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
@ExtendWith(OutputCaptureExtension.class)
class TomTatCanhBaoIpIntegrationTest {

	private static final String IP_X = "203.0.113.7";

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

	@Autowired
	TomTatCanhBaoIpGhi tomTatGhi;

	@Autowired
	TomTatCanhBaoIpJob job;

	@Autowired
	CanhBaoIpGhi canhBaoGhi;

	@Autowired
	CanhBaoIpCleanupJob donDep;

	private TaiKhoanThu taiKhoan;

	@BeforeEach
	void setUp() throws Exception {
		KhoaTamTestSupport.datLai(this.jdbc);
		QuenMatKhauThu.datLai(this.jdbc, this.greenMail, this.emailExecutor);
		this.clock.reset();
		this.taiKhoan = new TaiKhoanThu(this.jdbc);
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_canh_bao_sap_chan = false, nhan_canh_bao_da_chan = false");
	}

	@AfterEach
	void don() {
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		this.quanTriThem.forEach((ma) -> this.jdbc.update("DELETE FROM quan_tri_vien WHERE ma_nguoi_dung = ?", ma));
		this.quanTriThem.clear();
		this.jdbc.update(
				"UPDATE quan_tri_vien SET nhan_canh_bao_sap_chan = true, nhan_canh_bao_da_chan = false, nhan_tom_tat_canh_bao_ip = true");
	}

	// AC-1: IP bị bỏ ở các lượt 15 tới 19 chỉ có một dòng chờ
	@Test
	void ipBiBoNhieuLanChiCoMotDongCho() throws Exception {
		themLichSu("SAP_CHAN", 10, this.clock.instant());
		datDem(14);
		for (int i = 0; i < 5; i++) {
			dangNhapSai().andExpect(status().isUnauthorized());
		}
		assertThat(
				this.jdbc.queryForList("SELECT so_lan_bo FROM canh_bao_ip_bi_bo WHERE muc = 'SAP_CHAN'", Integer.class))
			.containsExactly(5);
	}

	// AC-2: dòng chờ "đã bị chặn" chỉ có khi lúc bị bỏ có người bật công tắc
	@Test
	void daChanBiBoChiGhiKhiCoNguoiBat() throws Exception {
		themLichSu("DA_CHAN", 10, this.clock.instant());
		datDem(19);
		dangNhapSai().andExpect(status().isTooManyRequests());
		assertThat(soDongCho("DA_CHAN")).isZero();

		TaiKhoanThu.TaiKhoan a = themQuanTri(false, true);
		this.jdbc.update("DELETE FROM dang_nhap_sai_ip WHERE khoa_ip = ?", IP_X);
		datDem(19);
		dangNhapSai().andExpect(status().isTooManyRequests());
		assertThat(a).isNotNull();
		assertThat(soDongCho("DA_CHAN")).isEqualTo(1);
	}

	// AC-3: IP được cảnh báo riêng khi trần có chỗ thì dòng chờ của nó bị rút
	@Test
	void canhBaoRiengRutDongCho() throws Exception {
		themLichSu("SAP_CHAN", 10, this.clock.instant().minus(Duration.ofMinutes(59)));
		datDem(14);
		dangNhapSai().andExpect(status().isUnauthorized());
		assertThat(soDongCho("SAP_CHAN")).isEqualTo(1);

		this.clock.advance(Duration.ofMinutes(2));
		dangNhapSai().andExpect(status().isUnauthorized());
		assertThat(soDongCho("SAP_CHAN")).isZero();
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_da_gui WHERE muc = 'SAP_CHAN'",
				Integer.class))
			.isEqualTo(11);
	}

	// AC-4: độ lệch vài mili giây của cron không làm trượt mốc 60 phút
	@Test
	void doLechCronKhongLamTruotMoc() throws Exception {
		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.1", 3, this.clock.instant());
		this.clock.advance(Duration.ofMillis(50));
		this.job.chay();
		assertThat(soTomTat()).isEqualTo(1);

		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.2", 2, this.clock.instant());
		this.clock.advance(Duration.ofMinutes(60).minusMillis(40));
		this.job.chay();
		assertThat(soTomTat()).isEqualTo(2);
	}

	// AC-4: khoảng cách 60 phút, hàng chờ rỗng không tạo dòng
	@Test
	void khoangCachSauMuoiPhut() throws Exception {
		Instant t = this.clock.instant();
		this.tomTatGhi.tomTat(t);
		assertThat(soTomTat()).isZero();

		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.1", 3, t);
		this.tomTatGhi.tomTat(t);
		assertThat(soTomTat()).isEqualTo(1);

		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.2", 2, t.plus(Duration.ofMinutes(5)));
		this.tomTatGhi.tomTat(t.plus(Duration.ofMinutes(15)));
		assertThat(soTomTat()).isEqualTo(1);
		assertThat(soChoMoi()).isEqualTo(1);

		this.tomTatGhi.tomTat(t.plus(Duration.ofMinutes(60)));
		assertThat(soTomTat()).isEqualTo(2);
		assertThat(soChoMoi()).isZero();
		assertThat(this.jdbc.queryForList("SELECT so_ip_sap_chan FROM tom_tat_canh_bao_ip ORDER BY gui_luc",
				Integer.class))
			.containsExactly(1, 1);

		this.tomTatGhi.tomTat(t.plus(Duration.ofMinutes(180)));
		assertThat(soTomTat()).isEqualTo(2);
	}

	// AC-5, AC-6, AC-7, AC-8: ba Quản trị viên theo công tắc, hơn 5 IP
	@Test
	void moiNguoiNhanDungPhanTheoCongTac() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri(true, false);
		TaiKhoanThu.TaiKhoan b = themQuanTri(false, true);
		TaiKhoanThu.TaiKhoan c = themQuanTri(true, true);
		Instant cuoi = this.clock.instant();
		for (int i = 1; i <= 8; i++) {
			themDongCho("SAP_CHAN", (i % 2 == 1) ? "DANG_NHAP" : "QUEN_MAT_KHAU", "198.51.100." + i, i,
					cuoi.minus(Duration.ofMinutes(10)), cuoi);
		}
		themDongCho("DA_CHAN", "DANG_NHAP", "192.0.2.9", 4, cuoi);

		this.tomTatGhi.tomTat(cuoi);

		Map<String, QuenMatKhauThu.NoiDung> thu = thuTheoNguoiNhan(3);
		assertThat(thu.keySet()).containsExactlyInAnyOrder(a.email(), b.email(), c.email());
		String chuA = thu.get(a.email()).chuThuong();
		assertThat(chuA)
			.contains("IP sắp bị chặn chưa được báo", "Đăng nhập sai: 4 IP", "Quên mật khẩu: 4 IP",
					"Tổng số lần cảnh báo bị bỏ: 36", "Từ 07:50 16/11/2026 tới 08:00 16/11/2026",
					"• 198.51.100.8 (Quên mật khẩu, bị bỏ 8 lần)", "• 198.51.100.4 (Quên mật khẩu, bị bỏ 4 lần)",
					"... và 3 IP khác", "http://localhost:3000/chan-ip?che-do=dang-dem",
					"Bạn nhận thư này vì đang bật thư tóm tắt khi cảnh báo vượt trần và cảnh báo IP sắp bị chặn.")
			.doesNotContain("IP đã bị chặn chưa được báo", "198.51.100.3 (", "192.0.2.9")
			.doesNotContain(a.email(), b.email());
		assertThat(thu.get(a.email()).html()).contains("<h3>IP sắp bị chặn chưa được báo</h3>", "<ul>", "<li>");
		String chuB = thu.get(b.email()).chuThuong();
		assertThat(chuB)
			.contains("IP đã bị chặn chưa được báo", "• 192.0.2.9 (Đăng nhập sai, bị bỏ 4 lần)", "Lúc 08:00 16/11/2026",
					"Bạn nhận thư này vì đang bật thư tóm tắt khi cảnh báo vượt trần và cảnh báo IP đã bị chặn.")
			.doesNotContain("IP sắp bị chặn chưa được báo", "che-do=dang-dem");
		String chuC = thu.get(c.email()).chuThuong();
		assertThat(chuC.indexOf("IP sắp bị chặn chưa được báo"))
			.isLessThan(chuC.indexOf("IP đã bị chặn chưa được báo"));
		assertThat(chuC).contains("khi cảnh báo vượt trần, cảnh báo IP sắp bị chặn và cảnh báo IP đã bị chặn.")
			.doesNotContain("\n\n\n");
		assertThat(this.jdbc.queryForMap("""
				SELECT so_ip_sap_chan, so_ip_da_chan, so_nguoi_nhan FROM tom_tat_canh_bao_ip"""))
			.containsEntry("so_ip_sap_chan", 8)
			.containsEntry("so_ip_da_chan", 1)
			.containsEntry("so_nguoi_nhan", 3);
		assertThat(this.greenMail.getReceivedMessages()[0].getSubject())
			.startsWith("Cảnh báo: đang bị dò từ nhiều IP (");
		assertThat(thu.values()).hasSize(3);
	}

	// AC-6: chỉ có dòng SAP_CHAN thì người chỉ bật "đã bị chặn" không nhận thư
	@Test
	void nguoiKhongCoPhanThiKhongNhanThu() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri(true, false);
		themQuanTri(false, true);
		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.1", 2, this.clock.instant());

		this.tomTatGhi.tomTat(this.clock.instant());

		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, 1);
		assertThat(thu).hasSize(1);
		assertThat(thu[0].getRecipients(Message.RecipientType.TO)[0].toString()).isEqualTo(a.email());
		assertThat(this.jdbc.queryForObject("SELECT so_nguoi_nhan FROM tom_tat_canh_bao_ip", Integer.class))
			.isEqualTo(1);
	}

	// Spec 0040, AC-2: người tắt công tắc tóm tắt không nhận thư tóm tắt, dòng chờ vẫn
	// được gán
	@Test
	void nguoiTatCongTacTomTatKhongNhanThu() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri(true, false);
		TaiKhoanThu.TaiKhoan b = themQuanTri(true, true);
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_tom_tat_canh_bao_ip = false WHERE ma_nguoi_dung = ?",
				a.maNguoiDung());
		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.1", 2, this.clock.instant());

		this.tomTatGhi.tomTat(this.clock.instant());

		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, 1);
		assertThat(thu).hasSize(1);
		assertThat(thu[0].getRecipients(Message.RecipientType.TO)[0].toString()).isEqualTo(b.email());
		assertThat(soChoMoi()).isZero();
		assertThat(this.jdbc.queryForObject("SELECT so_nguoi_nhan FROM tom_tat_canh_bao_ip", Integer.class))
			.isEqualTo(1);
	}

	// Spec 0040, AC-2: mọi người tắt công tắc tóm tắt thì như không có người nhận
	@Test
	void moiNguoiTatCongTacTomTatThiKhongCoThu(CapturedOutput output) throws Exception {
		themQuanTri(true, true);
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_tom_tat_canh_bao_ip = false");
		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.1", 2, this.clock.instant());

		this.tomTatGhi.tomTat(this.clock.instant());

		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(this.greenMail.getReceivedMessages()).isEmpty();
		assertThat(soChoMoi()).isZero();
		assertThat(this.jdbc.queryForObject("SELECT so_nguoi_nhan FROM tom_tat_canh_bao_ip", Integer.class)).isZero();
		assertThat(output.getAll()).contains("Tóm tắt cảnh báo IP không có người nhận: muc=SAP_CHAN, soIp=1");
	}

	// Spec 0040, AC-3: tắt công tắc tóm tắt không làm mất thư từng IP
	@Test
	void tatCongTacTomTatVanNhanThuTungIp() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri(true, false);
		TaiKhoanThu.TaiKhoan b = themQuanTri(true, true);
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_tom_tat_canh_bao_ip = false WHERE ma_nguoi_dung = ?",
				a.maNguoiDung());
		themLichSu("SAP_CHAN", 9, this.clock.instant());
		datDem(14);

		// Lượt này vẫn trong trần (thư thứ 10): cả A và B nhận thư từng IP
		dangNhapSai().andExpect(status().isUnauthorized());
		MimeMessage[] thuRieng = QuenMatKhauThu.choEmail(this.greenMail, 2);
		assertThat(thuRieng).extracting((m) -> m.getRecipients(Message.RecipientType.TO)[0].toString())
			.containsExactlyInAnyOrder(a.email(), b.email());
		this.greenMail.purgeEmailFromAllMailboxes();

		// IP kế tiếp vượt trần -> gom tóm tắt: chỉ B nhận thư tóm tắt
		this.jdbc.update("DELETE FROM dang_nhap_sai_ip WHERE khoa_ip = ?", IP_X);
		datDem(14);
		dangNhapSai().andExpect(status().isUnauthorized());
		this.tomTatGhi.tomTat(this.clock.instant());
		MimeMessage[] thuTomTat = QuenMatKhauThu.choEmail(this.greenMail, 1);
		assertThat(thuTomTat[0].getRecipients(Message.RecipientType.TO)[0].toString()).isEqualTo(b.email());
	}

	// Spec 0040, AC-2, AC-4: soNguoiKhacNhanTomTat + (toiLaNguoiNhanTomTat ? 1 : 0) khớp
	// số thư tóm tắt thật sự gửi
	@Test
	void soDemNguoiNhanTomTatKhopVoiSoThuGui(
			@Autowired org.springframework.beans.factory.ObjectProvider<vn.edu.hust.chungcu.auth.service.TuyChonCanhBaoIpService> serviceProvider)
			throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri(true, false);
		themQuanTri(false, true);
		TaiKhoanThu.TaiKhoan c = themQuanTri(true, true);
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_tom_tat_canh_bao_ip = false WHERE ma_nguoi_dung = ?",
				c.maNguoiDung());
		// Khác: có 1 admin bật tóm tắt nhưng tắt cả 2 mức (không được đếm)
		themQuanTri(false, false);

		var xemA = serviceProvider.getObject().xem(a.maNguoiDung());
		long tongTheoApi = xemA.soNguoiKhacNhanTomTat() + (xemA.toiLaNguoiNhanTomTat() ? 1 : 0);

		Instant cuoi = this.clock.instant();
		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.1", 2, cuoi);
		themDongCho("DA_CHAN", "DANG_NHAP", "192.0.2.9", 1, cuoi);
		this.tomTatGhi.tomTat(cuoi);

		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, (int) tongTheoApi);
		assertThat(thu).hasSize((int) tongTheoApi);
	}

	// AC-6: không ai nhận thì vẫn gán dòng chờ, có WARN, so_nguoi_nhan = 0, không có thư
	@Test
	void khongCoNguoiNhanVanGanDongCho(CapturedOutput output) throws Exception {
		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.1", 2, this.clock.instant());
		themDongCho("DA_CHAN", "DANG_NHAP", "192.0.2.9", 1, this.clock.instant());

		this.tomTatGhi.tomTat(this.clock.instant());

		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(this.greenMail.getReceivedMessages()).isEmpty();
		assertThat(soChoMoi()).isZero();
		assertThat(this.jdbc.queryForObject("SELECT so_nguoi_nhan FROM tom_tat_canh_bao_ip", Integer.class)).isZero();
		assertThat(output.getAll()).contains("Tóm tắt cảnh báo IP không có người nhận: muc=SAP_CHAN, soIp=1",
				"Tóm tắt cảnh báo IP không có người nhận: muc=DA_CHAN, soIp=1");
	}

	// AC-5: tomTat chạy song song với các request đang bị bỏ; không dòng nào được gán mà
	// không được đếm
	@Test
	void songSongKhongMatDongNaoKhoiSoLieu() throws Exception {
		themQuanTri(true, false);
		Instant now = this.clock.instant();
		themLichSu("SAP_CHAN", 10, now);
		try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
			List<Future<?>> viec = new ArrayList<>();
			for (int i = 0; i < 40; i++) {
				String khoa = "198.51.100." + (i % 5 + 1);
				viec.add(pool.submit(() -> this.canhBaoGhi.xepGui(LoaiChanIp.DANG_NHAP, khoa, now)));
				if (i == 20) {
					viec.add(pool.submit(() -> this.tomTatGhi.tomTat(now)));
				}
			}
			for (Future<?> f : viec) {
				f.get();
			}
		}
		assertThat(this.jdbc.queryForObject("SELECT sum(so_lan_bo) FROM canh_bao_ip_bi_bo", Integer.class))
			.isEqualTo(40);
		int daGan = this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_bi_bo WHERE ma_tom_tat IS NOT NULL",
				Integer.class);
		assertThat(this.jdbc.queryForObject("SELECT sum(so_ip_sap_chan) FROM tom_tat_canh_bao_ip", Integer.class))
			.isEqualTo(daGan);
	}

	// AC-11: dọn thư cũ hơn 1 ngày cùng các dòng đã gán, và dòng chờ cũ
	@Test
	void donDepXoaThuVaDongChoCu() throws Exception {
		Instant t = this.clock.instant();
		themDongCho("SAP_CHAN", "DANG_NHAP", "198.51.100.1", 2, t);
		this.tomTatGhi.tomTat(t);
		themDongCho("SAP_CHAN", "QUEN_MAT_KHAU", "198.51.100.2", 1, t);

		this.clock.advance(Duration.ofHours(24));
		this.donDep.chay();
		assertThat(soTomTat()).isEqualTo(1);
		assertThat(soDongCho("SAP_CHAN")).isEqualTo(2);

		this.clock.advance(Duration.ofSeconds(1));
		this.donDep.chay();
		assertThat(soTomTat()).isZero();
		assertThat(soDongCho("SAP_CHAN")).isZero();
	}

	private Map<String, QuenMatKhauThu.NoiDung> thuTheoNguoiNhan(int soThu) throws Exception {
		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, soThu);
		Map<String, QuenMatKhauThu.NoiDung> ketQua = new HashMap<>();
		for (MimeMessage m : thu) {
			ketQua.put(m.getRecipients(Message.RecipientType.TO)[0].toString(), QuenMatKhauThu.noiDung(m));
		}
		return ketQua;
	}

	private TaiKhoanThu.TaiKhoan themQuanTri(boolean sapChan, boolean daChan) {
		TaiKhoanThu.TaiKhoan moi = this.taiKhoan.tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
		this.jdbc.update("""
				INSERT INTO quan_tri_vien (ma_nguoi_dung, nhan_canh_bao_sap_chan, nhan_canh_bao_da_chan)
				VALUES (?, ?, ?)""", moi.maNguoiDung(), sapChan, daChan);
		this.quanTriThem.add(moi.maNguoiDung());
		return moi;
	}

	private void themDongCho(String muc, String loai, String khoaIp, int soLanBo, Instant cuoi) {
		themDongCho(muc, loai, khoaIp, soLanBo, cuoi, cuoi);
	}

	private void themDongCho(String muc, String loai, String khoaIp, int soLanBo, Instant dau, Instant cuoi) {
		this.jdbc.update("""
				INSERT INTO canh_bao_ip_bi_bo (muc, loai, khoa_ip, so_lan_bo, bo_dau_luc, bo_cuoi_luc)
				VALUES (?, ?, ?, ?, ?, ?)""", muc, loai, khoaIp, soLanBo, Timestamp.from(dau), Timestamp.from(cuoi));
	}

	private void themLichSu(String muc, int soDong, Instant guiLuc) {
		for (int i = 0; i < soDong; i++) {
			this.jdbc.update("""
					INSERT INTO canh_bao_ip_da_gui (muc, loai, khoa_ip, gui_luc)
					VALUES (?, 'DANG_NHAP', '192.0.2.200', ?)""", muc, Timestamp.from(guiLuc));
		}
	}

	private void datDem(int soLan) {
		this.jdbc.update("INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai, lan_sai_cuoi_luc) VALUES (?, ?, ?)", IP_X,
				soLan, Timestamp.from(this.clock.instant()));
	}

	private int soDongCho(String muc) {
		return this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_bi_bo WHERE muc = ?", Integer.class, muc);
	}

	private int soChoMoi() {
		return this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_bi_bo WHERE ma_tom_tat IS NULL",
				Integer.class);
	}

	private int soTomTat() {
		return this.jdbc.queryForObject("SELECT count(*) FROM tom_tat_canh_bao_ip", Integer.class);
	}

	private ResultActions dangNhapSai() throws Exception {
		MockHttpServletRequestBuilder request = AuthApi.loginRequest(TaiKhoanApi.soMoi(), "SaiMatKhau1");
		return this.mockMvc.perform(request.with((r) -> {
			r.setRemoteAddr(IP_X);
			return r;
		}));
	}

}
