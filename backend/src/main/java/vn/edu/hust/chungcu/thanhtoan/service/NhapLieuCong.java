package vn.edu.hust.chungcu.thanhtoan.service;

import java.util.List;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Đọc đầu vào của thanh toán trực tuyến (spec 0028, AC-2, AC-10, AC-11). Chuẩn hóa như
 * {@link NhapLieuThanhToan}: NFC, cắt khoảng trắng, viết hoa mã.
 */
final class NhapLieuCong {

	static final Pattern TT = Pattern.compile("^TT[0-9]{8}$");

	private static final Pattern TBP = Pattern.compile("^TBP[0-9]{8}$");

	/** Kết quả giả lập đã kiểm. */
	enum KetQuaGiaLap {

		THANH_CONG, THAT_BAI

	}

	private NhapLieuCong() {
	}

	/** Body tạo yêu cầu; sai định dạng thì 400. */
	static String maThongBaoPhi(JsonMapper json, byte[] body) {
		JsonNode goc = NhapLieuThanhToan.docObject(json, body);
		String ma = NhapLieuThanhToan.ma(NhapLieuThanhToan.chuoi(goc.get("maThongBaoPhi")));
		if (ma == null || !TBP.matcher(ma).matches()) {
			throw ThanhToanLoi
				.duLieuKhongHopLe(List.of(new FieldError("maThongBaoPhi", "Mã thông báo phí không hợp lệ")));
		}
		return ma;
	}

	static KetQuaGiaLap ketQuaGiaLap(JsonMapper json, byte[] body) {
		JsonNode goc = NhapLieuThanhToan.docObject(json, body);
		String kq = NhapLieuThanhToan.chuoi(goc.get("ketQua"));
		if ("THANH_CONG".equals(kq)) {
			return KetQuaGiaLap.THANH_CONG;
		}
		if ("THAT_BAI".equals(kq)) {
			return KetQuaGiaLap.THAT_BAI;
		}
		throw ThanhToanLoi
			.duLieuKhongHopLe(List.of(new FieldError("ketQua", "Kết quả phải là THANH_CONG hoặc THAT_BAI")));
	}

	/** Mã yêu cầu trên đường dẫn; sai định dạng thì 404. */
	static String maYeuCau(String raw) {
		String ma = NhapLieuThanhToan.ma(raw);
		if (ma == null || !TT.matcher(ma).matches()) {
			throw ThanhToanLoi.khongThay();
		}
		return ma;
	}

}
