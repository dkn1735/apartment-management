package vn.edu.hust.chungcu.thanhtoan.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Một dòng lịch sử nộp của thông báo phí, dữ liệu trung gian giữa {@code thanhtoan} và
 * {@code thongbaophi} (spec 0027, AC-16). {@code thongbaophi} đổi sang DTO công khai của
 * nó; không phải response của API nào.
 */
public record LichSuNop(String maGiaoDich, String soPhieu, Instant thoiGian, BigDecimal soTien, String phuongThuc,
		String trangThai, String ketQuaDoiSoat, String maCuDan, String hoTenNguoiNop) {
}
