package vn.edu.hust.chungcu.thongbaophi.service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Đọc và kiểm dữ liệu nhập của phát hành, kiểm tra trước phát hành và gửi lại (spec 0026,
 * AC-1, AC-10, AC-15). Kỳ dùng lại luật của tính phí; không có luật kỳ đã kết thúc.
 */
final class NhapLieuPhatHanh {

	/** Lô theo kỳ và tòa; {@code maToaNha} {@code null} là mọi tòa trong phạm vi. */
	record Lo(YearMonth ky, String maToaNha) {
	}

	/** Phát hành: lô cùng hạn ghi đè, {@code null} là giữ hạn đã đặt lúc tính. */
	record PhatHanh(Lo lo, LocalDate hanThanhToan) {
	}

	private NhapLieuPhatHanh() {
	}

	/** 400 gộp một lần theo thứ tự {@code kyTinhPhi}, {@code hanThanhToan}. */
	static PhatHanh phatHanh(JsonMapper json, byte[] body, LocalDate homNay) {
		JsonNode goc = NhapLieuTinhPhi.docObject(json, body);
		List<FieldError> loi = new ArrayList<>();
		YearMonth ky = NhapLieuTinhPhi.ky(NhapLieuTinhPhi.chuoi(goc.get("kyTinhPhi")), true, loi);
		LocalDate han = han(goc.get("hanThanhToan"), homNay, loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		return new PhatHanh(new Lo(ky, toa(NhapLieuTinhPhi.chuoi(goc.get("maToaNha")))), han);
	}

	/** Gửi lại theo lô: body có {@code kyTinhPhi} và {@code maToaNha}. */
	static Lo lo(JsonMapper json, byte[] body) {
		JsonNode goc = NhapLieuTinhPhi.docObject(json, body);
		List<FieldError> loi = new ArrayList<>();
		YearMonth ky = NhapLieuTinhPhi.ky(NhapLieuTinhPhi.chuoi(goc.get("kyTinhPhi")), true, loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		return new Lo(ky, toa(NhapLieuTinhPhi.chuoi(goc.get("maToaNha"))));
	}

	/** Kiểm tra trước phát hành: kỳ và tòa ở query string. */
	static Lo lo(String kyRaw, String toaRaw) {
		List<FieldError> loi = new ArrayList<>();
		YearMonth ky = NhapLieuTinhPhi.ky(kyRaw, true, loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		return new Lo(ky, toa(toaRaw));
	}

	/** Đổi NFC, cắt; rỗng tính như vắng; không kiểm định dạng. */
	private static String toa(String raw) {
		if (raw == null) {
			return null;
		}
		String toa = Normalizer.normalize(raw, Normalizer.Form.NFC).strip();
		return toa.isEmpty() ? null : toa;
	}

	private static LocalDate han(JsonNode node, LocalDate homNay, List<FieldError> loi) {
		String raw = NhapLieuTinhPhi.chuoi(node);
		if (raw == null || raw.isBlank()) {
			return null;
		}
		LocalDate han;
		try {
			han = node.isString() ? LocalDate.parse(raw.strip()) : null;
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
		else if (han.isAfter(homNay.plusDays(NhapLieuTinhPhi.HAN_TOI_DA_NGAY))) {
			cau = "Hạn thanh toán không quá " + NhapLieuTinhPhi.HAN_TOI_DA_NGAY + " ngày kể từ hôm nay";
		}
		if (cau != null) {
			loi.add(new FieldError("hanThanhToan", cau));
			return null;
		}
		return han;
	}

}
