package vn.edu.hust.chungcu.canho.dto;

import java.math.BigDecimal;

/**
 * Một căn hộ cho tính năng tính phí (spec 0024, AC-2); đọc lúc chạy, không theo lịch sử.
 */
public record CanHoTinhPhi(String maCanHo, String maToaNha, BigDecimal dienTich, String trangThaiSuDung) {
}
