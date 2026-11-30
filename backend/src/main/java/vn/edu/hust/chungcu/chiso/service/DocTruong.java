package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Đọc từng trường body của một request đồng hồ (spec 0017, AC-8), gom lỗi theo thứ tự
 * gọi. Mỗi hàm trả {@code null} khi trường vắng hoặc sai.
 */
final class DocTruong {

	private static final BigDecimal CHI_SO_TOI_DA = new BigDecimal("9999999999.99");

	private static final Pattern NGAY = Pattern.compile("^[0-9]{4}-[0-9]{2}-[0-9]{2}$");

	private static final Pattern SO_SERI = Pattern.compile("^[A-Z0-9./-]{1,50}$");

	private static final Pattern MA_TEP = Pattern.compile("^TLT[0-9]{8}$");

	private static final Pattern KHOANG_TRANG = Pattern.compile("[\\s\\p{Z}]+");

	private final List<FieldError> loi = new ArrayList<>();

	static boolean vang(JsonNode raw) {
		return raw == null || raw.isNull() || raw.isMissingNode();
	}

	static String nfc(String raw) {
		return Normalizer.normalize(raw, Normalizer.Form.NFC).strip();
	}

	void loi(String truong, String thongBao) {
		this.loi.add(new FieldError(truong, thongBao));
	}

	/** Ném 400 khi đã có ít nhất một lỗi. */
	void kiemTra() {
		if (!this.loi.isEmpty()) {
			throw DongHoLoi.duLieuKhongHopLe(this.loi);
		}
	}

	/** Chuỗi tùy chọn; rỗng sau khi cắt coi như vắng. */
	String chuoi(JsonNode raw, String truong, int toiDa) {
		if (vang(raw)) {
			return null;
		}
		if (!raw.isString()) {
			loi(truong, "Giá trị không hợp lệ");
			return null;
		}
		String value = nfc(raw.stringValue());
		if (value.codePointCount(0, value.length()) > toiDa) {
			loi(truong, "Tối đa " + toiDa + " ký tự");
			return null;
		}
		return value.isEmpty() ? null : value;
	}

	String chuoiBatBuoc(JsonNode raw, String truong, int toiDa, String cauThieu) {
		int truoc = this.loi.size();
		String value = chuoi(raw, truong, toiDa);
		if (value == null && this.loi.size() == truoc) {
			loi(truong, cauThieu);
		}
		return value;
	}

	/** Mã tệp ảnh tùy chọn của trường {@code maTepAnh} (spec 0021, AC-4). */
	String maTepAnh(JsonNode raw) {
		if (vang(raw)) {
			return null;
		}
		if (raw.isString() && MA_TEP.matcher(raw.stringValue()).matches()) {
			return raw.stringValue();
		}
		loi("maTepAnh", "Mã ảnh không hợp lệ");
		return null;
	}

	/** Bỏ mọi khoảng trắng, viết hoa; rỗng thành {@code null}. */
	String soSeri(JsonNode raw) {
		if (vang(raw)) {
			return null;
		}
		if (raw.isString()) {
			String value = KHOANG_TRANG.matcher(nfc(raw.stringValue())).replaceAll("").toUpperCase(Locale.ROOT);
			if (value.isEmpty()) {
				return null;
			}
			if (SO_SERI.matcher(value).matches()) {
				return value;
			}
		}
		loi("soSeri", "Số seri chỉ gồm chữ không dấu, số và các ký tự . / -, tối đa 50 ký tự");
		return null;
	}

	/** Số JSON bắt buộc, từ 0 đến 9999999999.99, tối đa 2 chữ số thập phân. */
	BigDecimal chiSo(JsonNode raw, String truong) {
		if (vang(raw)) {
			loi(truong, "Vui lòng nhập chỉ số");
			return null;
		}
		return soThapPhan(raw, truong, CHI_SO_TOI_DA, true,
				"Chỉ số phải từ 0 đến 9999999999,99 và tối đa 2 chữ số thập phân");
	}

	/**
	 * Số JSON tối đa 2 chữ số thập phân, không âm và không quá {@code toiDa}.
	 * @param nhanKhong nhận cả số 0
	 */
	BigDecimal soThapPhan(JsonNode raw, String truong, BigDecimal toiDa, boolean nhanKhong, String cau) {
		if (raw.isNumber()) {
			try {
				BigDecimal value = raw.decimalValue();
				int dau = value.signum();
				if ((dau > 0 || (dau == 0 && nhanKhong)) && value.compareTo(toiDa) <= 0
						&& value.stripTrailingZeros().scale() <= 2) {
					return value.setScale(2);
				}
			}
			catch (RuntimeException ex) {
				// Số quá lớn để đọc thành BigDecimal: rơi xuống lỗi chung
			}
		}
		loi(truong, cau);
		return null;
	}

	/**
	 * Ngày {@code yyyy-MM-dd} không sau {@code homNay}.
	 * @param macDinh giá trị khi vắng; {@code null} là bắt buộc nhập
	 */
	LocalDate ngay(JsonNode raw, String truong, LocalDate homNay, LocalDate macDinh) {
		if (vang(raw) || (raw.isString() && raw.stringValue().isBlank())) {
			if (macDinh == null) {
				loi(truong, "Vui lòng chọn ngày");
			}
			return macDinh;
		}
		if (raw.isString() && NGAY.matcher(raw.stringValue().strip()).matches()) {
			try {
				LocalDate value = LocalDate.parse(raw.stringValue().strip());
				if (value.isAfter(homNay)) {
					loi(truong, "Ngày không được sau hôm nay");
					return null;
				}
				return value;
			}
			catch (DateTimeParseException ex) {
				// Ngày không có thật: rơi xuống lỗi chung
			}
		}
		loi(truong, "Ngày không hợp lệ");
		return null;
	}

}
