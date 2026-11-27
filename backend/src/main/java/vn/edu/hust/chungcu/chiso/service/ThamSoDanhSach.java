package vn.edu.hust.chungcu.chiso.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Tham số của {@code GET /api/v1/meters} đã kiểm (spec 0017, AC-3). Chuỗi rỗng coi như
 * không gửi; mọi giá trị sai gộp vào một 400.
 */
record ThamSoDanhSach(String maToaNha, String loaiDongHo, String noiLap, List<String> trangThaiDongHo,
		String trangThaiGhi, String q, TrangYeuCau trang) {

	static final String CAN_HO = "CAN_HO";

	static final String KHU_VUC = "KHU_VUC";

	private static final int TU_KHOA_TOI_DA = 100;

	static ThamSoDanhSach tu(BoLocYeuCau yeuCau) {
		List<FieldError> loi = new ArrayList<>();
		String loai = chon(yeuCau.loaiDongHo(), "loaiDongHo", GiaTriDongHo.LOAI, loi);
		String noiLap = chon(yeuCau.noiLap(), "noiLap", List.of(CAN_HO, KHU_VUC), loi);
		List<String> trangThai = trangThai(yeuCau.trangThaiDongHo(), loi);
		String tinhTrang = chon(yeuCau.tinhTrangKy(), "tinhTrangKy", List.copyOf(GiaTriDongHo.TRANG_THAI_GHI.keySet()),
				loi);
		String q = gon(yeuCau.q());
		if (q != null && q.codePointCount(0, q.length()) > TU_KHOA_TOI_DA) {
			loi.add(new FieldError("q", "Từ khóa tối đa 100 ký tự"));
		}
		TrangYeuCau trang = TrangYeuCau.tu(yeuCau.page(), yeuCau.size(), yeuCau.sort(), DongHoQuery.TRUONG_SAP_XEP,
				"noiLap,asc", loi);
		if (!loi.isEmpty()) {
			throw DongHoLoi.duLieuKhongHopLe(loi);
		}
		String toa = gon(yeuCau.maToaNha());
		return new ThamSoDanhSach((toa != null) ? toa.toUpperCase(Locale.ROOT) : null, loai, noiLap, trangThai,
				(tinhTrang != null) ? GiaTriDongHo.TRANG_THAI_GHI.get(tinhTrang) : null, q, trang);
	}

	private static List<String> trangThai(List<String> raw, List<FieldError> loi) {
		List<String> gui = (raw != null) ? raw.stream().map(ThamSoDanhSach::gon).filter(Objects::nonNull).toList()
				: List.of();
		if (gui.isEmpty()) {
			return List.of(GiaTriDongHo.DANG_HOAT_DONG);
		}
		if (!GiaTriDongHo.TRANG_THAI.containsAll(gui)) {
			loi.add(new FieldError("trangThaiDongHo", "Giá trị không hợp lệ"));
		}
		return gui;
	}

	private static String chon(String raw, String truong, List<String> hopLe, List<FieldError> loi) {
		String value = gon(raw);
		if (value != null && !hopLe.contains(value)) {
			loi.add(new FieldError(truong, "Giá trị không hợp lệ"));
			return null;
		}
		return value;
	}

	private static String gon(String raw) {
		if (raw == null) {
			return null;
		}
		String value = DocTruong.nfc(raw);
		return value.isEmpty() ? null : value;
	}

}
