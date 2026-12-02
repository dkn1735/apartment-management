package vn.edu.hust.chungcu.thongbaophi.service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.thongbaophi.dto.BoLocThongBaoPhi;

/**
 * Đọc và kiểm tham số tra cứu thông báo phí (spec 0025, AC-2). Mọi chuỗi đổi NFC và cắt
 * khoảng trắng; rỗng sau cắt tính như vắng. Lỗi gộp một lần theo thứ tự {@code page},
 * {@code size}, {@code sort}, {@code kyTinhPhi}, {@code trangThaiPhatHanh},
 * {@code trangThaiThanhToan}, {@code q}, {@code cuaToi}.
 */
final class NhapLieuTraCuu {

	static final Set<String> TRUONG_SAP = Set.of("kyTinhPhi", "maCanHo", "tongTienPhaiThu", "duNoConLai",
			"hanThanhToan");

	private static final Set<String> PHAT_HANH = Set.of("Bản nháp", "Đã phát hành", "Gửi thông báo thất bại");

	private static final Set<String> THANH_TOAN = Set.of("Chưa thanh toán", "Đã thanh toán một phần", "Đã thanh toán",
			"Nợ đọng");

	private static final int Q_TOI_DA = 20;

	/** Bộ lọc đã kiểm; {@code ky} và {@code q} {@code null} là không lọc. */
	record BoLoc(String ky, String maToaNha, String q, String[] trangThaiPhatHanh, String[] trangThaiThanhToan,
			boolean cuaToi) {
	}

	private NhapLieuTraCuu() {
	}

	static BoLoc boLoc(BoLocThongBaoPhi tho, List<FieldError> loi) {
		var ky = NhapLieuTinhPhi.ky(chuoi(tho.kyTinhPhi()), false, loi);
		String[] phatHanh = tapTrangThai("trangThaiPhatHanh", tho.trangThaiPhatHanh(), PHAT_HANH,
				"Trạng thái phát hành không hợp lệ", loi);
		String[] thanhToan = tapTrangThai("trangThaiThanhToan", tho.trangThaiThanhToan(), THANH_TOAN,
				"Trạng thái thanh toán không hợp lệ", loi);
		String q = chuoi(tho.q());
		if (q != null && q.length() > Q_TOI_DA) {
			loi.add(new FieldError("q", "Từ khóa mã căn tối đa 20 ký tự"));
		}
		Boolean cuaToi = cuaToi(tho.cuaToi(), loi);
		return new BoLoc((ky == null) ? null : ky.toString(), chuoi(tho.maToaNha()),
				(q == null) ? null : q.toUpperCase(Locale.ROOT), phatHanh, thanhToan, Boolean.TRUE.equals(cuaToi));
	}

	/**
	 * {@code page}, {@code size}, {@code sort} đứng đầu thứ tự lỗi nên gọi trước
	 * {@link #boLoc}.
	 */
	static TrangYeuCau trang(String page, String size, String sort, List<FieldError> loi) {
		return TrangYeuCau.tu(chuoi(page), chuoi(size), chuoi(sort), TRUONG_SAP, "kyTinhPhi,desc", loi);
	}

	/** Dùng cho chi tiết, chỉ có {@code cuaToi}. */
	static boolean cuaToi(String raw) {
		List<FieldError> loi = new ArrayList<>();
		Boolean cuaToi = cuaToi(raw, loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		return Boolean.TRUE.equals(cuaToi);
	}

	static String chuoi(String raw) {
		if (raw == null) {
			return null;
		}
		String s = Normalizer.normalize(raw, Normalizer.Form.NFC).strip();
		return s.isEmpty() ? null : s;
	}

	private static Boolean cuaToi(String raw, List<FieldError> loi) {
		String s = chuoi(raw);
		if (s == null) {
			return false;
		}
		if (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false")) {
			return Boolean.parseBoolean(s);
		}
		loi.add(new FieldError("cuaToi", "Giá trị cuaToi không hợp lệ"));
		return null;
	}

	/** Bỏ phần tử rỗng; một phần tử ngoài tập cho phép thì cả tham số sai. */
	private static String[] tapTrangThai(String ten, List<String> raw, Set<String> hopLe, String cau,
			List<FieldError> loi) {
		List<String> ketQua = new ArrayList<>();
		boolean sai = false;
		for (String phanTu : (raw == null) ? List.<String>of() : raw) {
			String s = chuoi(phanTu);
			if (s == null) {
				continue;
			}
			sai |= !hopLe.contains(s);
			ketQua.add(s);
		}
		if (sai) {
			loi.add(new FieldError(ten, cau));
		}
		return ketQua.toArray(String[]::new);
	}

}
