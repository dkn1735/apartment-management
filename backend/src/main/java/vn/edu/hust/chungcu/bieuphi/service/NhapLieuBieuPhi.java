package vn.edu.hust.chungcu.bieuphi.service;

import static vn.edu.hust.chungcu.bieuphi.service.GiaTriNhap.chuoi;
import static vn.edu.hust.chungcu.bieuphi.service.GiaTriNhap.vang;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Đọc dữ liệu nhập của biểu phí (spec 0023, AC-6, AC-8). Giới hạn là hằng số của lớp này,
 * không cấu hình.
 */
final class NhapLieuBieuPhi {

	static final int THANG_TRUOC_TOI_DA = 24;

	static final int VAN_BAN_TOI_DA = 500;

	private static final Pattern THANG = Pattern.compile("^[0-9]{4}-(0[1-9]|1[0-2])$");

	private static final Pattern MA_BIEU_PHI = Pattern.compile("^BP[0-9]{8}$");

	private NhapLieuBieuPhi() {
	}

	/** Yêu cầu ban hành đã chuẩn hóa; {@code donGia} null với điện và nước. */
	record BanHanh(KhoanBieuPhi khoan, YearMonth thang, Long donGia, List<NhapLieuBacGia.Bac> bac, String canCu) {
	}

	/**
	 * Body phải là một object JSON; rỗng, hỏng, mảng hay giá trị đơn đều là 400 không mục
	 * lỗi.
	 */
	static JsonNode docObject(JsonMapper json, byte[] body) {
		if (body == null || body.length == 0) {
			throw BieuPhiLoi.bodyKhongHopLe();
		}
		try {
			JsonNode cay = json.readTree(body);
			if (cay == null || !cay.isObject()) {
				throw BieuPhiLoi.bodyKhongHopLe();
			}
			return cay;
		}
		catch (JacksonException ex) {
			throw BieuPhiLoi.bodyKhongHopLe();
		}
	}

	/**
	 * Thứ tự mục lỗi của AC-6: khoan, thangHieuLuc, donGia, bacGia, canCu; sai thì ném
	 * 400.
	 */
	static BanHanh banHanh(JsonNode body, YearMonth thangHienTai) {
		List<FieldError> loi = new ArrayList<>();
		KhoanBieuPhi khoan = khoan(body.get("khoan"), loi);
		YearMonth thang = thang(body.get("thangHieuLuc"), thangHienTai, loi);
		Long donGia = null;
		List<NhapLieuBacGia.Bac> bac = List.of();
		if (khoan != null) {
			JsonNode giaRaw = body.get("donGia");
			JsonNode bacRaw = body.get("bacGia");
			if (khoan.theoBacGia()) {
				if (!vang(giaRaw)) {
					loi.add(new FieldError("donGia", "Điện, nước nhập giá theo bậc"));
				}
				bac = NhapLieuBacGia.doc(bacRaw, loi);
			}
			else {
				donGia = GiaTriNhap.donGia(giaRaw, "donGia", loi);
				if (!vang(bacRaw)) {
					loi.add(new FieldError("bacGia", "Khoản phí này không dùng bậc giá"));
				}
			}
		}
		String canCu = vanBan(body.get("canCu"), "canCu", "Căn cứ không hợp lệ", "Căn cứ tối đa 500 ký tự", loi);
		if (!loi.isEmpty()) {
			throw BieuPhiLoi.duLieuKhongHopLe(loi);
		}
		return new BanHanh(khoan, thang, donGia, bac, canCu);
	}

	/** Lý do hủy (AC-8 bước 2); sai thì ném 400. */
	static String lyDoHuy(JsonNode body) {
		JsonNode raw = body.get("lyDo");
		String cau = null;
		String lyDo = chuoi(raw);
		if (vang(raw) || "".equals(lyDo)) {
			cau = "Vui lòng nhập lý do hủy";
		}
		else if (lyDo == null) {
			cau = "Lý do không hợp lệ";
		}
		else if (GiaTriNhap.quaDai(lyDo, VAN_BAN_TOI_DA)) {
			cau = "Lý do tối đa 500 ký tự";
		}
		if (cau != null) {
			throw BieuPhiLoi.duLieuKhongHopLe(List.of(new FieldError("lyDo", cau)));
		}
		return lyDo;
	}

	/** Mã trên đường dẫn: NFC, cắt, viết hoa; sai mẫu thì {@code null}. */
	static String maBieuPhi(String raw) {
		String ma = (raw != null) ? GiaTriNhap.nfc(raw).toUpperCase(Locale.ROOT) : "";
		return MA_BIEU_PHI.matcher(ma).matches() ? ma : null;
	}

	/** Khoản từ tên hằng (NFC, cắt, viết hoa); sai thì {@code null}. */
	static KhoanBieuPhi khoanTuTen(String ten) {
		try {
			return KhoanBieuPhi.valueOf(GiaTriNhap.nfc(ten).toUpperCase(Locale.ROOT));
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

	private static KhoanBieuPhi khoan(JsonNode raw, List<FieldError> loi) {
		String ten = chuoi(raw);
		if (vang(raw) || "".equals(ten)) {
			loi.add(new FieldError("khoan", "Vui lòng chọn khoản phí"));
			return null;
		}
		KhoanBieuPhi khoan = (ten != null) ? khoanTuTen(ten) : null;
		if (khoan == null) {
			loi.add(new FieldError("khoan", "Khoản phí không hợp lệ"));
		}
		return khoan;
	}

	private static YearMonth thang(JsonNode raw, YearMonth thangHienTai, List<FieldError> loi) {
		String value = chuoi(raw);
		if (vang(raw) || "".equals(value)) {
			loi.add(new FieldError("thangHieuLuc", "Vui lòng chọn tháng bắt đầu hiệu lực"));
			return null;
		}
		if (value == null || !THANG.matcher(value).matches()) {
			loi.add(new FieldError("thangHieuLuc", "Tháng hiệu lực không hợp lệ"));
			return null;
		}
		YearMonth thang = YearMonth.parse(value);
		if (thang.isAfter(thangHienTai.plusMonths(THANG_TRUOC_TOI_DA))) {
			loi.add(new FieldError("thangHieuLuc", "Chỉ ban hành trước tối đa 24 tháng"));
			return null;
		}
		return thang;
	}

	/** Văn bản tùy chọn; chỉ gồm khoảng trắng thì {@code null}. */
	private static String vanBan(JsonNode raw, String truong, String cauSai, String cauDai, List<FieldError> loi) {
		if (vang(raw)) {
			return null;
		}
		String value = chuoi(raw);
		if (value == null) {
			loi.add(new FieldError(truong, cauSai));
			return null;
		}
		if (GiaTriNhap.quaDai(value, VAN_BAN_TOI_DA)) {
			loi.add(new FieldError(truong, cauDai));
			return null;
		}
		return value.isEmpty() ? null : value;
	}

}
