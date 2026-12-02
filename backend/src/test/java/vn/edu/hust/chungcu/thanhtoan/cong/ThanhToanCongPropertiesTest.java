package vn.edu.hust.chungcu.thanhtoan.cong;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Cấu hình thiếu thì backend không khởi động với thông báo nêu đúng biến (spec 0028,
 * Configuration required).
 */
class ThanhToanCongPropertiesTest {

	private static final ThanhToanCongProperties.BienNhan KHOA = new ThanhToanCongProperties.BienNhan(
			"khoa-bien-nhan-thu-nghiem-0123456789");

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	private Set<String> loi(ThanhToanCongProperties p) {
		Set<ConstraintViolation<ThanhToanCongProperties>> v = this.validator.validate(p);
		return v.stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
	}

	@Test
	void giaLapCoKhoaThiHopLe() {
		assertThat(loi(new ThanhToanCongProperties("gia-lap", null, KHOA))).isEmpty();
	}

	@Test
	void thieuCongThiBaoTenBien() {
		assertThat(loi(new ThanhToanCongProperties("", null, KHOA)))
			.contains("Thiếu APP_THANH_TOAN_CONG (gia-lap hoặc vnpay)");
		assertThat(loi(new ThanhToanCongProperties("momo", null, KHOA)))
			.contains("APP_THANH_TOAN_CONG phải là gia-lap hoặc vnpay");
	}

	@Test
	void vnpayThieuBiMatThiBaoLoi() {
		var vnpay = new ThanhToanCongProperties.Vnpay("TMN", "", "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
		assertThat(loi(new ThanhToanCongProperties("vnpay", vnpay, KHOA)))
			.contains("Cổng vnpay cần VNPAY_TMN_CODE, VNPAY_HASH_SECRET và VNPAY_PAY_URL");
	}

	@Test
	void thieuHoacNganKhoaBienNhanThiBaoLoi() {
		assertThat(loi(new ThanhToanCongProperties("gia-lap", null, null)))
			.contains("Thiếu APP_BIEN_NHAN_KHOA (khóa HMAC biên nhận)");
		assertThat(loi(new ThanhToanCongProperties("gia-lap", null, new ThanhToanCongProperties.BienNhan("ngan"))))
			.contains("APP_BIEN_NHAN_KHOA phải dài ít nhất 32 ký tự");
	}

}
