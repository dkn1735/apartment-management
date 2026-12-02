package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Đọc và kiểm body của các thao tác ghi thanh toán (spec 0027, AC-2, AC-6, AC-8, AC-12).
 * Body nhận thô để mọi body sai đều ra 400 {@code VALIDATION_FAILED} và để thứ tự 403
 * trước 400 do service giữ. Chuỗi đổi NFC và cắt khoảng trắng; lỗi gộp một lần.
 */
final class NhapLieuThanhToan {

	static final int DONG_TOI_DA = 12;

	static final long TIEN_TOI_DA = 999_999_999_999L;

	static final int GHI_CHU_TOI_DA = 500;

	private static final Pattern TBP = Pattern.compile("^TBP[0-9]{8}$");

	private static final Pattern PT = Pattern.compile("^PT[0-9]{8}$");

	private static final Pattern GD = Pattern.compile("^GD[0-9]{8}$");

	private static final Pattern KY = Pattern.compile("^[0-9]{4}-(0[1-9]|1[0-2])$");

	/** Một dòng đã kiểm của phiếu. */
	record Dong(String maThongBaoPhi, BigDecimal soTien) {
	}

	/** Phiếu đã kiểm. */
	record LapPhieu(UUID khoaYeuCau, String maCanHo, String maCuDan, List<Dong> dong) {
	}

	/** Bộ lọc chạy đối soát; mọi trường {@code null} là không lọc. */
	record BoLocChay(String kyTinhPhi, String maToaNha, String soPhieu) {
	}

	/** Xác nhận đã kiểm. */
	record XacNhan(String ketQuaDaXem, String ghiChu) {
	}

	private NhapLieuThanhToan() {
	}

	static LapPhieu lapPhieu(JsonMapper json, byte[] body) {
		JsonNode goc = docObject(json, body);
		List<FieldError> loi = new ArrayList<>();
		UUID khoa = khoa(chuoi(goc.get("khoaYeuCau")), loi);
		String maCanHo = batBuoc("maCanHo", ma(chuoi(goc.get("maCanHo"))), "Vui lòng nhập mã căn hộ", loi);
		String maCuDan = batBuoc("maCuDan", ma(chuoi(goc.get("maCuDan"))), "Vui lòng chọn người nộp", loi);
		List<Dong> dong = dong(goc.get("dong"), loi);
		if (!loi.isEmpty()) {
			throw ThanhToanLoi.duLieuKhongHopLe(loi);
		}
		return new LapPhieu(khoa, maCanHo, maCuDan, dong);
	}

	/** Body vắng hoặc rỗng là không lọc. */
	static BoLocChay chay(JsonMapper json, byte[] body) {
		if (body == null || body.length == 0) {
			return new BoLocChay(null, null, null);
		}
		JsonNode goc = docObject(json, body);
		List<FieldError> loi = new ArrayList<>();
		String ky = chuoi(goc.get("kyTinhPhi"));
		if (ky != null && !KY.matcher(ky).matches()) {
			loi.add(new FieldError("kyTinhPhi", "Kỳ tính phí phải có dạng YYYY-MM"));
		}
		String soPhieu = ma(chuoi(goc.get("soPhieu")));
		if (soPhieu != null && !PT.matcher(soPhieu).matches()) {
			loi.add(new FieldError("soPhieu", "Số phiếu không hợp lệ"));
		}
		if (!loi.isEmpty()) {
			throw ThanhToanLoi.duLieuKhongHopLe(loi);
		}
		return new BoLocChay(ky, ma(chuoi(goc.get("maToaNha"))), soPhieu);
	}

	static XacNhan xacNhan(JsonMapper json, byte[] body) {
		JsonNode goc = docObject(json, body);
		List<FieldError> loi = new ArrayList<>();
		String kq = chuoi(goc.get("ketQuaDaXem"));
		if (!PhanLoaiGiaoDich.KHOP.equals(kq) && !PhanLoaiGiaoDich.CHENH_LECH.equals(kq)) {
			loi.add(new FieldError("ketQuaDaXem", "Kết quả đối soát không hợp lệ"));
		}
		String ghiChu = chuoi(goc.get("ghiChu"));
		if (ghiChu != null && ghiChu.length() > GHI_CHU_TOI_DA) {
			loi.add(new FieldError("ghiChu", "Ghi chú tối đa " + GHI_CHU_TOI_DA + " ký tự"));
		}
		else if (ghiChu == null && PhanLoaiGiaoDich.CHENH_LECH.equals(kq)) {
			loi.add(new FieldError("ghiChu", "Vui lòng nhập ghi chú khi xác nhận chênh lệch"));
		}
		if (!loi.isEmpty()) {
			throw ThanhToanLoi.duLieuKhongHopLe(loi);
		}
		return new XacNhan(kq, ghiChu);
	}

	static String lyDoHuy(JsonMapper json, byte[] body) {
		JsonNode goc = docObject(json, body);
		String lyDo = chuoi(goc.get("lyDo"));
		List<FieldError> loi = new ArrayList<>();
		if (lyDo == null) {
			loi.add(new FieldError("lyDo", "Vui lòng nhập lý do hủy"));
		}
		else if (lyDo.length() > GHI_CHU_TOI_DA) {
			loi.add(new FieldError("lyDo", "Lý do tối đa " + GHI_CHU_TOI_DA + " ký tự"));
		}
		if (!loi.isEmpty()) {
			throw ThanhToanLoi.duLieuKhongHopLe(loi);
		}
		return lyDo;
	}

	/** Mã giao dịch trên đường dẫn; sai định dạng thì 404. */
	static String maGiaoDich(String raw) {
		String ma = ma(raw);
		if (ma == null || !GD.matcher(ma).matches()) {
			throw ThanhToanLoi.khongThay();
		}
		return ma;
	}

	/** Số phiếu trên đường dẫn; sai định dạng thì 404. */
	static String soPhieuDuongDan(String raw) {
		String ma = ma(raw);
		if (ma == null || !PT.matcher(ma).matches()) {
			throw ThanhToanLoi.khongThay();
		}
		return ma;
	}

	/** Đổi NFC, cắt; rỗng tính như vắng. */
	static String chuoiThuong(String raw) {
		if (raw == null) {
			return null;
		}
		String s = Normalizer.normalize(raw, Normalizer.Form.NFC).strip();
		return s.isEmpty() ? null : s;
	}

	/**
	 * Mã nghiệp vụ: như {@link #chuoiThuong} rồi viết hoa {@code Locale.ROOT}, như 0024.
	 */
	static String ma(String raw) {
		String s = chuoiThuong(raw);
		return (s == null) ? null : s.toUpperCase(Locale.ROOT);
	}

	static boolean dungSoPhieu(String soPhieu) {
		return PT.matcher(soPhieu).matches();
	}

	private static List<Dong> dong(JsonNode node, List<FieldError> loi) {
		List<Dong> dong = new ArrayList<>();
		if (node == null || !node.isArray() || node.isEmpty() || node.size() > DONG_TOI_DA) {
			loi.add(new FieldError("dong", "Phiếu thu cần từ 1 đến " + DONG_TOI_DA + " dòng"));
			return dong;
		}
		Set<String> daCo = new HashSet<>();
		for (int i = 0; i < node.size(); i++) {
			JsonNode d = node.get(i);
			String ma = (d == null) ? null : ma(chuoi(d.get("maThongBaoPhi")));
			if (ma == null || !TBP.matcher(ma).matches()) {
				loi.add(new FieldError("dong[" + i + "].maThongBaoPhi", "Mã thông báo phí không hợp lệ"));
			}
			else if (!daCo.add(ma)) {
				loi.add(new FieldError("dong[" + i + "].maThongBaoPhi", "Thông báo phí bị lặp trong phiếu"));
			}
			JsonNode tien = (d == null) ? null : d.get("soTien");
			boolean dung = tien != null && tien.isIntegralNumber() && tien.canConvertToLong() && tien.asLong() >= 1
					&& tien.asLong() <= TIEN_TOI_DA;
			if (!dung) {
				loi.add(new FieldError("dong[" + i + "].soTien", "Số tiền phải là số nguyên từ 1 đến " + TIEN_TOI_DA));
			}
			dong.add(new Dong(ma, dung ? BigDecimal.valueOf(tien.asLong()) : BigDecimal.ZERO));
		}
		return dong;
	}

	private static UUID khoa(String raw, List<FieldError> loi) {
		try {
			if (raw != null) {
				return UUID.fromString(raw);
			}
		}
		catch (IllegalArgumentException ex) {
			// rơi xuống báo lỗi bên dưới
		}
		loi.add(new FieldError("khoaYeuCau", "Khóa yêu cầu phải là UUID"));
		return null;
	}

	private static String batBuoc(String truong, String gia, String cau, List<FieldError> loi) {
		if (gia == null) {
			loi.add(new FieldError(truong, cau));
		}
		return gia;
	}

	/** Giá trị không phải chuỗi (số, object) được coi là sai định dạng. */
	private static String chuoi(JsonNode node) {
		if (node == null || node.isNull()) {
			return null;
		}
		return chuoiThuong(node.isString() ? node.asString() : node.toString());
	}

	/** Body phải là object JSON. */
	private static JsonNode docObject(JsonMapper json, byte[] body) {
		if (body == null || body.length == 0) {
			throw ThanhToanLoi.duLieuKhongHopLe(List.of());
		}
		try {
			JsonNode cay = json.readTree(body);
			if (cay == null || !cay.isObject()) {
				throw ThanhToanLoi.duLieuKhongHopLe(List.of());
			}
			return cay;
		}
		catch (JacksonException ex) {
			throw ThanhToanLoi.duLieuKhongHopLe(List.of());
		}
	}

}
