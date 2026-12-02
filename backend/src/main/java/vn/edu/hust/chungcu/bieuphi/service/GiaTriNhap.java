package vn.edu.hust.chungcu.bieuphi.service;

import java.math.BigInteger;
import java.text.Normalizer;
import java.util.List;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Đọc từng giá trị JSON của dữ liệu nhập biểu phí (spec 0023, AC-6). Chuỗi chỉ nhận từ
 * chuỗi JSON, đổi về NFC và cắt khoảng trắng hai đầu; số nguyên chỉ nhận token số nguyên
 * của JSON, kiểm phạm vi trên {@code BigInteger} để số cực lớn không tràn.
 */
final class GiaTriNhap {

	static final int DON_GIA_TOI_DA = 10_000_000;

	private GiaTriNhap() {
	}

	/** Vắng hoặc {@code null}. */
	static boolean vang(JsonNode raw) {
		return raw == null || raw.isNull() || raw.isMissingNode();
	}

	/** Chuỗi NFC đã cắt; không phải chuỗi JSON thì {@code null}. */
	static String chuoi(JsonNode raw) {
		return (raw != null && raw.isString()) ? nfc(raw.stringValue()) : null;
	}

	static String nfc(String raw) {
		return Normalizer.normalize(raw, Normalizer.Form.NFC).strip();
	}

	static boolean quaDai(String value, int toiDa) {
		return value.codePointCount(0, value.length()) > toiDa;
	}

	/**
	 * Số nguyên JSON trong [tu, den]; không phải số nguyên hoặc ngoài phạm vi thì
	 * {@code null}.
	 */
	static Long soNguyenTrong(JsonNode raw, long tu, long den) {
		if (raw == null || !raw.isIntegralNumber()) {
			return null;
		}
		BigInteger value = raw.bigIntegerValue();
		if (value.compareTo(BigInteger.valueOf(tu)) < 0 || value.compareTo(BigInteger.valueOf(den)) > 0) {
			return null;
		}
		return value.longValueExact();
	}

	/**
	 * Đơn giá theo ba câu của AC-6; sai thì thêm lỗi vào {@code truong} và trả
	 * {@code null}.
	 */
	static Long donGia(JsonNode raw, String truong, List<FieldError> loi) {
		if (vang(raw)) {
			loi.add(new FieldError(truong, "Vui lòng nhập đơn giá"));
			return null;
		}
		if (!raw.isIntegralNumber()) {
			loi.add(new FieldError(truong, "Đơn giá phải là số nguyên đồng"));
			return null;
		}
		Long value = soNguyenTrong(raw, 0, DON_GIA_TOI_DA);
		if (value == null) {
			loi.add(new FieldError(truong, "Đơn giá từ 0 đến 10.000.000 đồng"));
		}
		return value;
	}

}
