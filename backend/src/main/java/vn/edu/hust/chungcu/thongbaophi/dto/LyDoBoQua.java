package vn.edu.hust.chungcu.thongbaophi.dto;

/**
 * Lý do một căn không được tính phí (spec 0024, Thuật ngữ). Xét theo đúng thứ tự khai
 * báo, lấy lý do đầu tiên khớp.
 */
public enum LyDoBoQua {

	/** Căn đã có thông báo kỳ này khác {@code 'Bản nháp'}. */
	DA_PHAT_HANH,

	/** Có dòng chỉ số đang chờ BQL xác minh. */
	CHO_XAC_MINH,

	/** Có dòng chỉ số có thể bị tính lại. */
	CO_THE_TINH_LAI

}
