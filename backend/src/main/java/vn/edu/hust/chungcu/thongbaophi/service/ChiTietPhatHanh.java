package vn.edu.hust.chungcu.thongbaophi.service;

import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/**
 * Chi tiết nhật ký của một lần phát hành (spec 0026, AC-8): chỉ số đếm và tổng tiền,
 * không có email, mã cư dân hay tiền của từng căn.
 */
record ChiTietPhatHanh(String kyTinhPhi, String maToaNha, String hanThanhToan, int soPhatHanh, int soKhongNguoiNhan,
		int soThuChoGui, long tongTienPhaiThu) implements ChiTietNhatKy {
}
