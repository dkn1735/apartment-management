package vn.edu.hust.chungcu.chiso.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Ghi đồng hồ bằng SQL thuần (spec 0017). Mọi lệnh chạy trong transaction của service;
 * lỗi ràng buộc để nguyên cho service đổi nghĩa.
 */
@Repository
public class DongHoGhi {

	/** Giá trị của một đồng hồ mới; {@code maDongHoThayCho} khác null khi thay. */
	public record Moi(String maCanHo, String maKhuVuc, String loaiDongHo, String viTriLapDat, String soSeri,
			BigDecimal chiSoBanDau, LocalDate ngayLapDat, String maDongHoThayCho) {
	}

	private final JdbcClient jdbc;

	public DongHoGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Thêm một đồng hồ đang hoạt động, trả mã PostgreSQL sinh ra. */
	public String them(Moi moi, String maNvbql, Instant luc) {
		return this.jdbc.sql("""
				INSERT INTO dong_ho_tieu_thu (ma_can_ho, ma_khu_vuc, loai_dong_ho, vi_tri_lap_dat, so_seri,
				    chi_so_ban_dau, ngay_lap_dat, ma_dong_ho_thay_cho, ma_nvbql_cap_nhat, tao_luc, cap_nhat_luc)
				VALUES (CAST(:canHo AS varchar), CAST(:khuVuc AS varchar), :loai, :viTri, CAST(:soSeri AS varchar),
				    :chiSo, :ngay, CAST(:thayCho AS varchar), :maNv, :luc, :luc)
				RETURNING ma_dong_ho""")
			.param("canHo", moi.maCanHo())
			.param("khuVuc", moi.maKhuVuc())
			.param("loai", moi.loaiDongHo())
			.param("viTri", moi.viTriLapDat())
			.param("soSeri", moi.soSeri())
			.param("chiSo", moi.chiSoBanDau())
			.param("ngay", moi.ngayLapDat())
			.param("thayCho", moi.maDongHoThayCho())
			.param("maNv", maNvbql)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.query(String.class)
			.single();
	}

	/** Sửa bốn trường mô tả; gọi sau khi đã khóa dòng. */
	public void sua(String maDongHo, String viTri, String soSeri, BigDecimal chiSoBanDau, LocalDate ngayLapDat,
			String maNvbql, Instant luc) {
		this.jdbc.sql("""
				UPDATE dong_ho_tieu_thu SET vi_tri_lap_dat = :viTri, so_seri = CAST(:soSeri AS varchar),
				       chi_so_ban_dau = :chiSo, ngay_lap_dat = :ngay, ma_nvbql_cap_nhat = :maNv, cap_nhat_luc = :luc
				WHERE ma_dong_ho = :ma""")
			.param("viTri", viTri)
			.param("soSeri", soSeri)
			.param("chiSo", chiSoBanDau)
			.param("ngay", ngayLapDat)
			.param("maNv", maNvbql)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("ma", maDongHo)
			.update();
	}

	/**
	 * Chuyển sang ngừng sử dụng; gọi sau khi đã khóa dòng.
	 * @param chiSoCuoi {@code null} là không đọc được
	 */
	public void ngung(String maDongHo, LocalDate ngayNgung, BigDecimal chiSoCuoi, String lyDo, String maNvbql,
			Instant luc) {
		this.jdbc.sql("""
				UPDATE dong_ho_tieu_thu SET trang_thai_dong_ho = 'Ngừng sử dụng', ngay_ngung = :ngay,
				       chi_so_cuoi = CAST(:chiSo AS numeric), ly_do_ngung = :lyDo, ma_nvbql_cap_nhat = :maNv,
				       cap_nhat_luc = :luc
				WHERE ma_dong_ho = :ma""")
			.param("ngay", ngayNgung)
			.param("chiSo", chiSoCuoi)
			.param("lyDo", lyDo)
			.param("maNv", maNvbql)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("ma", maDongHo)
			.update();
	}

}
