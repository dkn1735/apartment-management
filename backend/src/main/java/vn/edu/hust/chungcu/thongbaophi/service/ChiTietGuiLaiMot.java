package vn.edu.hust.chungcu.thongbaophi.service;

import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký của gửi lại một thông báo (spec 0026, AC-16): chỉ số đếm. */
record ChiTietGuiLaiMot(int lanGui, int soThuChoGui) implements ChiTietNhatKy {
}
