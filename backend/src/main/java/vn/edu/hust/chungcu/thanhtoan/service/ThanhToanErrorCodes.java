package vn.edu.hust.chungcu.thanhtoan.service;

/** Mã lỗi riêng của phân hệ thanh toán (spec 0027, 0028). */
public final class ThanhToanErrorCodes {

	public static final String THANHTOAN_KHAC_CAN_HO = "THANHTOAN_KHAC_CAN_HO";

	public static final String THANHTOAN_CHUA_PHAT_HANH = "THANHTOAN_CHUA_PHAT_HANH";

	public static final String THANHTOAN_NGUOI_NOP_KHONG_O_CAN = "THANHTOAN_NGUOI_NOP_KHONG_O_CAN";

	public static final String THANHTOAN_VUOT_DU_NO = "THANHTOAN_VUOT_DU_NO";

	public static final String THANHTOAN_KHOA_TRUNG = "THANHTOAN_KHOA_TRUNG";

	public static final String THANHTOAN_DA_XU_LY = "THANHTOAN_DA_XU_LY";

	public static final String THANHTOAN_CHUA_DOI_SOAT = "THANHTOAN_CHUA_DOI_SOAT";

	public static final String THANHTOAN_KET_QUA_DA_DOI = "THANHTOAN_KET_QUA_DA_DOI";

	public static final String THANHTOAN_KHONG_TIM_THAY_HOA_DON = "THANHTOAN_KHONG_TIM_THAY_HOA_DON";

	public static final String THANHTOAN_KHONG_PHAI_TIEN_MAT = "THANHTOAN_KHONG_PHAI_TIEN_MAT";

	/** Kỳ phí không còn khoản nào cư dân có thể trả trực tuyến (spec 0028, AC-2). */
	public static final String THANHTOAN_KHONG_CON_NO = "THANHTOAN_KHONG_CON_NO";

	private ThanhToanErrorCodes() {
	}

}
