package vn.edu.hust.chungcu.chiso.service;

/** Mã lỗi riêng của phân hệ chỉ số (spec 0017, 0018, 0019). */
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

	/** Kỳ gửi lên không phải kỳ hiện tại của server (spec 0018, AC-5). */
	public static final String CHISO_SAI_KY = "CHISO_SAI_KY";

	/** Đồng hồ đã có bản ghi của kỳ (spec 0018, AC-5). */
	public static final String CHISO_DA_GHI_KY_NAY = "CHISO_DA_GHI_KY_NAY";

	/** Số mới nhỏ hơn kỳ trước mà chưa xác nhận (spec 0018, AC-5). */
	public static final String CHISO_CHI_SO_GIAM = "CHISO_CHI_SO_GIAM";

	/** Tiêu thụ tăng vọt mà chưa xác nhận (spec 0018, AC-5). */
	public static final String CHISO_TANG_BAT_THUONG = "CHISO_TANG_BAT_THUONG";

	/** Chỉ sửa được bản ghi của kỳ hiện tại (spec 0018, AC-8). */
	public static final String CHISO_HET_KY_SUA = "CHISO_HET_KY_SUA";

	/** Bản ghi đã được BQL duyệt, không sửa được (spec 0019, AC-10). */
	public static final String CHISO_DA_XAC_MINH = "CHISO_DA_XAC_MINH";

	/** Bản ghi đứt niêm phong sửa mà thiếu ghi chú (spec 0019, AC-10). */
	public static final String CHISO_CAN_GHI_CHU = "CHISO_CAN_GHI_CHU";

	/** Bản ghi không còn chờ xác minh (spec 0019, AC-7). */
	public static final String CHISO_KHONG_CHO_XAC_MINH = "CHISO_KHONG_CHO_XAC_MINH";

	/** Còn bản ghi chờ của kỳ cũ hơn (spec 0019, AC-7). */
	public static final String CHISO_CON_BAN_GHI_CU_HON = "CHISO_CON_BAN_GHI_CU_HON";

	/** Bản ghi không có chỉ số nên chỉ từ chối được (spec 0019, AC-7). */
	public static final String CHISO_THIEU_CHI_SO = "CHISO_THIEU_CHI_SO";

	/** Đầu vào không thỏa điều kiện của loại ngoại lệ (spec 0019, AC-7). */
	public static final String CHISO_DAU_VAO_XAC_MINH = "CHISO_DAU_VAO_XAC_MINH";

	/** Số duyệt lớn hơn chỉ số cuối của đồng hồ đã ngừng (spec 0019, AC-7). */
	public static final String CHISO_VUOT_CHI_SO_CUOI = "CHISO_VUOT_CHI_SO_CUOI";

	/** Đổi mốc sẽ làm kỳ sau âm lượng tiêu thụ (spec 0019, AC-7). */
	public static final String CHISO_TINH_LAI_AM = "CHISO_TINH_LAI_AM";

	/** Kết quả chờ xác minh mà không có ảnh (spec 0021, AC-5). */
	public static final String CHISO_CAN_ANH_MINH_CHUNG = "CHISO_CAN_ANH_MINH_CHUNG";

	/** Duyệt làm đổi số liệu đã dùng để lập thông báo phí (spec 0024, AC-19). */
	public static final String CHISO_DA_TINH_PHI = "CHISO_DA_TINH_PHI";

	/** Ngày ngừng, thay rơi vào kỳ đã lập thông báo phí (spec 0024, AC-20). */
	public static final String CHISO_KY_DA_TINH_PHI = "CHISO_KY_DA_TINH_PHI";

	private ChiSoErrorCodes() {
	}

}
