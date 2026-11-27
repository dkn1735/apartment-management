package vn.edu.hust.chungcu.chiso.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Một dòng {@code dong_ho_tieu_thu} kèm phần tính lúc đọc: chỉ số gần nhất, trạng thái
 * ghi của kỳ ({@code null} là chưa có bản ghi) và đồng hồ thay thế (spec 0017, Thuật
 * ngữ).
 */
public record DongHoDong(String maDongHo, String maCanHo, String maKhuVuc, String loaiDongHo, String viTriLapDat,
		String trangThai, String soSeri, BigDecimal chiSoBanDau, LocalDate ngayLapDat, BigDecimal chiSoCuoi,
		LocalDate ngayNgung, String lyDoNgung, String maDongHoThayCho, String maNvbqlCapNhat, Instant capNhatLuc,
		BigDecimal chiSoGanNhat, String trangThaiGhiKy, String maDongHoThayThe) {

	/** Cần tham số {@code ky}. Mỗi đồng hồ tối đa một dòng nhờ hai ràng buộc UNIQUE. */
	static final String CHON = """
			SELECT d.ma_dong_ho, d.ma_can_ho, d.ma_khu_vuc, d.loai_dong_ho, d.vi_tri_lap_dat, d.trang_thai_dong_ho,
			       d.so_seri, d.chi_so_ban_dau, d.ngay_lap_dat, d.chi_so_cuoi, d.ngay_ngung, d.ly_do_ngung,
			       d.ma_dong_ho_thay_cho, d.ma_nvbql_cap_nhat, d.cap_nhat_luc,
			       COALESCE((SELECT b.chi_so_hien_tai FROM bang_ghi_chi_so b
			                 WHERE b.ma_dong_ho = d.ma_dong_ho AND b.trang_thai_ghi = 'Đã ghi nhận'
			                   AND b.chi_so_hien_tai IS NOT NULL
			                 ORDER BY b.ky_ghi_chi_so DESC LIMIT 1), d.chi_so_ban_dau) AS chi_so_gan_nhat,
			       k.trang_thai_ghi AS trang_thai_ghi_ky,
			       t.ma_dong_ho AS ma_dong_ho_thay_the
			FROM dong_ho_tieu_thu d
			LEFT JOIN bang_ghi_chi_so k ON k.ma_dong_ho = d.ma_dong_ho AND k.ky_ghi_chi_so = :ky
			LEFT JOIN dong_ho_tieu_thu t ON t.ma_dong_ho_thay_cho = d.ma_dong_ho
			""";

	static DongHoDong doc(ResultSet rs, int rowNum) throws SQLException {
		return new DongHoDong(rs.getString("ma_dong_ho"), rs.getString("ma_can_ho"), rs.getString("ma_khu_vuc"),
				rs.getString("loai_dong_ho"), rs.getString("vi_tri_lap_dat"), rs.getString("trang_thai_dong_ho"),
				rs.getString("so_seri"), rs.getBigDecimal("chi_so_ban_dau"),
				rs.getObject("ngay_lap_dat", LocalDate.class), rs.getBigDecimal("chi_so_cuoi"),
				rs.getObject("ngay_ngung", LocalDate.class), rs.getString("ly_do_ngung"),
				rs.getString("ma_dong_ho_thay_cho"), rs.getString("ma_nvbql_cap_nhat"),
				rs.getObject("cap_nhat_luc", OffsetDateTime.class).toInstant(), rs.getBigDecimal("chi_so_gan_nhat"),
				rs.getString("trang_thai_ghi_ky"), rs.getString("ma_dong_ho_thay_the"));
	}

}
