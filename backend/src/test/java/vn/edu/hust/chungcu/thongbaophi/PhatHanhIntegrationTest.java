package vn.edu.hust.chungcu.thongbaophi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.common.email.EmailSender;

/**
 * Phát hành hàng loạt, kiểm tra trước phát hành và gửi lại (spec 0026). Hôm nay của test
 * là 2026-11-16; bản nháp kỳ 2026-10 hạn 2026-12-01 mỗi cái 604.000 đ. Thư đi qua bản giả
 * của {@code EmailSender}.
 */
class PhatHanhIntegrationTest extends TinhPhiTestBase {

	private static final AtomicInteger DEM = new AtomicInteger();

	@MockitoBean
	EmailSender sender;

	private final List<String> cuDanThu = new ArrayList<>();

	@AfterEach
	void donCuDan() throws InterruptedException {
		if (this.cuDanThu.isEmpty()) {
			return;
		}
		// Tác vụ gửi nền phải xong trước khi xóa thư và reset bản giả, để không nhiễu
		// test kế tiếp
		cho(() -> this.jdbc.queryForObject("SELECT count(*) FROM thu_bao_phi WHERE trang_thai = 'Chờ gửi'",
				Long.class) == 0);
		Thread.sleep(100);
		String[] ma = this.cuDanThu.toArray(String[]::new);
		this.jdbc.update("DELETE FROM thu_bao_phi WHERE ma_cu_dan = ANY(?)", (Object) ma);
		this.jdbc.update("DELETE FROM ho_so_cu_tru WHERE ma_cu_dan = ANY(?)", (Object) ma);
		List<String> nguoiDung = this.jdbc.queryForList("SELECT ma_nguoi_dung FROM cu_dan WHERE ma_cu_dan = ANY(?)",
				String.class, (Object) ma);
		this.jdbc.update("DELETE FROM cu_dan WHERE ma_cu_dan = ANY(?)", (Object) ma);
		nguoiDung.forEach(n -> this.jdbc.update("DELETE FROM nguoi_dung_he_thong WHERE ma_nguoi_dung = ?", n));
		this.cuDanThu.clear();
	}

	private String banNhap(String maCanHo, String han) {
		return this.jdbc.queryForObject("""
				INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, han_thanh_toan, tong_tien_phai_thu,
				    du_no_con_lai, tinh_luc)
				SELECT ?, (SELECT ma_nv FROM ke_toan LIMIT 1), ?, CAST(? AS date), 604000, 604000, now()
				RETURNING ma_thong_bao_phi""", String.class, maCanHo, KY, han);
	}

	/**
	 * Cư dân thử có tài khoản ở {@code trangThai}, đang ở hợp lệ tại căn; trả mã cư dân.
	 */
	private String cuDan(String maCanHo, String hoTen, String trangThai) {
		String sdt = String.format("0955%06d", (System.nanoTime() / 1000 + DEM.incrementAndGet()) % 1_000_000);
		String maNguoiDung = this.jdbc.queryForObject("""
				INSERT INTO nguoi_dung_he_thong (ho_ten, so_dien_thoai, email, mat_khau_hash, trang_thai_tai_khoan)
				VALUES (?, ?, ?, '{noop}x', ?) RETURNING ma_nguoi_dung""", String.class, hoTen, sdt,
				"thu" + sdt + "@chungcu.test", trangThai);
		String ma = this.jdbc.queryForObject(
				"INSERT INTO cu_dan (ma_nguoi_dung, so_cccd) VALUES (?, ?) RETURNING ma_cu_dan", String.class,
				maNguoiDung, "055" + sdt.substring(1));
		this.cuDanThu.add(ma);
		this.jdbc.update("""
				INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
				    ngay_bat_dau, trang_thai_ho_so)
				VALUES (?, ?, (SELECT min(ma_nv) FROM nhan_vien_bql), 'Thành viên gia đình', 'Thường trú',
				    DATE '2026-01-01', 'Hợp lệ')""", maCanHo, ma);
		return ma;
	}

	private org.springframework.test.web.servlet.ResultActions phatHanh(String token, Object body) throws Exception {
		return gui(post("/api/v1/billing-notices/publish"), token, body);
	}

	private Map<String, Object> lo() {
		return Map.of("kyTinhPhi", KY, "maToaNha", this.toa);
	}

	private String trangThai(String ma) {
		return this.jdbc.queryForObject("SELECT trang_thai_phat_hanh FROM thong_bao_phi WHERE ma_thong_bao_phi = ?",
				String.class, ma);
	}

	private long demThu(String ma, String trangThai) {
		return this.jdbc.queryForObject(
				"SELECT count(*) FROM thu_bao_phi WHERE ma_thong_bao_phi = ? AND trang_thai = ?", Long.class, ma,
				trangThai);
	}

	private void cho(BooleanSupplier dieuKien) throws InterruptedException {
		long han = System.currentTimeMillis() + 10_000;
		while (!dieuKien.getAsBoolean() && System.currentTimeMillis() < han) {
			Thread.sleep(50);
		}
		assertThat(dieuKien.getAsBoolean()).as("điều kiện chờ").isTrue();
	}

	private long soNhatKy(String loai) {
		return this.jdbc.queryForObject("SELECT count(*) FROM nhat_ky_he_thong WHERE loai_thao_tac = ?", Long.class,
				loai);
	}

	// AC-1, AC-4, AC-5, AC-6, AC-8, AC-11, AC-12, AC-14
	@Test
	void phatHanhChuyenTrangThaiXepThuVaGuiEmail() throws Exception {
		String c1 = canHo();
		String c2 = canHo();
		String c3 = canHo();
		String m1 = banNhap(c1, "2026-12-01");
		String m2 = banNhap(c2, "2026-12-01");
		String m3 = banNhap(c3, "2026-12-01");
		cuDan(c1, "An <b>Nguyễn</b>", "Hoạt động");
		cuDan(c1, "Bình Trần", "Hoạt động");
		cuDan(c2, "Chi Lê", "Tạm khóa");
		long nhatKyTruoc = soNhatKy("THONGBAOPHI_PHAT_HANH");

		JsonNode kq = data(phatHanh(this.keToan, lo()).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Phát hành thông báo phí hàng loạt thành công")));

		assertThat(kq.get("soPhatHanh").asInt()).isEqualTo(3);
		assertThat(kq.get("soKhongNguoiNhan").asInt()).isEqualTo(2);
		assertThat(kq.get("soThuChoGui").asInt()).isEqualTo(2);
		assertThat(kq.get("tongTienPhaiThu").decimalValue()).isEqualByComparingTo("1812000");
		assertThat(kq.get("phatHanhLuc").asString()).isNotBlank();
		assertThat(trangThai(m1)).isEqualTo("Đã phát hành");
		assertThat(trangThai(m2)).isEqualTo("Gửi thông báo thất bại");
		assertThat(trangThai(m3)).isEqualTo("Gửi thông báo thất bại");
		Map<String, Object> dong = this.jdbc.queryForMap(
				"SELECT ngay_phat_hanh::text AS ngay, ma_ke_toan_phat_hanh, phat_hanh_luc, tong_tien_phai_thu::bigint "
						+ "AS tong FROM thong_bao_phi WHERE ma_thong_bao_phi = ?",
				m1);
		assertThat(dong.get("ngay")).isEqualTo("2026-11-16");
		assertThat(dong.get("ma_ke_toan_phat_hanh")).isNotNull();
		assertThat(dong.get("tong")).isEqualTo(604000L);
		assertThat(soNhatKy("THONGBAOPHI_PHAT_HANH") - nhatKyTruoc).isEqualTo(1);

		ArgumentCaptor<EmailGui> email = ArgumentCaptor.forClass(EmailGui.class);
		verify(this.sender, timeout(10_000).times(2)).gui(email.capture());
		cho(() -> demThu(m1, "Đã gửi") == 2);
		assertThat(trangThai(m1)).isEqualTo("Đã phát hành");
		EmailGui dau = email.getAllValues().get(0);
		assertThat(dau.tieuDe()).isEqualTo("Thông báo phí kỳ 10/2026 căn hộ " + c1);
		assertThat(dau.chuThuong()).contains("604.000 đ", "01/12/2026", "http://localhost:3000/phi-cua-toi/" + m1);
		assertThat(dau.html()).doesNotContain("<b>Nguyễn</b>").contains("&lt;b&gt;Nguyễn&lt;/b&gt;");
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM thu_bao_phi WHERE ma_thong_bao_phi IN (?, ?)",
				Long.class, m2, m3))
			.isZero();
	}

	// AC-7
	@Test
	void phatHanhLanHaiKhongLamGiVaKhongGuiThemThu() throws Exception {
		String can = canHo();
		banNhap(can, "2026-12-01");
		cuDan(can, "An", "Hoạt động");
		phatHanh(this.keToan, lo()).andExpect(status().isOk());
		verify(this.sender, timeout(10_000).times(1)).gui(any());
		long nhatKy = soNhatKy("THONGBAOPHI_PHAT_HANH");

		JsonNode kq = data(phatHanh(this.keToan, lo()).andExpect(status().isOk()));

		assertThat(kq.get("soPhatHanh").asInt()).isZero();
		assertThat(kq.get("soThuChoGui").asInt()).isZero();
		assertThat(kq.get("phatHanhLuc").isNull()).isTrue();
		assertThat(soNhatKy("THONGBAOPHI_PHAT_HANH")).isEqualTo(nhatKy);
		Thread.sleep(300);
		verify(this.sender, times(1)).gui(any());
	}

	// AC-3
	@Test
	void banNhapQuaHanCanHanMoiVaHanMoiGhiChoCaLo() throws Exception {
		String c1 = canHo();
		String c2 = canHo();
		String m1 = banNhap(c1, "2026-11-16");
		String m2 = banNhap(c2, "2026-12-01");
		cuDan(c1, "An", "Hoạt động");
		cuDan(c2, "Bình", "Hoạt động");

		phatHanh(this.keToan, lo()).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THONGBAOPHI_HAN_DA_QUA"))
			.andExpect(jsonPath("$.message").value("Có 1 thông báo đã quá hạn thanh toán (sớm nhất 16/11/2026). "
					+ "Vui lòng chọn hạn thanh toán mới cho cả lô."));
		assertThat(trangThai(m1)).isEqualTo("Bản nháp");

		phatHanh(this.keToan, Map.of("kyTinhPhi", KY, "maToaNha", this.toa, "hanThanhToan", "2026-12-20"))
			.andExpect(status().isOk());
		assertThat(this.jdbc.queryForList(
				"SELECT han_thanh_toan::text FROM thong_bao_phi WHERE ma_thong_bao_phi IN (?, ?)", String.class, m1,
				m2))
			.containsOnly("2026-12-20");
	}

	// AC-1
	@Test
	void kiemTraDauVaoVaQuyen() throws Exception {
		phatHanh(this.bql, lo()).andExpect(status().isForbidden());
		phatHanh(this.keToan, Map.of("maToaNha", this.toa)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
		phatHanh(this.keToan, Map.of("kyTinhPhi", KY, "hanThanhToan", "2026-11-16")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Hạn thanh toán phải sau hôm nay"));
		xem(this.bql, "/api/v1/billing-notices/publish/check?kyTinhPhi=" + KY).andExpect(status().isForbidden());
		gui(post("/api/v1/billing-notices/resend"), this.bql, lo()).andExpect(status().isForbidden());
		gui(post("/api/v1/billing-notices/TBP00000001/resend"), this.bql, Map.of()).andExpect(status().isForbidden());
	}

	// AC-10
	@Test
	void kiemTraTruocPhatHanhDemDungKhongGhiGi() throws Exception {
		String c1 = canHo();
		String c2 = canHo();
		banNhap(c1, "2026-11-10");
		String m2 = banNhap(c2, "2026-12-01");
		cuDan(c1, "An", "Hoạt động");
		cuDan(c1, "Bình", "Hoạt động");

		JsonNode kq = data(
				xem(this.keToan, "/api/v1/billing-notices/publish/check?kyTinhPhi=" + KY + "&maToaNha=" + this.toa)
					.andExpect(status().isOk()));

		assertThat(kq.get("soBanNhap").asInt()).isEqualTo(2);
		assertThat(kq.get("tongTienPhaiThu").decimalValue()).isEqualByComparingTo("1208000");
		assertThat(kq.get("soHanDaQua").asInt()).isEqualTo(1);
		assertThat(kq.get("hanSomNhat").asString()).isEqualTo("2026-11-10");
		assertThat(kq.get("soKhongNguoiNhan").asInt()).isEqualTo(1);
		assertThat(kq.get("soNguoiNhan").asInt()).isEqualTo(2);
		assertThat(kq.get("soDaPhatHanh").asInt()).isZero();
		assertThat(kq.get("guiThu").get("soChoGui").asInt()).isZero();
		assertThat(trangThai(m2)).isEqualTo("Bản nháp");
		xem(this.keToan, "/api/v1/billing-notices/publish/check").andExpect(status().isBadRequest());
	}

	// AC-12, AC-13, AC-15
	@Test
	void guiThatBaiRoiGuiLaiTheoLoThanhCong() throws Exception {
		String can = canHo();
		String ma = banNhap(can, "2026-12-01");
		cuDan(can, "An", "Hoạt động");
		doThrow(new MailSendException("550 không có hộp thư an@chungcu.test")).when(this.sender).gui(any());

		phatHanh(this.keToan, lo()).andExpect(status().isOk());
		cho(() -> "Gửi thông báo thất bại".equals(trangThai(ma)) && demThu(ma, "Thất bại") == 1);
		assertThat(this.jdbc.queryForObject("SELECT loi FROM thu_bao_phi WHERE ma_thong_bao_phi = ?", String.class, ma))
			.isEqualTo(MailSendException.class.getName());
		assertThat(this.jdbc.queryForObject(
				"SELECT tong_tien_phai_thu::bigint FROM thong_bao_phi WHERE ma_thong_bao_phi = ?", Long.class, ma))
			.isEqualTo(604000L);
		JsonNode kiemTra = data(
				xem(this.keToan, "/api/v1/billing-notices/publish/check?kyTinhPhi=" + KY + "&maToaNha=" + this.toa));
		assertThat(kiemTra.get("soGuiThatBai").asInt()).isEqualTo(1);
		assertThat(kiemTra.get("soGuiLaiDuoc").asInt()).isEqualTo(1);

		reset(this.sender);
		doNothing().when(this.sender).gui(any());
		JsonNode kq = data(gui(post("/api/v1/billing-notices/resend"), this.keToan, lo()).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Gửi lại thông báo phí thành công")));

		assertThat(kq.get("soGuiLai").asInt()).isEqualTo(1);
		assertThat(kq.get("soThuChoGui").asInt()).isEqualTo(1);
		cho(() -> "Đã phát hành".equals(trangThai(ma)));
		assertThat(this.jdbc.queryForList(
				"SELECT lan_gui || ':' || trang_thai FROM thu_bao_phi " + "WHERE ma_thong_bao_phi = ? ORDER BY lan_gui",
				String.class, ma))
			.containsExactly("1:Thất bại", "2:Đã gửi");
		assertThat(soNhatKy("THONGBAOPHI_GUI_LAI")).isGreaterThanOrEqualTo(1);
	}

	// AC-15
	@Test
	void guiLaiTheoLoKhongTaoThuHoacNhatKyKhiKhongCoNguoiNhan() throws Exception {
		String can = canHo();
		String ma = banNhap(can, "2026-12-01");
		phatHanh(this.keToan, lo()).andExpect(status().isOk());
		cho(() -> "Gửi thông báo thất bại".equals(trangThai(ma)));
		long nhatKy = soNhatKy("THONGBAOPHI_GUI_LAI");

		JsonNode kq = data(gui(post("/api/v1/billing-notices/resend"), this.keToan, lo()).andExpect(status().isOk()));

		assertThat(kq.get("soGuiLai").asInt()).isZero();
		assertThat(kq.get("soKhongNguoiNhan").asInt()).isEqualTo(1);
		assertThat(kq.get("soThuChoGui").asInt()).isZero();
		assertThat(
				this.jdbc.queryForObject("SELECT count(*) FROM thu_bao_phi WHERE ma_thong_bao_phi = ?", Long.class, ma))
			.isZero();
		assertThat(soNhatKy("THONGBAOPHI_GUI_LAI")).isEqualTo(nhatKy);
	}

	// AC-16
	@Test
	void guiLaiMotThongBaoTheoThuTuKiem() throws Exception {
		String can = canHo();
		String ma = banNhap(can, "2026-12-01");
		String duongDan = "/api/v1/billing-notices/" + ma + "/resend";

		gui(post(duongDan), this.keToan, Map.of()).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THONGBAOPHI_CHUA_PHAT_HANH"));
		gui(post("/api/v1/billing-notices/KHONGCO/resend"), this.keToan, Map.of()).andExpect(status().isNotFound());

		phatHanh(this.keToan, lo()).andExpect(status().isOk());
		assertThat(trangThai(ma)).isEqualTo("Gửi thông báo thất bại");
		gui(post(duongDan), this.keToan, Map.of()).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THONGBAOPHI_KHONG_NGUOI_NHAN"));

		cuDan(can, "An", "Hoạt động");
		this.jdbc.update("""
				INSERT INTO thu_bao_phi (ma_thong_bao_phi, ma_cu_dan, lan_gui, trang_thai, tao_luc)
				VALUES (?, ?, 1, 'Chờ gửi', now())""", ma, this.cuDanThu.get(0));
		gui(post(duongDan), this.keToan, Map.of()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("THONGBAOPHI_DANG_GUI"));
		this.jdbc.update("UPDATE thu_bao_phi SET trang_thai = 'Thất bại', xu_ly_luc = now(), loi = 'X' "
				+ "WHERE ma_thong_bao_phi = ?", ma);

		JsonNode kq = data(gui(post(duongDan), this.keToan, Map.of()).andExpect(status().isOk()));
		assertThat(kq.get("lanGui").asInt()).isEqualTo(2);
		assertThat(kq.get("soThuChoGui").asInt()).isEqualTo(1);
		cho(() -> "Đã phát hành".equals(trangThai(ma)));
	}

	// AC-17
	@Test
	void chiTietCoNguoiPhatHanhVaThuDaGuiChiNhanVienThay() throws Exception {
		String can = canHo();
		String ma = banNhap(can, "2026-12-01");
		cuDan(can, "An", "Hoạt động");
		phatHanh(this.keToan, lo()).andExpect(status().isOk());
		cho(() -> demThu(ma, "Đã gửi") == 1);

		JsonNode chiTiet = data(xem(this.keToan, "/api/v1/billing-notices/" + ma).andExpect(status().isOk()));

		assertThat(chiTiet.get("phatHanhLuc").asString()).isNotBlank();
		assertThat(chiTiet.get("hoTenKeToanPhatHanh").asString()).isNotBlank();
		assertThat(chiTiet.get("guiThu")).hasSize(1);
		assertThat(chiTiet.get("guiThu").get(0).get("trangThai").asString()).isEqualTo("Đã gửi");
		assertThat(chiTiet.get("guiThu").get(0).get("hoTenCuDan").asString()).isEqualTo("An");
		assertThat(chiTiet.get("guiThu").get(0).has("email")).isFalse();
	}

	// AC-1, AC-16, AC-17: cư dân bị chặn ở cả bốn endpoint và không thấy guiThu
	@Test
	void cuDanBiChanVaChiTietKhongCoGuiThu() throws Exception {
		String cuDan = new vn.edu.hust.chungcu.auth.AuthApi(this.mockMvc).accessToken("0900000006");
		phatHanh(cuDan, lo()).andExpect(status().isForbidden());
		xem(cuDan, "/api/v1/billing-notices/publish/check?kyTinhPhi=" + KY).andExpect(status().isForbidden());
		gui(post("/api/v1/billing-notices/resend"), cuDan, lo()).andExpect(status().isForbidden());
		gui(post("/api/v1/billing-notices/TBP00000001/resend"), cuDan, Map.of()).andExpect(status().isForbidden());
		gui(post("/api/v1/billing-notices/TBP99999999/resend"), this.keToan, Map.of()).andExpect(status().isNotFound());

		String ma = this.jdbc.queryForObject(
				"SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE ma_can_ho = 'A-0101' AND ky_tinh_phi = '2026-04'",
				String.class);
		JsonNode chiTiet = data(
				xem(cuDan, "/api/v1/billing-notices/" + ma + "?cuaToi=true").andExpect(status().isOk()));
		assertThat(chiTiet.get("guiThu")).isEmpty();
		assertThat(chiTiet.get("hoTenKeToanPhatHanh").isNull()).isTrue();
		assertThat(chiTiet.get("phatHanhLuc").asString()).isNotBlank();
	}

	// AC-4, AC-7: hai request cùng lúc phát hành đúng một lần, không thư trùng
	@Test
	void haiPhatHanhCungLucChiPhatHanhMotLan() throws Exception {
		for (int i = 0; i < 4; i++) {
			String can = canHo();
			banNhap(can, "2026-12-01");
			cuDan(can, "Cư dân " + i, "Hoạt động");
		}
		java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
		java.util.concurrent.CountDownLatch xuatPhat = new java.util.concurrent.CountDownLatch(1);
		List<java.util.concurrent.Future<Integer>> viec = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			viec.add(pool.submit(() -> {
				xuatPhat.await();
				return data(phatHanh(this.keToan, lo()).andExpect(status().isOk())).get("soPhatHanh").asInt();
			}));
		}
		xuatPhat.countDown();
		int tong = 0;
		for (java.util.concurrent.Future<Integer> f : viec) {
			tong += f.get(30, java.util.concurrent.TimeUnit.SECONDS);
		}
		pool.shutdown();

		assertThat(tong).isEqualTo(4);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM thu_bao_phi", Long.class)).isEqualTo(4);
		verify(this.sender, timeout(10_000).times(4)).gui(any());
	}

	// AC-13: gửi lại một thông báo đã phát hành mà thư mới thất bại thì thông báo vẫn đã
	// phát hành
	@Test
	void guiLaiThatBaiKhongKeoThongBaoDaPhatHanhVeThatBai() throws Exception {
		String can = canHo();
		String ma = banNhap(can, "2026-12-01");
		cuDan(can, "An", "Hoạt động");
		phatHanh(this.keToan, lo()).andExpect(status().isOk());
		cho(() -> demThu(ma, "Đã gửi") == 1);
		doThrow(new MailSendException("lỗi")).when(this.sender).gui(any());

		gui(post("/api/v1/billing-notices/" + ma + "/resend"), this.keToan, Map.of()).andExpect(status().isOk());

		cho(() -> demThu(ma, "Thất bại") == 1);
		Thread.sleep(200);
		assertThat(trangThai(ma)).isEqualTo("Đã phát hành");
	}

}
