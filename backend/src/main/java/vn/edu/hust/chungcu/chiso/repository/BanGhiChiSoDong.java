package vn.edu.hust.chungcu.chiso.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;

/** Một dòng {@code bang_ghi_chi_so} (spec 0018, Data model sketch). */
public record BanGhiChiSoDong(String maBanGhi, String maDongHo, String maNvKyThuat, String kyGhiChiSo,
		BigDecimal chiSoKyTruoc, BigDecimal chiSoHienTai, BigDecimal luongTieuThu, String trangThaiGhi,
		boolean tangBatThuong, String ghiChu, String lyDoChinhSua, Instant thoiGianGhi, String maNguoiSua,
		Instant suaLuc) {

	static BanGhiChiSoDong doc(ResultSet rs, int rowNum) throws SQLException {
		OffsetDateTime suaLuc = rs.getObject("sua_luc", OffsetDateTime.class);
		return new BanGhiChiSoDong(rs.getString("ma_ban_ghi"), rs.getString("ma_dong_ho"),
				rs.getString("ma_nv_ky_thuat"), rs.getString("ky_ghi_chi_so"), rs.getBigDecimal("chi_so_ky_truoc"),
				rs.getBigDecimal("chi_so_hien_tai"), rs.getBigDecimal("luong_tieu_thu"), rs.getString("trang_thai_ghi"),
				rs.getBoolean("tang_bat_thuong"), rs.getString("ghi_chu_bat_thuong"), rs.getString("ly_do_chinh_sua"),
				rs.getObject("thoi_gian_ghi", OffsetDateTime.class).toInstant(), rs.getString("ma_nguoi_sua"),
				(suaLuc != null) ? suaLuc.toInstant() : null);
	}

}
