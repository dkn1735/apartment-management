package vn.edu.hust.chungcu.chiso.service;

import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;

/**
 * Tìm đồng hồ cần ghi, kiểm phạm vi rồi khóa theo thứ tự: dòng căn trước, dòng đồng hồ
 * sau (spec 0017, Key invariants).
 */
@Component
class KhoaDongHo {

	/** Dòng đồng hồ đọc dưới khóa, kèm nơi lắp. */
	record DaKhoa(DongHoDong dong, NoiLap noiLap) {
	}

	private final DongHoQuery query;

	private final TraNoiLap traNoiLap;

	KhoaDongHo(DongHoQuery query, TraNoiLap traNoiLap) {
		this.query = query;
		this.traNoiLap = traNoiLap;
	}

	/** 404 khi mã sai, không có hoặc ngoài tòa phạm vi. Gọi trong transaction. */
	DaKhoa khoa(PhamViTruyCap phamVi, String meterId, String ky) {
		String ma = NhapLieuDongHo.maDongHo(meterId);
		if (ma == null) {
			throw DongHoLoi.khongThay();
		}
		// Đọc chưa khóa chỉ để biết nơi lắp; nơi lắp không bao giờ đổi
		DongHoDong chuaKhoa = this.query.cua(ma, ky).orElseThrow(DongHoLoi::khongThay);
		NoiLap noiLap = this.traNoiLap.trongPhamVi(phamVi, chuaKhoa.maCanHo(), chuaKhoa.maKhuVuc());
		this.traNoiLap.khoaCanHo(chuaKhoa.maCanHo());
		if (!this.query.khoaDong(ma)) {
			throw DongHoLoi.khongThay();
		}
		return new DaKhoa(this.query.cua(ma, ky).orElseThrow(DongHoLoi::khongThay), noiLap);
	}

}
