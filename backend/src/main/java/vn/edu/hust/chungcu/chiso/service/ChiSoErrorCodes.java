package vn.edu.hust.chungcu.chiso.service;

/** Mã lỗi riêng của phân hệ chỉ số (spec 0017). */
public final class ChiSoErrorCodes {

	/** Căn đã có đồng hồ loại này đang hoạt động (AC-9). */
	public static final String CHISO_CAN_DA_CO_DONG_HO = "CHISO_CAN_DA_CO_DONG_HO";

	/** Số seri đã được một đồng hồ đang hoạt động dùng (AC-9). */
	public static final String CHISO_TRUNG_SO_SERI = "CHISO_TRUNG_SO_SERI";

	/** Đồng hồ đã ngừng không đổi được nữa (AC-10, AC-11). */
	public static final String CHISO_DONG_HO_DA_NGUNG = "CHISO_DONG_HO_DA_NGUNG";

	/** Đã có bản ghi chỉ số nên không sửa được chỉ số đầu, ngày lắp (AC-10). */
	public static final String CHISO_DA_CO_BAN_GHI = "CHISO_DA_CO_BAN_GHI";

	/** Ngày lắp hoặc ngày ngừng trái với dữ liệu đã có (AC-10, AC-11). */
	public static final String CHISO_NGAY_KHONG_HOP_LE = "CHISO_NGAY_KHONG_HOP_LE";

	/** Chỉ số cuối nhỏ hơn chỉ số gần nhất (AC-11). */
	public static final String CHISO_CHI_SO_CUOI_NHO_HON = "CHISO_CHI_SO_CUOI_NHO_HON";

	private ChiSoErrorCodes() {
	}

}
