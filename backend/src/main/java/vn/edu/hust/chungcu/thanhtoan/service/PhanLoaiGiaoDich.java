package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;

/**
 * Hàm phân loại duy nhất của một giao dịch chờ, dùng chung cho chạy đối soát và xác nhận
 * (spec 0027, thuật ngữ).
 */
final class PhanLoaiGiaoDich {

	static final String KHOP = "Khớp";

	static final String CHENH_LECH = "Chênh lệch";

	static final String KHONG_TIM_THAY = "Không tìm thấy hóa đơn";

	private PhanLoaiGiaoDich() {
	}

	/**
	 * @param congNo {@code null} khi giao dịch không có thông báo hoặc thông báo không
	 * còn
	 */
	static String cua(CongNo congNo, BigDecimal soTien) {
		if (congNo == null || !congNo.thuDuoc()) {
			return KHONG_TIM_THAY;
		}
		return (soTien.compareTo(congNo.duNoConLai()) == 0) ? KHOP : CHENH_LECH;
	}

}
