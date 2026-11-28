package vn.edu.hust.chungcu.chiso.service;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Tham số tổng hợp đã kiểm (spec 0020, AC-5, AC-6). Chuỗi rỗng coi như không gửi; mọi giá
 * trị sai gộp vào một 400. {@code maToaNha} chưa kiểm phạm vi.
 */
record ThamSoTongHop(YearMonth ky, String maToaNha, String loaiDongHo, Set<String> tinhTrang, Boolean coTheTinhLai,
		String q, TrangYeuCau trang) {

	static final String SAP_MA_CAN = "maCanHo";

	static final String SAP_LUONG = "luongTieuThu";

	private static final Pattern KY = Pattern.compile("^[0-9]{4}-(0[1-9]|1[0-2])$");

	private static final int TU_KHOA_TOI_DA = 100;

	static ThamSoTongHop danhSach(BoLocTongHopYeuCau yeuCau, YearMonth kyHienTai) {
		List<FieldError> loi = new ArrayList<>();
		String ky = gon(yeuCau.kyGhiChiSo());
		if (ky == null) {
			loi.add(new FieldError("kyGhiChiSo", "Vui lòng chọn kỳ"));
		}
		YearMonth thang = ky(ky, kyHienTai, loi);
		String loai = gon(yeuCau.loaiDongHo());
		if (loai != null && !GiaTriDongHo.LOAI.contains(loai)) {
			loi.add(new FieldError("loaiDongHo", "Giá trị không hợp lệ"));
		}
		Set<String> tinhTrang = tinhTrang(yeuCau.tinhTrang(), loi);
		String coThe = gon(yeuCau.coTheTinhLai());
		if (coThe != null && !"true".equals(coThe) && !"false".equals(coThe)) {
			loi.add(new FieldError("coTheTinhLai", "Giá trị không hợp lệ"));
		}
		String q = gon(yeuCau.q());
		if (q != null && q.codePointCount(0, q.length()) > TU_KHOA_TOI_DA) {
			loi.add(new FieldError("q", "Từ khóa tối đa 100 ký tự"));
		}
		TrangYeuCau trang = TrangYeuCau.tu(gon(yeuCau.page()), gon(yeuCau.size()), sort(gon(yeuCau.sort())),
				Set.of(SAP_MA_CAN, SAP_LUONG), SAP_MA_CAN + ",asc", loi);
		nemNeuLoi(loi);
		return new ThamSoTongHop(thang, vietHoa(yeuCau.maToaNha()), loai, tinhTrang,
				(coThe != null) ? Boolean.valueOf(coThe) : null, q, trang);
	}

	/** Vắng kỳ thì lấy kỳ liền trước kỳ hiện tại. */
	static ThamSoTongHop tomTat(String kyGhiChiSo, String maToaNha, YearMonth kyHienTai) {
		List<FieldError> loi = new ArrayList<>();
		String ky = gon(kyGhiChiSo);
		YearMonth thang = (ky != null) ? ky(ky, kyHienTai, loi) : kyHienTai.minusMonths(1);
		nemNeuLoi(loi);
		return new ThamSoTongHop(thang, vietHoa(maToaNha), null, Set.of(), null, null, null);
	}

	/** {@code null} khi vắng hoặc sai; lỗi được thêm vào {@code loi}. */
	private static YearMonth ky(String ky, YearMonth kyHienTai, List<FieldError> loi) {
		if (ky == null) {
			return null;
		}
		if (!KY.matcher(ky).matches()) {
			loi.add(new FieldError("kyGhiChiSo", "Kỳ không hợp lệ"));
			return null;
		}
		YearMonth thang = YearMonth.parse(ky);
		if (thang.isAfter(kyHienTai)) {
			loi.add(new FieldError("kyGhiChiSo", "Kỳ không được sau kỳ hiện tại"));
		}
		return thang;
	}

	private static Set<String> tinhTrang(List<String> raw, List<FieldError> loi) {
		Set<String> gui = (raw != null)
				? raw.stream().map(ThamSoTongHop::gon).filter(Objects::nonNull).collect(Collectors.toSet()) : Set.of();
		if (!GiaTriTongHop.TINH_TRANG_DONG.containsAll(gui)) {
			loi.add(new FieldError("tinhTrang", "Giá trị không hợp lệ"));
		}
		return gui;
	}

	/** Vắng chiều là {@code asc}. */
	private static String sort(String sort) {
		return (sort == null || sort.contains(",")) ? sort : sort + ",asc";
	}

	private static String vietHoa(String raw) {
		String value = gon(raw);
		return (value != null) ? value.toUpperCase(Locale.ROOT) : null;
	}

	private static String gon(String raw) {
		if (raw == null) {
			return null;
		}
		String value = DocTruong.nfc(raw);
		return value.isEmpty() ? null : value;
	}

	private static void nemNeuLoi(List<FieldError> loi) {
		if (!loi.isEmpty()) {
			throw DongHoLoi.duLieuKhongHopLe(loi);
		}
	}

}
