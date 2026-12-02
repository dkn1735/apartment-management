package vn.edu.hust.chungcu.thongbaophi.service;

/** Mã lỗi riêng của phân hệ thông báo phí (spec 0024). */
public final class ThongBaoPhiErrorCodes {

	/** Kỳ tính phí chưa kết thúc (AC-1). */
	public static final String THONGBAOPHI_KY_CHUA_KET_THUC = "THONGBAOPHI_KY_CHUA_KET_THUC";

	/** Có khoản cần giá mà kỳ đó chưa có biểu phí (AC-4). */
	public static final String THONGBAOPHI_THIEU_BIEU_PHI = "THONGBAOPHI_THIEU_BIEU_PHI";

	private ThongBaoPhiErrorCodes() {
	}

}
