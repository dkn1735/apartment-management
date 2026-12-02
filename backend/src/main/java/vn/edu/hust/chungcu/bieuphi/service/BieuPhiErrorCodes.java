package vn.edu.hust.chungcu.bieuphi.service;

/** Mã lỗi riêng của phân hệ biểu phí (spec 0023). */
public final class BieuPhiErrorCodes {

	/** Tháng hiệu lực sớm hơn tháng hiện tại (AC-5). */
	public static final String BIEUPHI_THANG_DA_QUA = "BIEUPHI_THANG_DA_QUA";

	/** Khoản đã có bản đã ban hành cùng tháng hiệu lực (AC-5, AC-7). */
	public static final String BIEUPHI_TRUNG_THANG = "BIEUPHI_TRUNG_THANG";

	/** Bản biểu phí đã bị hủy trước đó (AC-8). */
	public static final String BIEUPHI_DA_HUY = "BIEUPHI_DA_HUY";

	/** Bản biểu phí đã áp dụng cho tháng đã qua nên không hủy được (AC-8). */
	public static final String BIEUPHI_DA_KHOA = "BIEUPHI_DA_KHOA";

	private BieuPhiErrorCodes() {
	}

}
