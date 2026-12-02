package vn.edu.hust.chungcu.thanhtoan.service;

import java.time.Instant;
import vn.edu.hust.chungcu.thanhtoan.repository.YeuCauCongGhi;

/**
 * Trạng thái yêu cầu hiển thị (spec 0028, thuật ngữ): {@code 'Hết hạn'} khi cột là
 * {@code 'Chờ thanh toán'} mà đã quá hạn, ngược lại bằng cột.
 */
final class TrangThaiHienThi {

	private TrangThaiHienThi() {
	}

	static String cua(YeuCauCongGhi.DongYeuCau d, Instant bayGio) {
		boolean quaHan = "Chờ thanh toán".equals(d.trangThai()) && !d.hetHanLuc().isAfter(bayGio);
		return quaHan ? "Hết hạn" : d.trangThai();
	}

}
