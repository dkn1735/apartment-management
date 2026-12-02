package vn.edu.hust.chungcu.thanhtoan.dto;

import java.util.List;

/**
 * Bộ lọc thô của danh sách và số tổng giao dịch đối soát (spec 0027, AC-13), mọi trường
 * là chuỗi như trên URL để giá trị sai thành lỗi theo tham số.
 */
public record BoLocDoiSoat(List<String> trangThaiGiaoDich, List<String> ketQuaDoiSoat, List<String> phuongThuc,
		String kyTinhPhi, String maToaNha, String q, String soPhieu, String tuNgay, String denNgay) {
}
