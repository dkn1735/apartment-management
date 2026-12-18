package vn.edu.hust.chungcu.hotro.service;

import java.util.List;

/** Giá trị cố định của phiếu yêu cầu hỗ trợ, khớp CHECK của V7 (spec 0038). */
final class GiaTriPhieuHoTro {

	static final String CHO_TIEP_NHAN = "Chờ tiếp nhận";

	static final String UU_TIEN_MAC_DINH = "Trung bình";

	static final List<String> PHAN_LOAI = List.of("Kỹ thuật", "An ninh", "Vệ sinh", "Dịch vụ");

	/** Sáu giá trị của {@code chk_ticket_trangthai}. */
	static final List<String> TRANG_THAI = List.of(CHO_TIEP_NHAN, "Từ chối tiếp nhận", "Đã giao việc", "Đang xử lý",
			"Tạm hoãn / Chờ vật tư", "Đã hoàn thành");

	private GiaTriPhieuHoTro() {
	}

}
