package vn.edu.hust.chungcu.auth.service;

import java.util.List;
import java.util.Optional;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.BoLocChanIp;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Đọc tham số {@code loai}, {@code q} của hai danh sách IP (spec 0032, AC-3). */
final class BoLocIpThamSo {

	private static final int Q_TOI_DA = 100;

	private BoLocIpThamSo() {
	}

	/**
	 * Tham số sai thì thêm lỗi vào {@code loi} (thứ tự loai, q); nơi gọi ném khi
	 * {@code loi} không rỗng nên bộ lọc trả về lúc đó bị bỏ. Không bao giờ lỗi vì nội
	 * dung {@code q}.
	 */
	static BoLocChanIp doc(String loai, String q, List<FieldError> loi) {
		LoaiChanIp locLoai = null;
		if (loai != null && !loai.isEmpty()) {
			locLoai = LoaiChanIp.tu(loai);
			if (locLoai == null) {
				loi.add(new FieldError("loai", "Loại chặn không tồn tại"));
			}
		}
		String tuKhoa = (q != null) ? q.strip() : "";
		if (tuKhoa.length() > Q_TOI_DA) {
			loi.add(new FieldError("q", "Từ khóa tối đa 100 ký tự"));
		}
		if (tuKhoa.isEmpty()) {
			return new BoLocChanIp(locLoai, null, null);
		}
		Optional<String> khoa = KhoaIp.neuLaIp(tuKhoa);
		return new BoLocChanIp(locLoai, khoa.orElse(null), khoa.isPresent() ? null : BoLocChanIp.mauChuoiCon(tuKhoa));
	}

}
