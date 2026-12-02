package vn.edu.hust.chungcu.thongbaophi.service;

/** Mã lỗi riêng của phân hệ thông báo phí (spec 0024). */
public final class ThongBaoPhiErrorCodes {

	/** Kỳ tính phí chưa kết thúc (AC-1). */
	public static final String THONGBAOPHI_KY_CHUA_KET_THUC = "THONGBAOPHI_KY_CHUA_KET_THUC";

	/** Có khoản cần giá mà kỳ đó chưa có biểu phí (AC-4). */
	public static final String THONGBAOPHI_THIEU_BIEU_PHI = "THONGBAOPHI_THIEU_BIEU_PHI";

	/** Phát hành mà có bản nháp đã quá hạn và không gửi hạn mới (spec 0026, AC-3). */
	public static final String THONGBAOPHI_HAN_DA_QUA = "THONGBAOPHI_HAN_DA_QUA";

	/** Gửi lại thông báo còn là bản nháp (spec 0026, AC-16). */
	public static final String THONGBAOPHI_CHUA_PHAT_HANH = "THONGBAOPHI_CHUA_PHAT_HANH";

	/** Gửi lại thông báo đang có thư chờ gửi (spec 0026, AC-16). */
	public static final String THONGBAOPHI_DANG_GUI = "THONGBAOPHI_DANG_GUI";

	/** Gửi lại thông báo mà căn không có cư dân nào nhận được (spec 0026, AC-16). */
	public static final String THONGBAOPHI_KHONG_NGUOI_NHAN = "THONGBAOPHI_KHONG_NGUOI_NHAN";

	private ThongBaoPhiErrorCodes() {
	}

}
