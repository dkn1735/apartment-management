package vn.edu.hust.chungcu.thongbaophi.dto;

import java.util.List;

/**
 * Bộ lọc thô của {@code GET /api/v1/billing-notices} và {@code .../summary} (spec 0025,
 * AC-1, AC-5), mọi trường là chuỗi như trên URL để giá trị sai thành lỗi theo tham số.
 */
public record BoLocThongBaoPhi(String kyTinhPhi, String maToaNha, String q, List<String> trangThaiPhatHanh,
		List<String> trangThaiThanhToan, String cuaToi) {
}
