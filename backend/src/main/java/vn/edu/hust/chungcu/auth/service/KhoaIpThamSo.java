package vn.edu.hust.chungcu.auth.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Kiểm {@code loai} và {@code khoaIp} cho hai thao tác ghi trên trang IP bị chặn (spec
 * 0032, AC-6; spec 0034, AC-4), trước mọi câu SQL.
 */
final class KhoaIpThamSo {

	private static final int KHOA_IP_TOI_DA = 45;

	/** Cùng regex với CHECK của cột {@code khoa_ip} (V31, V32). */
	private static final Pattern KHOA_IP = Pattern.compile("^([0-9]{1,3}(\\.[0-9]{1,3}){3}|[0-9a-f:]+/64)$");

	private KhoaIpThamSo() {
	}

	/** Trả loại đã đọc; sai thì ném lỗi gom theo thứ tự {@code loai}, {@code khoaIp}. */
	static LoaiChanIp kiem(String loai, String khoaIp) {
		LoaiChanIp loaiChan = LoaiChanIp.tu(loai);
		List<FieldError> loi = new ArrayList<>();
		if (loaiChan == null) {
			loi.add(new FieldError("loai", "Loại chặn không tồn tại"));
		}
		if (khoaIp == null || khoaIp.isEmpty()) {
			loi.add(new FieldError("khoaIp", "Khóa IP không được để trống"));
		}
		else if (khoaIp.length() > KHOA_IP_TOI_DA) {
			loi.add(new FieldError("khoaIp", "Khóa IP tối đa 45 ký tự"));
		}
		else if (!KHOA_IP.matcher(khoaIp).matches()) {
			loi.add(new FieldError("khoaIp", "Khóa IP không đúng định dạng"));
		}
		if (!loi.isEmpty()) {
			throw TaiKhoanLoi.duLieuKhongHopLe(loi);
		}
		return loaiChan;
	}

}
