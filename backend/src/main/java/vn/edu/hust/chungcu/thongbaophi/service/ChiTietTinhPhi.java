package vn.edu.hust.chungcu.thongbaophi.service;

import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/**
 * Chi tiết nhật ký của một lần chạy tính phí (spec 0024, AC-12): chỉ số đếm và tổng tiền,
 * không có dữ liệu cá nhân.
 */
record ChiTietTinhPhi(String kyTinhPhi, String hanThanhToan, int soTao, int soCapNhat, int soXoa, int soBoQua,
		long tongTienPhaiThu) implements ChiTietNhatKy {
}
