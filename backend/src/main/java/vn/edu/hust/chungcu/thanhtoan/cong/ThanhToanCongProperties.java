package vn.edu.hust.chungcu.thanhtoan.cong;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Cấu hình thanh toán trực tuyến (spec 0028, Configuration required). Profile
 * {@code prod} không có giá trị mặc định: thiếu biến bắt buộc thì backend dừng lúc khởi
 * động.
 *
 * @param cong {@code gia-lap} hoặc {@code vnpay}
 * @param vnpay thông số merchant VNPAY, bắt buộc khi {@code cong = vnpay}
 * @param bienNhan khóa HMAC của biên nhận điện tử
 */
@Validated
@ConfigurationProperties("app.thanh-toan")
public record ThanhToanCongProperties(
		@NotBlank(message = "Thiếu APP_THANH_TOAN_CONG (gia-lap hoặc vnpay)") @Pattern(regexp = "gia-lap|vnpay",
				message = "APP_THANH_TOAN_CONG phải là gia-lap hoặc vnpay") String cong,
		@Valid Vnpay vnpay,
		@Valid @NotNull(message = "Thiếu APP_BIEN_NHAN_KHOA (khóa HMAC biên nhận)") BienNhan bienNhan) {

	public static final String GIA_LAP = "gia-lap";

	public static final String VNPAY = "vnpay";

	public boolean laVnpay() {
		return VNPAY.equals(this.cong);
	}

	@AssertTrue(message = "Cổng vnpay cần VNPAY_TMN_CODE, VNPAY_HASH_SECRET và VNPAY_PAY_URL")
	public boolean isVnpayDuThongSo() {
		return !laVnpay() || (this.vnpay != null && coGiaTri(this.vnpay.tmnCode()) && coGiaTri(this.vnpay.hashSecret())
				&& coGiaTri(this.vnpay.payUrl()));
	}

	private static boolean coGiaTri(String s) {
		return s != null && !s.isBlank();
	}

	/**
	 * Merchant VNPAY.
	 *
	 * @param tmnCode {@code vnp_TmnCode}
	 * @param hashSecret khóa ký HMAC SHA512, không bao giờ log
	 * @param payUrl URL trang thanh toán (sandbox hoặc thật)
	 */
	public record Vnpay(String tmnCode, String hashSecret, String payUrl) {

		@Override
		public String toString() {
			return "Vnpay[tmnCode=" + this.tmnCode + ", payUrl=" + this.payUrl + "]";
		}

	}

	/** Khóa HMAC SHA256 của biên nhận, ít nhất 32 ký tự. */
	public record BienNhan(@NotBlank(message = "Thiếu APP_BIEN_NHAN_KHOA (khóa HMAC biên nhận)") @Size(min = 32,
			message = "APP_BIEN_NHAN_KHOA phải dài ít nhất 32 ký tự") String khoa) {

		@Override
		public String toString() {
			return "BienNhan[***]";
		}

	}

}
