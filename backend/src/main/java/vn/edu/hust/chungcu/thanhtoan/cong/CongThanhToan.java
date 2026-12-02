package vn.edu.hust.chungcu.thanhtoan.cong;

import java.util.Map;

/**
 * Một cổng thanh toán (spec 0028, Decision): VNPAY sandbox hoặc cổng giả lập. Cả hai dùng
 * định dạng tham số và chữ ký của VNPAY nên IPN đi qua cùng một đường xử lý.
 */
public interface CongThanhToan {

	/** URL chuyển cư dân sang trang thanh toán; không chứa bí mật, chỉ chữ ký. */
	String dungUrl(YeuCauCong yc, String ipKhach);

	/** Kiểm {@code vnp_SecureHash} trên tham số IPN đã giải mã. */
	boolean kiemChuKy(Map<String, String> thamSo);

	/** {@code vnp_TmnCode} phải có trên IPN. */
	String maMerchant();

}
