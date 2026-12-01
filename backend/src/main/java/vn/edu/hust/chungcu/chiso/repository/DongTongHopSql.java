package vn.edu.hust.chungcu.chiso.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;

/** Đọc một dòng kết quả của {@link TongHopKyQuery}. */
final class DongTongHopSql {

	private DongTongHopSql() {
	}

	static DongHoKyDong doc(ResultSet rs, int rowNum) throws SQLException {
		return new DongHoKyDong(rs.getString("ma_dong_ho"), rs.getString("ma_can_ho"), rs.getString("loai_dong_ho"),
				rs.getString("so_seri"), rs.getBigDecimal("chi_so_ban_dau"),
				rs.getObject("ngay_lap_dat", LocalDate.class), rs.getObject("ngay_ngung", LocalDate.class),
				rs.getBigDecimal("chi_so_cuoi"), banGhi(rs), rs.getBigDecimal("chi_so_ghi_nhan"),
				rs.getString("ky_cho_truoc"), rs.getString("ky_cho_sau"));
	}

	/** {@code null} khi LEFT JOIN không thấy bản ghi. */
	private static BanGhiKy banGhi(ResultSet rs) throws SQLException {
		String ma = rs.getString("ma_ban_ghi");
		if (ma == null) {
			return null;
		}
		return new BanGhiKy(ma, rs.getString("trang_thai_ghi"), rs.getBigDecimal("chi_so_ky_truoc"),
				rs.getBigDecimal("chi_so_hien_tai"), rs.getBigDecimal("luong_tieu_thu"),
				rs.getBoolean("tang_bat_thuong"), rs.getString("ma_nguoi_sua") != null, rs.getString("loai_ngoai_le"),
				rs.getString("ket_qua_xac_minh"), rs.getString("ghi_chu_xac_minh"), rs.getString("loai_su_co"));
	}

}
