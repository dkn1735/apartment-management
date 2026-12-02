package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Đọc và kiểm dữ liệu nhập của tính phí (spec 0024, AC-1, AC-14, AC-15). */
final class NhapLieuTinhPhi {

	static final int HAN_TOI_DA_NGAY = 90;

	private static final Pattern KY = Pattern.compile("^[0-9]{4}-(0[1-9]|1[0-2])$");

	/** Yêu cầu chạy đã chuẩn hóa. */
	record Chay(YearMonth ky, LocalDate hanThanhToan) {
	}

	private NhapLieuTinhPhi() {
	}

	/** 400 gộp một lần theo thứ tự {@code kyTinhPhi}, {@code hanThanhToan}. */
	static Chay chay(JsonMapper json, byte[] body, LocalDate homNay) {
		JsonNode goc = docObject(json, body);
		List<FieldError> loi = new ArrayList<>();
		YearMonth ky = ky(chuoi(goc.get("kyTinhPhi")), true, loi);
		LocalDate han = han(goc.get("hanThanhToan"), homNay, loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		return new Chay(ky, han);
	}

	/**
	 * Kỳ ở query string: sai thì thêm lỗi vào {@code loi} và trả {@code null}.
	 * @param batBuoc vắng thì báo "Vui lòng chọn kỳ tính phí"; không bắt buộc thì vắng là
	 * {@code null} không lỗi
	 */
	static YearMonth ky(String raw, boolean batBuoc, List<FieldError> loi) {
		String ky = (raw == null) ? "" : raw.strip();
		if (ky.isEmpty()) {
			if (batBuoc) {
				loi.add(new FieldError("kyTinhPhi", "Vui lòng chọn kỳ tính phí"));
			}
			return null;
		}
		if (!KY.matcher(ky).matches()) {
			loi.add(new FieldError("kyTinhPhi", "Kỳ tính phí không hợp lệ"));
			return null;
		}
		return YearMonth.parse(ky);
	}

	/** Giá trị không phải chuỗi (số, object) được coi là sai định dạng. */
	private static String chuoi(JsonNode node) {
		if (node == null || node.isNull()) {
			return null;
		}
		return node.isString() ? node.asString() : node.toString();
	}

	private static LocalDate han(JsonNode node, LocalDate homNay, List<FieldError> loi) {
		String raw = chuoi(node);
		if (raw == null || raw.isBlank()) {
			loi.add(new FieldError("hanThanhToan", "Vui lòng chọn hạn thanh toán"));
			return null;
		}
		LocalDate han;
		try {
			han = (node.isString()) ? LocalDate.parse(raw.strip()) : null;
		}
		catch (DateTimeParseException ex) {
			han = null;
		}
		String cau = null;
		if (han == null) {
			cau = "Hạn thanh toán không hợp lệ";
		}
		else if (!han.isAfter(homNay)) {
			cau = "Hạn thanh toán phải sau hôm nay";
		}
		else if (han.isAfter(homNay.plusDays(HAN_TOI_DA_NGAY))) {
			cau = "Hạn thanh toán không quá " + HAN_TOI_DA_NGAY + " ngày kể từ hôm nay";
		}
		if (cau != null) {
			loi.add(new FieldError("hanThanhToan", cau));
			return null;
		}
		return han;
	}

	/**
	 * Body phải là một object JSON; rỗng, hỏng hay không phải object đều là 400 không mục
	 * lỗi.
	 */
	private static JsonNode docObject(JsonMapper json, byte[] body) {
		if (body == null || body.length == 0) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(List.of());
		}
		try {
			JsonNode cay = json.readTree(body);
			if (cay == null || !cay.isObject()) {
				throw ThongBaoPhiLoi.duLieuKhongHopLe(List.of());
			}
			return cay;
		}
		catch (JacksonException ex) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(List.of());
		}
	}

}
