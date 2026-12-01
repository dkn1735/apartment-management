package vn.edu.hust.chungcu.chiso.service;

import java.util.List;

/** Các giá trị cố định của tổng hợp kỳ (spec 0020, Thuật ngữ). */
final class GiaTriTongHop {

	static final String BAN_GHI = "BAN_GHI";

	static final String DOAN_NGUNG = "DOAN_NGUNG";

	static final String HOP_LE = "Hợp lệ";

	static final String CHUA_GHI = "Chưa ghi";

	static final String CHO_XAC_MINH = "Chờ xác minh";

	static final String KHONG_GHI_DUOC = "Không ghi được";

	static final String KHONG_DOC_DUOC = "Không đọc được";

	static final String DU_SO = "Đủ số";

	/** Tình trạng dòng, nặng nhất trước (AC-4). */
	static final List<String> TINH_TRANG_DONG = List.of(CHUA_GHI, CHO_XAC_MINH, KHONG_GHI_DUOC, DU_SO);

	private GiaTriTongHop() {
	}

}
