package vn.edu.hust.chungcu.thongbaophi.service;

import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký của gửi lại theo lô (spec 0026, AC-15): chỉ số đếm. */
record ChiTietGuiLai(String kyTinhPhi, String maToaNha, int soGuiLai, int soKhongNguoiNhan,
		int soThuChoGui) implements ChiTietNhatKy {
}
