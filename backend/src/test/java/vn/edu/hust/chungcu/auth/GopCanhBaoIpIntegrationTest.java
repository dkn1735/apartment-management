package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.icegreen.greenmail.util.GreenMail;
import jakarta.mail.internet.MimeMessage;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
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
import org.springframework.test.context.TestPropertySource;
import vn.edu.hust.chungcu.GreenMailTestConfiguration;
import vn.edu.hust.chungcu.MutableClock;
import vn.edu.hust.chungcu.MutableClockConfiguration;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.service.CanhBaoIpCleanupJob;
import vn.edu.hust.chungcu.auth.service.CanhBaoIpGhi;
import vn.edu.hust.chungcu.auth.service.GopCanhBaoIpGhi;

/**
 * Gộp thư cảnh báo IP theo đợt (spec 0041) trên PostgreSQL thật và máy chủ SMTP nhúng. Cờ
 * gộp bật ở đây (mặc định của test là tắt); cron tắt, test gọi {@code dongDot(now)} trực
 * tiếp với {@link MutableClock}.
 */
@Import({ SeedTestcontainersConfiguration.class, MutableClockConfiguration.class, GreenMailTestConfiguration.class })
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({ "dev", "seed", "test" })
@TestPropertySource(properties = "app.security.ip-alert-batch-enabled=true")
@ExtendWith(OutputCaptureExtension.class)
class GopCanhBaoIpIntegrationTest {

	private static final String IP_A = "203.0.113.1";

	private static final String IP_B = "203.0.113.2";

	private static final String IP_C = "203.0.113.3";

	private static final String IP_D = "203.0.113.4";

	private final List<String> quanTriThem = new ArrayList<>();

	@Autowired
	MutableClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	GreenMail greenMail;

	@Autowired
	@Qualifier("emailExecutor")
	ThreadPoolTaskExecutor emailExecutor;

	@Autowired
	CanhBaoIpGhi canhBaoGhi;

	@Autowired
	GopCanhBaoIpGhi gopGhi;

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

	// AC-3, AC-4, AC-7, AC-8, AC-9: thư riêng mở đợt, hai IP sau vào đợt, đóng đợt gửi
	// thư gộp
	@Test
	void thuRiengMoDotHaiIpSauVaoDotVaThuGopGuiKhiDong() throws Exception {
		themQuanTri(true, false);
		Instant t0 = this.clock.instant();
		chamMuc(IP_A);
		QuenMatKhauThu.choEmail(this.greenMail, 1);
		assertThat(soDotMo("SAP_CHAN")).isEqualTo(1);
		assertThat(soThanhVien()).isZero();

		this.clock.advance(Duration.ofMinutes(2));
		chamMuc(IP_B);
		chamMuc(IP_C);
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(this.greenMail.getReceivedMessages()).hasSize(1);
		assertThat(this.jdbc.queryForList("SELECT khoa_ip FROM canh_bao_ip_da_gui WHERE ma_dot IS NOT NULL ORDER BY ma",
				String.class))
			.containsExactly(IP_B, IP_C);
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM canh_bao_ip_da_gui WHERE ma_dot IS NOT NULL AND so_lan = 15 AND moc_luc = ?",
				Integer.class, Timestamp.from(this.clock.instant().plus(Duration.ofMinutes(15)))))
			.isEqualTo(2);

		this.clock.advance(Duration.ofMinutes(3));
		this.gopGhi.dongDot(this.clock.instant());

		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, 2);
		MimeMessage gop = java.util.Arrays.stream(thu).filter((m) -> tieuDe(m).contains("thêm 2 IP")).findFirst().get();
		assertThat(tieuDe(gop)).isEqualTo("Cảnh báo: thêm 2 IP sắp bị chặn");
		String chuThuong = QuenMatKhauThu.noiDung(gop).chuThuong();
		assertThat(chuThuong).contains(IP_B, IP_C, "08:00", "?che-do=dang-dem&q=" + IP_B).doesNotContain(IP_A + " (");
		assertThat(this.jdbc
			.queryForMap("SELECT so_ip, so_nguoi_nhan FROM dot_gop_canh_bao_ip WHERE dong_luc IS NOT NULL"))
			.containsEntry("so_ip", 2)
			.containsEntry("so_nguoi_nhan", 1);
		// AC-7 bước 6: đợt có IP thì nối tiếp ngay, đợt mới trống
		assertThat(soDotMo("SAP_CHAN")).isEqualTo(1);
		assertThat(this.jdbc.queryForObject("SELECT mo_luc FROM dot_gop_canh_bao_ip WHERE dong_luc IS NULL",
				Timestamp.class))
			.isEqualTo(Timestamp.from(t0.plus(Duration.ofMinutes(5))));
	}

	// AC-2, AC-4: 9 thư riêng, A là thư thứ 10 và mở đợt; B thấy trần đầy nên vào hàng
	// chờ
	@Test
	void tranDayThiIpDauTienCuaDotVaoHangCho() throws Exception {
		themQuanTri(true, false);
		themLichSu("SAP_CHAN", 9, this.clock.instant());
		chamMuc(IP_A);
		assertThat(soDotMo("SAP_CHAN")).isEqualTo(1);

		chamMuc(IP_B);
		assertThat(soThanhVien()).isZero();
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_bi_bo WHERE khoa_ip = ?", Integer.class,
				IP_B))
			.isEqualTo(1);
	}

	// AC-2, AC-4: 8 thư riêng, A là thư thứ 9; B chiếm chỗ thứ 10 của đợt, C và D vào đợt
	// dù trần đã đủ
	@Test
	void dotDaChiemChoThiIpSauKhongKiemTran() throws Exception {
		themQuanTri(true, false);
		themLichSu("SAP_CHAN", 8, this.clock.instant());
		chamMuc(IP_A);
		chamMuc(IP_B);
		chamMuc(IP_C);
		chamMuc(IP_D);

		assertThat(soThanhVien()).isEqualTo(3);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_bi_bo", Integer.class)).isZero();
	}

	// AC-4: IP có dòng chờ từ lần bị bỏ thì được rút khi vào đợt
	@Test
	void vaoDotRutKhoiHangCho() throws Exception {
		themQuanTri(true, false);
		chamMuc(IP_A);
		this.jdbc.update("""
				INSERT INTO canh_bao_ip_bi_bo (muc, loai, khoa_ip, so_lan_bo, bo_dau_luc, bo_cuoi_luc)
				VALUES ('SAP_CHAN', 'DANG_NHAP', ?, 1, ?, ?)""", IP_B, Timestamp.from(this.clock.instant()),
				Timestamp.from(this.clock.instant()));
		chamMuc(IP_B);

		assertThat(soThanhVien()).isEqualTo(1);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_bi_bo", Integer.class)).isZero();
	}

	// AC-4: cùng IP chạm mức lần nữa trong đợt đếm thì không có thành viên thứ hai
	@Test
	void motLanMoiDotDem() throws Exception {
		themQuanTri(true, false);
		chamMuc(IP_A);
		chamMuc(IP_B);
		chamMuc(IP_B);

		assertThat(soThanhVien()).isEqualTo(1);
	}

	// AC-7: đợt trống đóng thì không nối; IP kế tiếp lại có thư riêng và mở đợt
	@Test
	void dotTrongDongKhongNoi() throws Exception {
		themQuanTri(true, false);
		chamMuc(IP_A);
		QuenMatKhauThu.choEmail(this.greenMail, 1);
		this.clock.advance(Duration.ofMinutes(5));
		this.gopGhi.dongDot(this.clock.instant());

		assertThat(soDotMo("SAP_CHAN")).isZero();
		assertThat(this.jdbc.queryForMap("SELECT so_ip, so_nguoi_nhan FROM dot_gop_canh_bao_ip"))
			.containsEntry("so_ip", 0)
			.containsEntry("so_nguoi_nhan", 0);

		chamMuc(IP_B);
		QuenMatKhauThu.choEmail(this.greenMail, 2);
		assertThat(soDotMo("SAP_CHAN")).isEqualTo(1);
		assertThat(soThanhVien()).isZero();
	}

	// AC-6: đợt quá hạn mà job chưa chạy thì IP mới đi thư riêng, không mở đợt thứ hai
	@Test
	void dotQuaHanThiIpMoiDiThuRieng() throws Exception {
		themQuanTri(true, false);
		chamMuc(IP_A);
		QuenMatKhauThu.choEmail(this.greenMail, 1);
		this.clock.advance(Duration.ofMinutes(6));
		chamMuc(IP_B);

		QuenMatKhauThu.choEmail(this.greenMail, 2);
		assertThat(soThanhVien()).isZero();
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM dot_gop_canh_bao_ip", Integer.class)).isEqualTo(1);

		this.gopGhi.dongDot(this.clock.instant());
		assertThat(soDotMo("SAP_CHAN")).isZero();
		chamMuc(IP_C);
		assertThat(soDotMo("SAP_CHAN")).isEqualTo(1);
	}

	// AC-5: mức đã chặn; IP bị chặn lại trong cùng đợt vẫn chỉ một thành viên
	@Test
	void daChanVaoDotVaKhongTrungThanhVien() throws Exception {
		themQuanTri(false, true);
		Instant chanDen = this.clock.instant().plus(Duration.ofMinutes(30));
		this.canhBaoGhi.xepGuiDaChan(LoaiChanIp.DANG_NHAP, IP_A, chanDen, this.clock.instant());
		QuenMatKhauThu.choEmail(this.greenMail, 1);
		this.clock.advance(Duration.ofMinutes(1));
		this.canhBaoGhi.xepGuiDaChan(LoaiChanIp.DANG_NHAP, IP_B, chanDen, this.clock.instant());
		this.canhBaoGhi.xepGuiDaChan(LoaiChanIp.DANG_NHAP, IP_B, chanDen, this.clock.instant());

		assertThat(soThanhVien()).isEqualTo(1);
		assertThat(this.jdbc.queryForObject("SELECT so_lan FROM canh_bao_ip_da_gui WHERE ma_dot IS NOT NULL",
				Integer.class))
			.isNull();

		this.clock.advance(Duration.ofMinutes(4));
		this.gopGhi.dongDot(this.clock.instant());
		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, 2);
		assertThat(java.util.Arrays.stream(thu).map(GopCanhBaoIpIntegrationTest::tieuDe))
			.contains("Cảnh báo: thêm 1 IP đã bị chặn");
	}

	// AC-5: không ai bật công tắc "đã bị chặn" thì không ghi gì và không mở đợt
	@Test
	void daChanKhongAiBatThiKhongMoDot() throws Exception {
		this.canhBaoGhi.xepGuiDaChan(LoaiChanIp.DANG_NHAP, IP_A, this.clock.instant().plus(Duration.ofMinutes(30)),
				this.clock.instant());

		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM dot_gop_canh_bao_ip", Integer.class)).isZero();
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_da_gui", Integer.class)).isZero();
	}

	// AC-4, AC-7: không ai bật thì IP vẫn vào đợt, lúc đóng có WARN và so_nguoi_nhan = 0,
	// đợt vẫn chiếm chỗ
	@Test
	void khongAiBatThiVanVaoDotVaCoWarn(CapturedOutput output) throws Exception {
		chamMuc(IP_A);
		chamMuc(IP_B);
		assertThat(soThanhVien()).isEqualTo(1);

		this.clock.advance(Duration.ofMinutes(5));
		this.gopGhi.dongDot(this.clock.instant());

		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(this.greenMail.getReceivedMessages()).isEmpty();
		assertThat(output.getAll()).contains("Thư gộp cảnh báo IP không có người nhận");
		assertThat(this.jdbc.queryForObject("SELECT so_nguoi_nhan FROM dot_gop_canh_bao_ip WHERE so_ip = 1",
				Integer.class))
			.isZero();
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_da_gui WHERE ma_dot IS NOT NULL",
				Integer.class))
			.isEqualTo(1);
	}

	// AC-7: công tắc tóm tắt của spec 0040 tắt không làm mất thư gộp
	@Test
	void congTacTomTatKhongAnhHuongThuGop() throws Exception {
		TaiKhoanThu.TaiKhoan a = themQuanTri(true, false);
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_tom_tat_canh_bao_ip = false WHERE ma_nguoi_dung = ?",
				a.maNguoiDung());
		chamMuc(IP_A);
		chamMuc(IP_B);
		this.clock.advance(Duration.ofMinutes(5));
		this.gopGhi.dongDot(this.clock.instant());

		assertThat(QuenMatKhauThu.choEmail(this.greenMail, 2)).hasSize(2);
	}

	// AC-12: đợt có mo_luc cũ hơn 1 ngày bị dọn, kể cả đợt chưa đóng; đợt mới giữ nguyên
	@Test
	void donDepXoaDotCu() throws Exception {
		themQuanTri(true, false);
		chamMuc(IP_A);
		this.clock.advance(Duration.ofHours(24).plusSeconds(1));
		this.donDep.chay();
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM dot_gop_canh_bao_ip", Integer.class)).isZero();

		datDem(IP_B);
		this.canhBaoGhi.xepGui(LoaiChanIp.DANG_NHAP, IP_B, this.clock.instant());
		this.donDep.chay();
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM dot_gop_canh_bao_ip", Integer.class)).isEqualTo(1);
	}

	// AC-2, AC-13: 10 chỗ đã dùng thì IP mới vào hàng chờ dù có đợt nối tiếp trống; tua
	// qua 60 phút của thư riêng cũ nhất thì IP kế tiếp vào đợt nối tiếp; đợt đã đóng vẫn
	// tính vào trần tới 60 phút sau dong_luc
	@Test
	void tranDayRoiCoChoVaDotDongTinhTheoDongLuc() throws Exception {
		themQuanTri(true, false);
		themLichSu("SAP_CHAN", 8, this.clock.instant());
		this.clock.advance(Duration.ofMinutes(10));
		chamMuc(IP_A); // chỗ thứ 9, mở đợt 1
		chamMuc(IP_B); // chỗ thứ 10 (đợt 1)
		this.clock.advance(Duration.ofMinutes(5));
		this.gopGhi.dongDot(this.clock.instant()); // đóng đợt 1 tại t0+15', mở đợt 2 nối
													// tiếp

		// Trần vẫn đủ 10 (8 thư riêng + 1 thư riêng A + 1 đợt 1) -> C vào hàng chờ
		chamMuc(IP_C);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_bi_bo WHERE khoa_ip = ?", Integer.class,
				IP_C))
			.isEqualTo(1);

		// Tua đồng hồ tới t0 + 60' + 1s: 8 thư riêng cũ nhất hết hạn, còn A (t0+10') và
		// đợt
		// 1 (dong_luc = t0+15')
		this.clock.advance(Duration.ofMinutes(45).plusSeconds(1));
		// Đợt 2 lúc t0+15' đã quá hạn nên đóng trước rồi mở mới khi D chạm mức
		this.gopGhi.dongDot(this.clock.instant());
		chamMuc(IP_D); // D gửi thư riêng mở đợt mới (chỗ thứ 3)
		chamMuc("203.0.113.5"); // vào đợt mới (chỗ thứ 4)
		assertThat(soThanhVien()).isEqualTo(2); // IP_B trong đợt 1 + 203.0.113.5 trong
												// đợt mới

		// Kiểm tra đợt 1 vẫn tính vào trần tại t0 + 74' (59' sau dong_luc = t0+15')
		this.clock.advance(Duration.ofMinutes(14));
		this.gopGhi.dongDot(this.clock.instant());
		chamMuc("203.0.113.6");
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM dot_gop_canh_bao_ip WHERE muc = 'SAP_CHAN' AND dong_luc > ?", Integer.class,
				Timestamp.from(this.clock.instant().minus(Duration.ofMinutes(60)))))
			.isGreaterThanOrEqualTo(2);
	}

	// AC-7: công tắc mức đọc lúc đóng đợt quyết định người nhận
	@Test
	void congTacMucLucDongQuyetDinhNguoiNhan(CapturedOutput output) throws Exception {
		TaiKhoanThu.TaiKhoan adminA = themQuanTri(true, false);
		TaiKhoanThu.TaiKhoan adminB = themQuanTri(true, false);
		chamMuc(IP_A);
		chamMuc(IP_B);
		QuenMatKhauThu.choEmail(this.greenMail, 2); // thư riêng gửi cho cả A và B

		// Admin A tắt cảnh báo giữa đợt
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_canh_bao_sap_chan = false WHERE ma_nguoi_dung = ?",
				adminA.maNguoiDung());
		this.clock.advance(Duration.ofMinutes(5));
		this.gopGhi.dongDot(this.clock.instant());

		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, 3);
		MimeMessage thuGop = java.util.Arrays.stream(thu)
			.filter((m) -> tieuDe(m).contains("thêm 1 IP"))
			.findFirst()
			.get();
		assertThat(thuGop.getAllRecipients()).extracting(Object::toString).containsExactly(adminB.email());
		assertThat(this.jdbc.queryForObject("SELECT so_nguoi_nhan FROM dot_gop_canh_bao_ip WHERE so_ip = 1",
				Integer.class))
			.isEqualTo(1);

		// Tắt nốt Admin B ở đợt nối tiếp
		chamMuc(IP_C);
		this.jdbc.update("UPDATE quan_tri_vien SET nhan_canh_bao_sap_chan = false WHERE ma_nguoi_dung = ?",
				adminB.maNguoiDung());
		this.clock.advance(Duration.ofMinutes(5));
		this.gopGhi.dongDot(this.clock.instant());
		QuenMatKhauThu.choGuiXong(this.emailExecutor);
		assertThat(this.greenMail.getReceivedMessages()).hasSize(3);
		assertThat(output.getAll()).contains("Thư gộp cảnh báo IP không có người nhận");
	}

	// AC-8, AC-9: 23 thành viên qua luồng thật -> 20 dòng đầu + dòng "... và 3 IP khác"
	// có
	// link cả danh sách
	@Test
	void hon20IpQuaLuongThatCatDungThuTuVaCoLinkDanhSach() throws Exception {
		themQuanTri(true, false);
		chamMuc(IP_A);
		for (int i = 1; i <= 23; i++) {
			this.clock.advance(Duration.ofSeconds(1));
			chamMuc("198.51.100." + i);
		}
		this.clock.advance(Duration.ofMinutes(5));
		this.gopGhi.dongDot(this.clock.instant());

		MimeMessage[] thu = QuenMatKhauThu.choEmail(this.greenMail, 2);
		MimeMessage thuGop = java.util.Arrays.stream(thu)
			.filter((m) -> tieuDe(m).contains("thêm 23 IP"))
			.findFirst()
			.get();
		assertThat(tieuDe(thuGop)).isEqualTo("Cảnh báo: thêm 23 IP sắp bị chặn");
		String chuThuong = QuenMatKhauThu.noiDung(thuGop).chuThuong();
		assertThat(chuThuong.lines().filter((dong) -> dong.startsWith("• "))).hasSize(20);
		assertThat(chuThuong).contains("... và 3 IP khác", "/chan-ip?che-do=dang-dem")
			.contains("• 198.51.100.1 (", "• 198.51.100.20 (")
			.doesNotContain("198.51.100.21 (");
	}

	// AC-7, invariants: nhiều request chạm mức song song với dongDot không làm mất thành
	// viên
	@Test
	void dongThoiChamMucVaDongDotKhongMatThanhVien() throws Exception {
		themQuanTri(true, false);
		chamMuc(IP_A);
		QuenMatKhauThu.choEmail(this.greenMail, 1);

		Instant lucDong = this.clock.instant().plus(Duration.ofMinutes(5));
		this.clock.advance(Duration.ofMinutes(4));
		int soIp = 8;
		ExecutorService pool = Executors.newFixedThreadPool(soIp + 1);
		CountDownLatch sanSang = new CountDownLatch(soIp + 1);
		CountDownLatch batDau = new CountDownLatch(1);
		List<Future<?>> tacVu = new ArrayList<>();
		for (int i = 1; i <= soIp; i++) {
			String ip = "198.51.100." + i;
			datDem(ip);
			tacVu.add(pool.submit(() -> {
				sanSang.countDown();
				batDau.await();
				this.canhBaoGhi.xepGui(LoaiChanIp.DANG_NHAP, ip, this.clock.instant());
				return null;
			}));
		}
		tacVu.add(pool.submit(() -> {
			sanSang.countDown();
			batDau.await();
			this.gopGhi.dongDot(lucDong);
			return null;
		}));

		sanSang.await();
		batDau.countDown();
		for (Future<?> f : tacVu) {
			f.get();
		}
		pool.shutdown();
		QuenMatKhauThu.choGuiXong(this.emailExecutor);

		Integer soThanhVienTrongDb = this.jdbc
			.queryForObject("SELECT count(*) FROM canh_bao_ip_da_gui WHERE ma_dot IS NOT NULL", Integer.class);
		Integer tongSoIpDotDaDong = this.jdbc.queryForObject(
				"SELECT coalesce(sum(so_ip), 0) FROM dot_gop_canh_bao_ip WHERE dong_luc IS NOT NULL", Integer.class);
		Integer soThanhVienDotDaDong = this.jdbc.queryForObject(
				"SELECT count(*) FROM canh_bao_ip_da_gui g JOIN dot_gop_canh_bao_ip d ON g.ma_dot = d.ma WHERE d.dong_luc IS NOT NULL",
				Integer.class);
		assertThat(tongSoIpDotDaDong).isEqualTo(soThanhVienDotDaDong);
		assertThat(soThanhVienTrongDb).isLessThanOrEqualTo(soIp);
	}

	private void chamMuc(String ip) {
		datDem(ip);
		this.canhBaoGhi.xepGui(LoaiChanIp.DANG_NHAP, ip, this.clock.instant());
	}

	private void datDem(String ip) {
		this.jdbc.update("""
				INSERT INTO dang_nhap_sai_ip (khoa_ip, so_lan_sai, lan_sai_cuoi_luc) VALUES (?, 15, ?)
				ON CONFLICT (khoa_ip) DO UPDATE SET so_lan_sai = 15, lan_sai_cuoi_luc = EXCLUDED.lan_sai_cuoi_luc""",
				ip, Timestamp.from(this.clock.instant()));
	}

	private TaiKhoanThu.TaiKhoan themQuanTri(boolean sapChan, boolean daChan) {
		TaiKhoanThu.TaiKhoan moi = this.taiKhoan.tao(this.passwordEncoder.encode(AuthApi.MAT_KHAU_SEED));
		this.jdbc.update("""
				INSERT INTO quan_tri_vien (ma_nguoi_dung, nhan_canh_bao_sap_chan, nhan_canh_bao_da_chan)
				VALUES (?, ?, ?)""", moi.maNguoiDung(), sapChan, daChan);
		this.quanTriThem.add(moi.maNguoiDung());
		return moi;
	}

	private void themLichSu(String muc, int soDong, Instant guiLuc) {
		for (int i = 0; i < soDong; i++) {
			this.jdbc.update("""
					INSERT INTO canh_bao_ip_da_gui (muc, loai, khoa_ip, gui_luc)
					VALUES (?, 'DANG_NHAP', '192.0.2.200', ?)""", muc, Timestamp.from(guiLuc));
		}
	}

	private int soDotMo(String muc) {
		return this.jdbc.queryForObject("SELECT count(*) FROM dot_gop_canh_bao_ip WHERE muc = ? AND dong_luc IS NULL",
				Integer.class, muc);
	}

	private int soThanhVien() {
		return this.jdbc.queryForObject("SELECT count(*) FROM canh_bao_ip_da_gui WHERE ma_dot IS NOT NULL",
				Integer.class);
	}

	private static String tieuDe(MimeMessage m) {
		try {
			return m.getSubject();
		}
		catch (jakarta.mail.MessagingException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
