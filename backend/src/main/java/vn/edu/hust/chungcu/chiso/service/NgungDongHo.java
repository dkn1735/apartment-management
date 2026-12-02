package vn.edu.hust.chungcu.chiso.service;

import java.time.YearMonth;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.chiso.repository.DongHoGhi;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;

/**
 * Bước ngừng dùng chung của ngừng và thay (spec 0017, AC-11, AC-12): kiểm 409, 422 rồi
 * ghi. Gọi trong transaction, sau khi đã khóa dòng.
 */
@Component
class NgungDongHo {

	private final DongHoQuery query;

	private final DongHoGhi ghi;

	private final KhoaTinhPhi khoaTinhPhi;

	NgungDongHo(DongHoQuery query, DongHoGhi ghi, KhoaTinhPhi khoaTinhPhi) {
		this.query = query;
		this.ghi = ghi;
		this.khoaTinhPhi = khoaTinhPhi;
	}

	/**
	 * @param truongNgay tên trường ngày trong request, để gắn lỗi AC-20 vào đúng ô
	 */
	void ngung(DongHoDong dong, NhapLieuDongHo.Ngung ngung, NguoiGhi.PhienGhi phien, String truongNgay) {
		if (!GiaTriDongHo.DANG_HOAT_DONG.equals(dong.trangThai())) {
			throw DongHoLoi.daNgung();
		}
		if (ngung.ngayNgung().isBefore(dong.ngayLapDat())) {
			throw DongHoLoi.ngayKhongHopLe("Ngày ngừng không được trước ngày lắp đặt");
		}
		String thang = YearMonth.from(ngung.ngayNgung()).toString();
		if (this.query.kyLonNhat(dong.maDongHo()).filter(ky -> thang.compareTo(ky) < 0).isPresent()) {
			throw DongHoLoi.ngayKhongHopLe("Ngày ngừng không được sớm hơn tháng của bản ghi chỉ số mới nhất");
		}
		if (ngung.chiSoCuoi() != null && ngung.chiSoCuoi().compareTo(dong.chiSoGanNhat()) < 0) {
			throw DongHoLoi.chiSoCuoiNhoHon(dong.chiSoGanNhat());
		}
		if (dong.maCanHo() != null
				&& this.khoaTinhPhi.canHoDaCoThongBao(dong.maCanHo(), YearMonth.from(ngung.ngayNgung()))) {
			throw DongHoLoi.kyDaTinhPhi(YearMonth.from(ngung.ngayNgung()), truongNgay);
		}
		this.ghi.ngung(dong.maDongHo(), ngung.ngayNgung(), ngung.chiSoCuoi(), ngung.lyDo(), phien.maNvbql(),
				phien.bayGio());
	}

}
