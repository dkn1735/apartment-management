package vn.edu.hust.chungcu.thongbaophi.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Ảnh chụp công nợ của một thông báo phí cho phân hệ {@code thanhtoan} (spec 0027).
 * {@code trangThaiThanhToan} là giá trị cột; {@code trangThaiHienThi} suy ra theo hôm nay
 * như spec 0025 và là {@code null} khi ảnh chụp lấy từ {@code khoaDeThu}.
 */
public record CongNo(String maThongBaoPhi, String maCanHo, String kyTinhPhi, String trangThaiPhatHanh,
		LocalDate hanThanhToan, BigDecimal tongTienPhaiThu, BigDecimal soTienDaThu, BigDecimal duNoConLai,
		String trangThaiThanhToan, String trangThaiHienThi) {

	/** Đã phát hành rộng và có tiền phải thu (spec 0027, thuật ngữ). */
	public boolean thuDuoc() {
		return !"Bản nháp".equals(this.trangThaiPhatHanh) && this.tongTienPhaiThu.signum() > 0;
	}

}
