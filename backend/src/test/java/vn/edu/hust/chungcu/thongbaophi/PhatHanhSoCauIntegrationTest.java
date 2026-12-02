package vn.edu.hust.chungcu.thongbaophi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.thongbaophi.service.PhatHanhService;

/**
 * Số câu SQL của một lần phát hành không tăng theo số căn, và hàng đợi
 * {@code emailExecutor} đầy không làm mất thư (spec 0026, AC-9, AC-11).
 * {@code emailExecutor} được thay bằng bản giả không chạy gì nên số câu chỉ gồm phần của
 * request.
 */
class PhatHanhSoCauIntegrationTest extends TinhPhiTestBase {

	private static final String TIEN_TO_SDT = "0966";

	@MockitoBean(name = "emailExecutor")
	ThreadPoolTaskExecutor emailExecutor;

	@MockitoSpyBean
	JdbcClient jdbcClient;

	@Autowired
	PhatHanhService phatHanh;

	@AfterEach
	void donCuDanThu() {
		this.jdbc.update("DELETE FROM thu_bao_phi");
		this.jdbc.update("DELETE FROM ho_so_cu_tru WHERE ma_cu_dan IN (SELECT c.ma_cu_dan FROM cu_dan c "
				+ "JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung WHERE n.so_dien_thoai LIKE '"
				+ TIEN_TO_SDT + "%')");
		this.jdbc.update("DELETE FROM cu_dan WHERE ma_nguoi_dung IN (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong "
				+ "WHERE so_dien_thoai LIKE '" + TIEN_TO_SDT + "%')");
		this.jdbc.update("DELETE FROM nguoi_dung_he_thong WHERE so_dien_thoai LIKE '" + TIEN_TO_SDT + "%'");
	}

	/** Mỗi căn của tòa thử một bản nháp và một cư dân hợp lệ đang ở. */
	private void banNhapVaCuDanChoMoiCan() {
		this.jdbc.update("""
				INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, han_thanh_toan, tong_tien_phai_thu,
				    du_no_con_lai, tinh_luc)
				SELECT ma_can_ho, (SELECT ma_nv FROM ke_toan LIMIT 1), ?, DATE '2026-12-01', 604000, 604000, now()
				FROM can_ho WHERE ma_tang LIKE ?""", KY, this.toa + "-%");
		this.jdbc.update("""
				INSERT INTO nguoi_dung_he_thong (ho_ten, so_dien_thoai, email, mat_khau_hash, trang_thai_tai_khoan)
				SELECT 'Cư dân ' || c.ma_can_ho, ? || lpad(row_number() OVER (ORDER BY c.ma_can_ho)::text, 6, '0'),
				    'sc' || row_number() OVER (ORDER BY c.ma_can_ho) || '-' || lower(?) || '@chungcu.test', '{noop}x',
				    'Hoạt động'
				FROM can_ho c WHERE c.ma_tang LIKE ?""", TIEN_TO_SDT, this.toa, this.toa + "-%");
		this.jdbc.update("""
				INSERT INTO cu_dan (ma_nguoi_dung, so_cccd)
				SELECT n.ma_nguoi_dung, '066' || right(n.so_dien_thoai, 9) FROM nguoi_dung_he_thong n
				WHERE n.so_dien_thoai LIKE ? AND n.email LIKE '%-' || lower(?) || '@chungcu.test'""", TIEN_TO_SDT + "%",
				this.toa);
		this.jdbc.update("""
				INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
				    ngay_bat_dau, trang_thai_ho_so)
				SELECT SUBSTRING(n.ho_ten FROM 8), c.ma_cu_dan, (SELECT min(ma_nv) FROM nhan_vien_bql),
				    'Thành viên gia đình', 'Thường trú', DATE '2026-01-01', 'Hợp lệ'
				FROM cu_dan c JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung
				WHERE n.so_dien_thoai LIKE ? AND n.email LIKE '%-' || lower(?) || '@chungcu.test'""", TIEN_TO_SDT + "%",
				this.toa);
	}

	private long demCauSql() {
		PhamViTruyCap phamVi = new PhamViTruyCap(
				this.jdbc.queryForObject("SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?",
						String.class, KE_TOAN),
				Set.of(VaiTro.KE_TOAN), List.of(this.toa), List.of());
		Mockito.clearInvocations(this.jdbcClient);
		this.phatHanh.phatHanh(phamVi, ("{\"kyTinhPhi\":\"" + KY + "\",\"maToaNha\":\"" + this.toa + "\"}").getBytes());
		return Mockito.mockingDetails(this.jdbcClient)
			.getInvocations()
			.stream()
			.filter(i -> i.getMethod().getName().equals("sql"))
			.count();
	}

	// AC-9
	@Test
	void soCauSqlKhongTangTheoSoCan() throws Exception {
		for (int i = 0; i < 3; i++) {
			canHo();
		}
		banNhapVaCuDanChoMoiCan();
		long it = demCauSql();
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM thu_bao_phi", Long.class)).isEqualTo(3);

		this.jdbc.update("DELETE FROM thu_bao_phi");
		this.jdbc.update("DELETE FROM thong_bao_phi WHERE ma_can_ho LIKE ?", this.toa + "-%");
		this.jdbc.update("""
				INSERT INTO tang (ma_tang, ma_toa_nha, so_tang)
				SELECT ?::text || '-' || lpad(n::text, 2, '0'), ?, n FROM generate_series(4, 20) n""", this.toa,
				this.toa);
		this.jdbc.update("""
				INSERT INTO can_ho (ma_can_ho, ma_tang, dien_tich, trang_thai_su_dung)
				SELECT t.ma_tang || lpad(c::text, 2, '0'), t.ma_tang, 50, 'Đang sử dụng'
				FROM tang t CROSS JOIN generate_series(2, 99) c WHERE t.ma_toa_nha = ? AND t.so_tang >= 2""", this.toa);
		this.jdbc.update("DELETE FROM ho_so_cu_tru WHERE ma_cu_dan IN (SELECT c.ma_cu_dan FROM cu_dan c "
				+ "JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung WHERE n.so_dien_thoai LIKE '"
				+ TIEN_TO_SDT + "%')");
		this.jdbc.update("DELETE FROM cu_dan WHERE ma_nguoi_dung IN (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong "
				+ "WHERE so_dien_thoai LIKE '" + TIEN_TO_SDT + "%')");
		this.jdbc.update("DELETE FROM nguoi_dung_he_thong WHERE so_dien_thoai LIKE '" + TIEN_TO_SDT + "%'");
		banNhapVaCuDanChoMoiCan();
		long soCan = this.jdbc.queryForObject("SELECT count(*) FROM can_ho WHERE ma_tang LIKE ?", Long.class,
				this.toa + "-%");
		assertThat(soCan).isGreaterThan(1500);

		long nhieu = demCauSql();

		assertThat(nhieu).isEqualTo(it);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM thu_bao_phi", Long.class)).isEqualTo(soCan);
	}

	// AC-11: hàng đợi đầy không làm mất thư, request vẫn thành công
	@Test
	void hangDoiDayKhongMatThuVaKhongLamHongRequest() throws Exception {
		String can = canHo();
		banNhapVaCuDanChoMoiCan();
		doThrow(new TaskRejectedException("đầy")).when(this.emailExecutor).execute(Mockito.any());

		gui(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/billing-notices/publish"),
				this.keToan, java.util.Map.of("kyTinhPhi", KY, "maToaNha", this.toa))
			.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());

		assertThat(
				this.jdbc.queryForObject("SELECT count(*) FROM thu_bao_phi WHERE trang_thai = 'Chờ gửi'", Long.class))
			.isEqualTo(1);
		assertThat(this.jdbc.queryForObject("SELECT trang_thai_phat_hanh FROM thong_bao_phi WHERE ma_can_ho = ?",
				String.class, can))
			.isEqualTo("Đã phát hành");
	}

}
