package vn.edu.hust.chungcu.bieuphi.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Một dòng {@code bieu_phi_dich_vu} đầy đủ cột (spec 0023, Data model sketch).
 * {@code donGia} null với điện và nước; cột tiền đọc bằng {@code longValueExact()} vì
 * schema chỉ cho số nguyên đồng.
 */
public record BieuPhiDong(String maBieuPhi, String loaiDichVu, String loaiPhuongTien, String tenBieuPhi,
		String donViTinh, LocalDate ngayHieuLuc, Long donGia, String canCu, String trangThaiHieuLuc, Instant banHanhLuc,
		String maKeToanBanHanh, String lyDoHuy, Instant huyLuc, String maKeToanHuy) {

	/** Trạng thái còn hiệu lực pháp lý. */
	public static final String DA_BAN_HANH = "Đã ban hành";

	/** Trạng thái đã hủy (cuối). */
	public static final String DA_HUY = "Đã hủy";

	static final String COT = """
			ma_bieu_phi, loai_dich_vu, loai_phuong_tien, ten_bieu_phi, don_vi_tinh, ngay_hieu_luc, don_gia_dinh_muc,
			can_cu, trang_thai_hieu_luc, ban_hanh_luc, ma_ke_toan_cau_hinh, ly_do_huy, huy_luc, ma_ke_toan_huy""";

	static BieuPhiDong doc(ResultSet rs, int rowNum) throws SQLException {
		BigDecimal donGia = rs.getBigDecimal("don_gia_dinh_muc");
		return new BieuPhiDong(rs.getString("ma_bieu_phi"), rs.getString("loai_dich_vu"),
				rs.getString("loai_phuong_tien"), rs.getString("ten_bieu_phi"), rs.getString("don_vi_tinh"),
				rs.getObject("ngay_hieu_luc", LocalDate.class), (donGia != null) ? donGia.longValueExact() : null,
				rs.getString("can_cu"), rs.getString("trang_thai_hieu_luc"),
				rs.getObject("ban_hanh_luc", OffsetDateTime.class).toInstant(), rs.getString("ma_ke_toan_cau_hinh"),
				rs.getString("ly_do_huy"), instant(rs.getObject("huy_luc", OffsetDateTime.class)),
				rs.getString("ma_ke_toan_huy"));
	}

	private static Instant instant(OffsetDateTime value) {
		return (value != null) ? value.toInstant() : null;
	}

}
