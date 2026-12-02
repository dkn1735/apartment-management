package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;

/**
 * Một dòng chi tiết đã tính của một bản nháp (spec 0024, AC-5 tới AC-8). {@code bac} chỉ
 * có với điện và nước; {@code thuTu} do {@link KeHoachTinhPhi} đặt sau cùng.
 */
record DongPhi(KhoanBieuPhi khoan, Integer bac, String tenKhoanMuc, BigDecimal soLuong, BigDecimal donGia,
		BigDecimal thanhTien, String ghiChu, String maBieuPhi, int thuTu) {

	DongPhi datThuTu(int thuTuMoi) {
		return new DongPhi(this.khoan, this.bac, this.tenKhoanMuc, this.soLuong, this.donGia, this.thanhTien,
				this.ghiChu, this.maBieuPhi, thuTuMoi);
	}

}
