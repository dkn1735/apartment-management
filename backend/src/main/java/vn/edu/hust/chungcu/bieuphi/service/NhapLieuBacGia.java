package vn.edu.hust.chungcu.bieuphi.service;

import static vn.edu.hust.chungcu.bieuphi.service.GiaTriNhap.vang;

import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Đọc mảng {@code bacGia} của điện, nước (spec 0023, AC-6). */
final class NhapLieuBacGia {

	static final int SO_BAC_TOI_DA = 10;

	static final int NGUONG_TOI_DA = 100_000;

	private NhapLieuBacGia() {
	}

	/** Một bậc đã kiểm; {@code denMuc} null ở bậc cuối. */
	record Bac(Integer denMuc, long donGia) {
	}

	/**
	 * Thứ tự lỗi: lỗi chung của mảng (dừng kiểm từng bậc), rồi từng bậc theo chỉ số tăng
	 * dần, trong mỗi bậc {@code denMuc} trước {@code donGia}.
	 */
	static List<Bac> doc(JsonNode raw, List<FieldError> loi) {
		if (vang(raw) || (raw.isArray() && raw.size() == 0)) {
			loi.add(new FieldError("bacGia", "Vui lòng nhập ít nhất một bậc giá"));
			return List.of();
		}
		if (!raw.isArray()) {
			loi.add(new FieldError("bacGia", "Bậc giá không hợp lệ"));
			return List.of();
		}
		if (raw.size() > SO_BAC_TOI_DA) {
			loi.add(new FieldError("bacGia", "Tối đa 10 bậc giá"));
			return List.of();
		}
		List<Bac> bac = new ArrayList<>();
		Integer truoc = null;
		for (int i = 0; i < raw.size(); i++) {
			JsonNode muc = raw.get(i);
			int soLoiTruoc = loi.size();
			if (muc == null || !muc.isObject()) {
				loi.add(new FieldError("bacGia[" + i + "]", "Bậc giá không hợp lệ"));
				truoc = null;
				continue;
			}
			Integer denMuc = denMuc(muc.get("denMuc"), i, i == raw.size() - 1, truoc, loi);
			Long donGia = GiaTriNhap.donGia(muc.get("donGia"), "bacGia[" + i + "].donGia", loi);
			truoc = denMuc;
			if (loi.size() == soLoiTruoc) {
				bac.add(new Bac(denMuc, donGia));
			}
		}
		return bac;
	}

	private static Integer denMuc(JsonNode raw, int i, boolean cuoi, Integer truoc, List<FieldError> loi) {
		String truong = "bacGia[" + i + "].denMuc";
		if (cuoi) {
			if (!vang(raw)) {
				loi.add(new FieldError(truong, "Bậc cuối không có ngưỡng trên"));
			}
			return null;
		}
		if (vang(raw)) {
			loi.add(new FieldError(truong, "Vui lòng nhập ngưỡng trên của bậc"));
			return null;
		}
		Long value = GiaTriNhap.soNguyenTrong(raw, 1, NGUONG_TOI_DA);
		if (value == null) {
			loi.add(new FieldError(truong, "Ngưỡng phải là số nguyên từ 1 đến 100.000"));
			return null;
		}
		if (truoc != null && value <= truoc) {
			loi.add(new FieldError(truong, "Ngưỡng phải lớn hơn ngưỡng của bậc trước"));
			return null;
		}
		return value.intValue();
	}

}
