package vn.edu.hust.chungcu.bieuphi.dto;

import java.time.YearMonth;
import java.util.Map;

/**
 * Giá áp dụng cho một tháng (spec 0023, AC-10). Khoản chưa cấu hình cho tháng đó vắng mặt
 * trong map; khoản giá 0 (xe đạp) là có cấu hình.
 */
public record BangGiaThang(YearMonth thang, Map<KhoanBieuPhi, PhienBanApDung> giaTheoKhoan) {
}
