package vn.edu.hust.chungcu.hotro.service;

import java.time.Instant;
import java.util.List;

/**
 * Sự kiện phiếu mới đã ghi, phát trong transaction tạo phiếu (spec 0038, AC-4). Không
 * mang mô tả chi tiết; người nhận đã tìm sẵn nên listener không đọc DB.
 */
public record PhieuHoTroDaGui(String maTicket, String maCanHo, String phanLoaiSuCo, String tieuDe, Instant thoiGianGui,
		List<String> emailNguoiNhan) {

	public PhieuHoTroDaGui {
		emailNguoiNhan = List.copyOf(emailNguoiNhan);
	}

	@Override
	public String toString() {
		return "PhieuHoTroDaGui[maTicket=" + this.maTicket + "]";
	}

}
