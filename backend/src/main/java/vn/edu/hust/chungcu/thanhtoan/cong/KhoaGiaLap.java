package vn.edu.hust.chungcu.thanhtoan.cong;

import java.security.SecureRandom;

/**
 * Khóa ký của cổng giả lập, 32 byte ngẫu nhiên sinh lúc khởi động (spec 0028, Decision):
 * chỉ chính tiến trình ký và kiểm nên không cần biến môi trường.
 */
public final class KhoaGiaLap {

	private final byte[] giaTri;

	public KhoaGiaLap() {
		this.giaTri = new byte[32];
		new SecureRandom().nextBytes(this.giaTri);
	}

	byte[] giaTri() {
		return this.giaTri.clone();
	}

	/** Ký bộ tham số IPN giả lập, trả chữ ký hex. */
	public String ky(java.util.Map<String, String> thamSo) {
		return KyVnpay.ky(thamSo, this.giaTri);
	}

	@Override
	public String toString() {
		return "KhoaGiaLap[***]";
	}

}
