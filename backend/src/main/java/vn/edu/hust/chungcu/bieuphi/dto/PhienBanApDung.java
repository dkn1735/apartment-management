package vn.edu.hust.chungcu.bieuphi.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Phiên bản giá áp dụng cho một tháng (spec 0023, AC-10). {@code donGia} null với điện và
 * nước; {@code bacGia} rỗng với khoản kiểu đơn giá.
 */
public record PhienBanApDung(String maBieuPhi, KhoanBieuPhi khoan, String tenBieuPhi, String donViTinh,
		LocalDate ngayHieuLuc, Long donGia, List<BacGia> bacGia) {
}
