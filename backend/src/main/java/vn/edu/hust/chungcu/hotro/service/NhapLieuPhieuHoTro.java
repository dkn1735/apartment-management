package vn.edu.hust.chungcu.hotro.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.hotro.dto.GuiPhieuHoTroRequest;

/**
 * Đọc dữ liệu nhập của phiếu hỗ trợ (spec 0038, AC-2). Chuỗi chỉ nhận từ chuỗi JSON, đổi
 * về NFC và cắt khoảng trắng hai đầu; xuống dòng bên trong mô tả được giữ nguyên. Độ dài
 * đếm theo code point.
 */
final class NhapLieuPhieuHoTro {

	private static final Pattern MA_TICKET = Pattern.compile("^TK[0-9]{8}$");

	private static final Pattern MA_TEP = Pattern.compile("^TLT[0-9]{8}$");

	private static final Pattern MA_TEP_DINH_KEM = Pattern.compile("^TEP[0-9]{8}$");

	private static final String TRUONG_TEP = "maTepDinhKem";

	private static final int TOI_DA_TEP = 5;

	private NhapLieuPhieuHoTro() {
	}

	/** Phiếu đã chuẩn hóa; {@code viTri} có thể null. */
	record GuiPhieu(String maCanHo, String phanLoaiSuCo, String tieuDe, String moTaChiTiet, String viTri,
			List<String> maTepDinhKem) {
	}

	/**
	 * Thứ tự mục lỗi: maCanHo, phanLoaiSuCo, tieuDe, moTaChiTiet, viTri; sai thì ném 400.
	 */
	static GuiPhieu guiPhieu(GuiPhieuHoTroRequest request) {
		List<FieldError> loi = new ArrayList<>();
		String maCanHo = chuoi(request.maCanHo());
		if (maCanHo == null || maCanHo.isEmpty()) {
			loi.add(new FieldError("maCanHo", "Vui lòng chọn căn hộ"));
		}
		String phanLoai = chuoi(request.phanLoaiSuCo());
		if (phanLoai == null || !GiaTriPhieuHoTro.PHAN_LOAI.contains(phanLoai)) {
			loi.add(new FieldError("phanLoaiSuCo", "Vui lòng chọn phân loại hợp lệ"));
		}
		String tieuDe = batBuoc(request.tieuDe(), "tieuDe", 5, 200, "Vui lòng nhập tiêu đề",
				"Tiêu đề dài từ 5 đến 200 ký tự", loi);
		String moTa = batBuoc(request.moTaChiTiet(), "moTaChiTiet", 10, 4000, "Vui lòng nhập mô tả",
				"Mô tả dài từ 10 đến 4000 ký tự", loi);
		String viTri = tuyChon(request.viTri(), "viTri", 200, "Vị trí dài tối đa 200 ký tự", loi);
		List<String> maTep = maTepDinhKem(request.maTepDinhKem(), loi);
		if (!loi.isEmpty()) {
			throw PhieuHoTroLoi.duLieuKhongHopLe(loi);
		}
		return new GuiPhieu(maCanHo.toUpperCase(Locale.ROOT), phanLoai, tieuDe, moTa, viTri, maTep);
	}

	/** Mã {@code TLT} trên đường dẫn xóa tệp chưa gắn; sai dạng thì {@code null}. */
	static String maTepChuaGan(String raw) {
		return khop(raw, MA_TEP);
	}

	/** Mã {@code TEP} của tệp đính kèm trên đường dẫn xem; sai dạng thì {@code null}. */
	static String maTepDinhKemTrenDuong(String raw) {
		return khop(raw, MA_TEP_DINH_KEM);
	}

	private static String khop(String raw, Pattern mau) {
		if (raw == null) {
			return null;
		}
		String ma = nfc(raw).toUpperCase(Locale.ROOT);
		return mau.matcher(ma).matches() ? ma : null;
	}

	/** Mã phiếu trên đường dẫn; sai dạng {@code TK} + 8 số thì {@code null}. */
	static String maTicket(String raw) {
		if (raw == null) {
			return null;
		}
		String ma = nfc(raw).toUpperCase(Locale.ROOT);
		return MA_TICKET.matcher(ma).matches() ? ma : null;
	}

	/**
	 * Mã căn hoặc trạng thái trên query: NFC, cắt khoảng trắng; rỗng thì {@code null}.
	 */
	static String thamSo(String raw) {
		if (raw == null) {
			return null;
		}
		String value = nfc(raw);
		return value.isEmpty() ? null : value;
	}

	static String maCanHoLoc(String raw) {
		String value = thamSo(raw);
		return (value != null) ? value.toUpperCase(Locale.ROOT) : null;
	}

	/**
	 * Danh sách mã {@code TLT} (spec 0039, AC-7): một mục lỗi ở {@code maTepDinhKem},
	 * dừng ở luật đầu tiên sai. Vắng, null hoặc rỗng là không có tệp.
	 */
	private static List<String> maTepDinhKem(JsonNode raw, List<FieldError> loi) {
		if (raw == null || raw.isNull() || raw.isMissingNode()) {
			return List.of();
		}
		if (!raw.isArray()) {
			loi.add(new FieldError(TRUONG_TEP, "Danh sách tệp đính kèm không hợp lệ"));
			return List.of();
		}
		if (raw.size() > TOI_DA_TEP) {
			loi.add(new FieldError(TRUONG_TEP, "Mỗi phiếu đính tối đa 5 tệp"));
			return List.of();
		}
		List<String> ma = new ArrayList<>();
		for (JsonNode phanTu : raw) {
			String value = chuoi(phanTu);
			if (value == null || !MA_TEP.matcher(value).matches()) {
				loi.add(new FieldError(TRUONG_TEP, "Mã tệp không hợp lệ"));
				return List.of();
			}
			ma.add(value);
		}
		if (new HashSet<>(ma).size() != ma.size()) {
			loi.add(new FieldError(TRUONG_TEP, "Tệp đính kèm bị trùng"));
			return List.of();
		}
		return List.copyOf(ma);
	}

	private static String batBuoc(JsonNode raw, String truong, int toiThieu, int toiDa, String cauThieu,
			String cauDoDai, List<FieldError> loi) {
		String value = chuoi(raw);
		if (value == null || value.isEmpty()) {
			loi.add(new FieldError(truong, cauThieu));
			return null;
		}
		int dai = value.codePointCount(0, value.length());
		if (dai < toiThieu || dai > toiDa) {
			loi.add(new FieldError(truong, cauDoDai));
			return null;
		}
		return value;
	}

	private static String tuyChon(JsonNode raw, String truong, int toiDa, String cauSai, List<FieldError> loi) {
		if (raw == null || raw.isNull() || raw.isMissingNode()) {
			return null;
		}
		String value = chuoi(raw);
		if (value == null || value.codePointCount(0, value.length()) > toiDa) {
			loi.add(new FieldError(truong, cauSai));
			return null;
		}
		return value.isEmpty() ? null : value;
	}

	private static String chuoi(JsonNode raw) {
		return (raw != null && raw.isString()) ? nfc(raw.stringValue()) : null;
	}

	private static String nfc(String raw) {
		return Normalizer.normalize(raw, Normalizer.Form.NFC).strip();
	}

}
