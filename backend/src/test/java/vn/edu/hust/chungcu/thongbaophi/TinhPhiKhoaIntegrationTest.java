package vn.edu.hust.chungcu.thongbaophi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.thongbaophi.repository.KhoaTinhPhiRepository;

/**
 * Khóa số liệu đã lập phí và khóa advisory chung (spec 0024, AC-11, AC-18, AC-19, AC-20).
 */
class TinhPhiKhoaIntegrationTest extends TinhPhiTestBase {

	@Autowired
	PlatformTransactionManager transactionManager;

	/** Thông báo nháp của kỳ cho căn, dựng bằng SQL; trả mã. */
	private String thongBao(String maCanHo, String ky) {
		return this.jdbc.queryForObject("""
				INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, han_thanh_toan, tinh_luc)
				SELECT ?, (SELECT ma_nv FROM ke_toan LIMIT 1), ?, DATE '2026-12-01', now()
				RETURNING ma_thong_bao_phi""", String.class, maCanHo, ky);
	}

	private void doanDaTinh(String maDongHo, String ky, String nguon, String maThongBao, String maBanGhi,
			String luong) {
		this.jdbc.update("""
				INSERT INTO doan_tinh_phi (ma_dong_ho, ky_tinh_phi, nguon, ma_thong_bao_phi, ma_ban_ghi_chi_so,
				    luong_tieu_thu)
				VALUES (?, ?, ?, ?, ?, CAST(? AS numeric))""", maDongHo, ky, nguon, maThongBao, maBanGhi, luong);
	}

	private org.springframework.test.web.servlet.ResultActions duyet(String maBanGhi, String ketQua) throws Exception {
		Map<String, Object> body = "DUYET".equals(ketQua)
				? Map.of("ketQua", "DUYET", "loaiNgoaiLe", "Chấp nhận số đọc", "ghiChuXacMinh", "Đã kiểm tra")
				: Map.of("ketQua", "TU_CHOI", "ghiChuXacMinh", "Chụp lại số");
		return gui(put("/api/v1/meter-readings/{ma}/verify-exception", maBanGhi), this.bql, body);
	}

	// AC-19
	@Test
	void duyetLamDoiBanGhiDaTinhPhiBiChanVaKhongDoiGi() throws Exception {
		String can = canHo();
		String dh = dongHo(can, "Điện");
		String cho = banGhi(dh, "2026-08", "0", "10", CHO);
		String sau = banGhi(dh, "2026-09", "0", "20", GHI_NHAN);
		String tbp = thongBao(can, "2026-09");
		doanDaTinh(dh, "2026-09", "BAN_GHI", tbp, sau, "20");

		duyet(cho, "DUYET").andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DA_TINH_PHI"))
			.andExpect(jsonPath("$.message").value("Số liệu của đồng hồ này đã được dùng để lập thông báo phí, "
					+ "không thể duyệt làm thay đổi lượng tiêu thụ"));
		assertThat(this.jdbc.queryForObject("SELECT trang_thai_ghi FROM bang_ghi_chi_so WHERE ma_ban_ghi = ?",
				String.class, cho))
			.isEqualTo(CHO);
		assertThat(this.jdbc.queryForObject("SELECT luong_tieu_thu::bigint FROM bang_ghi_chi_so WHERE ma_ban_ghi = ?",
				Long.class, sau))
			.isEqualTo(20L);
		// Từ chối không đổi lượng nào đã tính
		duyet(cho, "TU_CHOI").andExpect(status().isOk());
	}

	// AC-19: dây chuyền không chạm đoạn đã tính thì vẫn duyệt được
	@Test
	void duyetKhongChamDoanDaTinhVanDuocVaDoanNgungDuocBaoVe() throws Exception {
		String can = canHo();
		String dh = dongHo(can, "Điện");
		String cho = banGhi(dh, "2026-08", "0", "10", CHO);
		String sau = banGhi(dh, "2026-09", "0", "20", GHI_NHAN);
		String khac = canHo();
		String dhKhac = dongHo(khac, "Điện");
		banGhi(dhKhac, "2026-09", "0", "5", GHI_NHAN);
		// Đoạn đã tính của đồng hồ khác và của kỳ cũ hơn dây chuyền: không liên quan
		doanDaTinh(dhKhac, "2026-09", "BAN_GHI", thongBao(khac, "2026-09"), this.jdbc
			.queryForObject("SELECT ma_ban_ghi FROM bang_ghi_chi_so WHERE ma_dong_ho = ?", String.class, dhKhac), "5");
		duyet(cho, "DUYET").andExpect(status().isOk());
		assertThat(this.jdbc.queryForObject("SELECT luong_tieu_thu::bigint FROM bang_ghi_chi_so WHERE ma_ban_ghi = ?",
				Long.class, sau))
			.isEqualTo(10L);

		// Đồng hồ đã ngừng, dây chuyền không có bản ghi ghi nhận: mốc đoạn ngừng đổi
		String canNgung = canHo();
		String dhNgung = dongHo(canNgung, "Điện");
		String choNgung = banGhi(dhNgung, "2026-08", "0", "10", CHO);
		ngung(dhNgung, "2026-10-15", "50");
		doanDaTinh(dhNgung, "2026-10", "DOAN_NGUNG", thongBao(canNgung, "2026-10"), null, "50");
		duyet(choNgung, "DUYET").andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("CHISO_DA_TINH_PHI"));
	}

	// AC-20
	@Test
	void ngungVaThayLuiVaoKyDaCoThongBaoNhan422ConKyHienTaiVanDuoc() throws Exception {
		String can = canHo();
		String dh = dongHo(can, "Điện");
		chayKy(KY).andExpect(status().isOk());
		String truocKhi = this.jdbc
			.queryForObject("SELECT trang_thai_dong_ho FROM dong_ho_tieu_thu WHERE ma_dong_ho = ?", String.class, dh);

		gui(post("/api/v1/meters/" + dh + "/stop"), this.bql,
				Map.of("ngayNgung", "2026-10-20", "chiSoCuoi", 5, "lyDo", "Hỏng"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_KY_DA_TINH_PHI"))
			.andExpect(jsonPath("$.errors[0].field").value("ngayNgung"))
			.andExpect(jsonPath("$.message").value("Kỳ 10/2026 của căn này đã lập thông báo phí. Vui lòng chọn ngày "
					+ "ngừng trong tháng hiện tại hoặc một kỳ chưa tính phí."));
		gui(post("/api/v1/meters/" + dh + "/replace"), this.bql,
				Map.of("ngayThay", "2026-10-20", "chiSoCuoi", 5, "lyDo", "Hỏng", "chiSoBanDau", 0))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("CHISO_KY_DA_TINH_PHI"))
			.andExpect(jsonPath("$.errors[0].field").value("ngayThay"));
		assertThat(this.jdbc.queryForObject("SELECT trang_thai_dong_ho FROM dong_ho_tieu_thu WHERE ma_dong_ho = ?",
				String.class, dh))
			.isEqualTo(truocKhi);
		assertThat(
				this.jdbc.queryForObject("SELECT count(*) FROM dong_ho_tieu_thu WHERE ma_can_ho = ?", Long.class, can))
			.isEqualTo(1);

		// Hôm nay (tháng hiện tại) luôn là lối ra
		gui(post("/api/v1/meters/" + dh + "/stop"), this.bql,
				Map.of("ngayNgung", "2026-11-16", "chiSoCuoi", 5, "lyDo", "Hỏng"))
			.andExpect(status().isOk());
	}

	// AC-20: đồng hồ của khu vực dùng chung không bị chặn
	@Test
	void ngungDongHoKhuVucDungChungKhongBiChan() throws Exception {
		String can = canHo();
		dongHo(can, "Điện");
		chayKy(KY).andExpect(status().isOk());
		String khuVuc = this.jdbc.queryForObject("""
				INSERT INTO khu_vuc_dung_chung (ma_toa_nha, ten_khu_vuc, vi_tri)
				VALUES (?, 'Sảnh thử', 'Tầng trệt') RETURNING ma_khu_vuc""", String.class, this.toa);
		try {
			String ma = gui(post("/api/v1/meters"), this.bql,
					Map.of("maKhuVuc", khuVuc, "loaiDongHo", "Điện", "viTriLapDat", "Sảnh", "chiSoBanDau", 0,
							"ngayLapDat", "2026-01-01"))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
			String maDongHo = JSON.readTree(ma).get("data").get("maDongHo").asString();
			gui(post("/api/v1/meters/" + maDongHo + "/stop"), this.bql,
					Map.of("ngayNgung", "2026-10-20", "chiSoCuoi", 5, "lyDo", "Hỏng"))
				.andExpect(status().isOk());
		}
		finally {
			this.jdbc.update("DELETE FROM bang_ghi_chi_so WHERE ma_dong_ho IN (SELECT ma_dong_ho FROM dong_ho_tieu_thu "
					+ "WHERE ma_khu_vuc = ?)", khuVuc);
			this.jdbc.update("DELETE FROM dong_ho_tieu_thu WHERE ma_khu_vuc = ?", khuVuc);
			this.jdbc.update("DELETE FROM khu_vuc_dung_chung WHERE ma_khu_vuc = ?", khuVuc);
		}
	}

	// AC-11, AC-18: xác minh chờ khóa chung khi tính phí đang giữ khóa độc quyền
	@Test
	void xacMinhChoKhoaKhiDangTinhPhi() throws Exception {
		String can = canHo();
		String dh = dongHo(can, "Điện");
		String cho = banGhi(dh, "2026-08", "0", "10", CHO);
		TransactionTemplate giaoDich = new TransactionTemplate(this.transactionManager);
		CountDownLatch daGiu = new CountDownLatch(1);
		CountDownLatch nha = new CountDownLatch(1);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Future<?> giu = pool.submit(() -> giaoDich.executeWithoutResult(status -> {
				this.jdbc.queryForList("SELECT pg_advisory_xact_lock(?)", KhoaTinhPhiRepository.KHOA_TINH_PHI);
				daGiu.countDown();
				try {
					nha.await(20, TimeUnit.SECONDS);
				}
				catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
				}
			}));
			assertThat(daGiu.await(10, TimeUnit.SECONDS)).isTrue();
			Future<Integer> xacMinh = pool.submit(() -> duyet(cho, "TU_CHOI").andReturn().getResponse().getStatus());
			Thread.sleep(1500);
			assertThat(xacMinh.isDone()).isFalse();
			nha.countDown();
			assertThat(xacMinh.get(20, TimeUnit.SECONDS)).isEqualTo(200);
			giu.get(10, TimeUnit.SECONDS);
		}
		finally {
			nha.countDown();
			pool.shutdownNow();
		}
	}

	// AC-11: hai lần chạy song song cùng kỳ đều thành công, không trùng thông báo
	@Test
	void haiLanChaySongSongCungKyKhongTrung() throws Exception {
		String can = canHo();
		String khac = canHo();
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Future<Integer> a = pool.submit(() -> chayKy(KY).andReturn().getResponse().getStatus());
			Future<Integer> b = pool.submit(() -> chayKy(KY).andReturn().getResponse().getStatus());
			assertThat(a.get(60, TimeUnit.SECONDS)).isEqualTo(200);
			assertThat(b.get(60, TimeUnit.SECONDS)).isEqualTo(200);
		}
		finally {
			pool.shutdownNow();
		}
		for (String ma : new String[] { can, khac }) {
			assertThat(
					this.jdbc.queryForObject("SELECT count(*) FROM thong_bao_phi WHERE ma_can_ho = ?", Long.class, ma))
				.isEqualTo(1);
			assertThat(dong(maThongBao(ma))).containsExactly("PHI_QUAN_LY=480000");
		}
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM (SELECT ma_can_ho, ky_tinh_phi FROM thong_bao_phi GROUP BY 1, 2
				HAVING count(*) > 1) x""", Long.class)).isZero();
	}

}
