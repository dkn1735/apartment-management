package vn.edu.hust.chungcu.common.tep;

/** Mã lỗi riêng của kho tệp (spec 0021, AC-15). */
public final class TepErrorCodes {

	/** Byte đầu tệp không thuộc loại được nhận (AC-3). */
	public static final String TEP_LOAI_KHONG_HO_TRO = "TEP_LOAI_KHONG_HO_TRO";

	/** Tệp không gắn được: không có, đã dọn, của người khác, đã gắn, sai mục đích. */
	public static final String TEP_KHONG_GAN_DUOC = "TEP_KHONG_GAN_DUOC";

	/** Đã đủ số tệp chưa gắn của một mục đích (spec 0039, AC-4). */
	public static final String TEP_QUA_NHIEU_CHUA_GAN = "TEP_QUA_NHIEU_CHUA_GAN";

	private TepErrorCodes() {
	}

}
