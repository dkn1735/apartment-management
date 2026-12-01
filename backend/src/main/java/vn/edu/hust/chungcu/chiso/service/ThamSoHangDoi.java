package vn.edu.hust.chungcu.chiso.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import vn.edu.hust.chungcu.chiso.repository.BanGhiHangDoiQuery;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Tham số của hàng đợi đã kiểm (spec 0019, AC-5). Chuỗi rỗng coi như không gửi; mọi giá
 * trị sai gộp vào một 400.
 */
record ThamSoHangDoi(List<String> trangThaiGhi, String maToaNha, String loaiDongHo, String kyGhiChiSo, boolean conLoi,
		String q, TrangYeuCau trang) {

	private static final List<String> TRANG_THAI = List.of(PhanLoaiChiSo.CHO_XAC_MINH, PhanLoaiChiSo.DONG_HO_LOI);

	private static final Pattern KY = Pattern.compile("^[0-9]{4}-(0[1-9]|1[0-2])$");

	private static final int TU_KHOA_TOI_DA = 100;

	static ThamSoHangDoi tu(BoLocHangDoiYeuCau yeuCau) {
		List<FieldError> loi = new ArrayList<>();
		List<String> trangThai = trangThai(yeuCau.trangThaiGhi(), loi);
		String loai = gon(yeuCau.loaiDongHo());
		if (loai != null && !GiaTriDongHo.LOAI.contains(loai)) {
			loi.add(new FieldError("loaiDongHo", "Giá trị không hợp lệ"));
		}
		String ky = gon(yeuCau.kyGhiChiSo());
		if (ky != null && !KY.matcher(ky).matches()) {
			loi.add(new FieldError("kyGhiChiSo", "Kỳ ghi không hợp lệ"));
		}
		String conLoi = gon(yeuCau.conLoi());
		if (conLoi != null && !"true".equals(conLoi) && !"false".equals(conLoi)) {
			loi.add(new FieldError("conLoi", "Giá trị không hợp lệ"));
		}
		String q = gon(yeuCau.q());
		if (q != null && q.codePointCount(0, q.length()) > TU_KHOA_TOI_DA) {
			loi.add(new FieldError("q", "Từ khóa tối đa 100 ký tự"));
		}
		TrangYeuCau trang = TrangYeuCau.tu(yeuCau.page(), yeuCau.size(), yeuCau.sort(),
				BanGhiHangDoiQuery.TRUONG_SAP_XEP, "kyGhiChiSo,asc", loi);
		if (!loi.isEmpty()) {
			throw DongHoLoi.duLieuKhongHopLe(loi);
		}
		String toa = gon(yeuCau.maToaNha());
		return new ThamSoHangDoi(trangThai, (toa != null) ? toa.toUpperCase(Locale.ROOT) : null, loai, ky,
				"true".equals(conLoi), q, trang);
	}

	private static List<String> trangThai(List<String> raw, List<FieldError> loi) {
		List<String> gui = (raw != null)
				? raw.stream().map(ThamSoHangDoi::gon).filter(Objects::nonNull).distinct().toList() : List.of();
		if (gui.isEmpty()) {
			return List.of(PhanLoaiChiSo.CHO_XAC_MINH);
		}
		if (!TRANG_THAI.containsAll(gui)) {
			loi.add(new FieldError("trangThaiGhi", "Giá trị không hợp lệ"));
		}
		return gui;
	}

	private static String gon(String raw) {
		if (raw == null) {
			return null;
		}
		String value = DocTruong.nfc(raw);
		return value.isEmpty() ? null : value;
	}

}
