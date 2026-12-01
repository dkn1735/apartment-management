package vn.edu.hust.chungcu.chiso.service;

import java.util.List;

/** Các giá trị cố định của sự cố và xác minh (spec 0019, Thuật ngữ). */
final class GiaTriNgoaiLe {

	static final String DONG_HO_HONG = "Đồng hồ hỏng";

	static final String DUT_NIEM_PHONG = "Đứt niêm phong";

	static final String KHONG_TIEP_CAN = "Không tiếp cận được";

	static final List<String> LOAI_SU_CO = List.of(DONG_HO_HONG, DUT_NIEM_PHONG, KHONG_TIEP_CAN);

	static final String CHAP_NHAN = "Chấp nhận số đọc";

	static final String QUAY_VONG = "Quay vòng số";

	static final String THAY_DONG_HO = "Thay đồng hồ";

	static final String DIEU_CHINH = "Điều chỉnh";

	static final List<String> LOAI_NGOAI_LE = List.of(CHAP_NHAN, QUAY_VONG, THAY_DONG_HO, DIEU_CHINH);

	/** Kết quả xác minh gửi qua API. */
	static final String DUYET = "DUYET";

	static final String TU_CHOI = "TU_CHOI";

	/** Giá trị {@code ket_qua_xac_minh} trong database của bản ghi đã duyệt. */
	static final String DA_DUYET = "Đã duyệt";

	private GiaTriNgoaiLe() {
	}

}
