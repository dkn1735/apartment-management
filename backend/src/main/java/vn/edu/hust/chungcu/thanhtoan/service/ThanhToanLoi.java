package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.common.error.LoiCoSoDuLieu;
import org.springframework.dao.DataIntegrityViolationException;

/** Lỗi dùng chung của các service thanh toán (spec 0027). */
final class ThanhToanLoi {

	private ThanhToanLoi() {
	}

	static ApiException duLieuKhongHopLe(List<FieldError> loi) {
		return new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dữ liệu không hợp lệ", loi);
	}

	/** Cùng response với {@code ThongBaoPhiLoi.khongCoQuyen()}. */
	static ApiException khongCoQuyen() {
		return new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN,
				"Bạn không có quyền thực hiện thao tác này");
	}

	static ApiException khongThay() {
		return ApiException.notFound(PhamViTruyCap.KHONG_TIM_THAY);
	}

	static ApiException khacCanHo() {
		return loi422(ThanhToanErrorCodes.THANHTOAN_KHAC_CAN_HO, "Thông báo phí không thuộc căn hộ đã chọn");
	}

	static ApiException chuaPhatHanh() {
		return loi422(ThanhToanErrorCodes.THANHTOAN_CHUA_PHAT_HANH,
				"Thông báo phí chưa phát hành hoặc không có khoản phải thu");
	}

	static ApiException nguoiNopKhongOCan() {
		return loi422(ThanhToanErrorCodes.THANHTOAN_NGUOI_NOP_KHONG_O_CAN, "Người nộp không đang cư trú tại căn hộ");
	}

	static ApiException vuotDuNo(List<FieldError> loi) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ThanhToanErrorCodes.THANHTOAN_VUOT_DU_NO,
				"Số tiền vượt quá dư nợ còn có thể thu", loi);
	}

	static ApiException vuotDuNoGiaoDich() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ThanhToanErrorCodes.THANHTOAN_VUOT_DU_NO,
				"Số tiền vượt quá dư nợ còn có thể thu");
	}

	static String soCoTheThu(BigDecimal coTheThu) {
		return "Số tiền vượt quá dư nợ còn có thể thu (" + coTheThu.toBigInteger() + " đ)";
	}

	static ApiException khoaTrung() {
		return new ApiException(HttpStatus.CONFLICT, ThanhToanErrorCodes.THANHTOAN_KHOA_TRUNG,
				"Khóa yêu cầu này đã được dùng cho phiếu thu có nội dung khác");
	}

	static ApiException daXuLy() {
		return new ApiException(HttpStatus.CONFLICT, ThanhToanErrorCodes.THANHTOAN_DA_XU_LY, "Giao dịch đã được xử lý");
	}

	static ApiException chuaDoiSoat() {
		return loi422(ThanhToanErrorCodes.THANHTOAN_CHUA_DOI_SOAT, "Giao dịch chưa được đối soát");
	}

	static ApiException ketQuaDaDoi() {
		return new ApiException(HttpStatus.CONFLICT, ThanhToanErrorCodes.THANHTOAN_KET_QUA_DA_DOI,
				"Kết quả đối soát đã thay đổi, hãy chạy đối soát lại");
	}

	static ApiException khongTimThayHoaDon() {
		return loi422(ThanhToanErrorCodes.THANHTOAN_KHONG_TIM_THAY_HOA_DON,
				"Giao dịch không gắn được với thông báo phí nào đang thu được");
	}

	static ApiException khongPhaiTienMat() {
		return loi422(ThanhToanErrorCodes.THANHTOAN_KHONG_PHAI_TIEN_MAT,
				"Chỉ hủy được giao dịch tiền mặt hoặc cổng thanh toán");
	}

	static ApiException khongConNo() {
		return loi422(ThanhToanErrorCodes.THANHTOAN_KHONG_CON_NO, "Kỳ phí này không còn khoản nào cần thanh toán");
	}

	/**
	 * Lớp chặn cuối: UNIQUE của khóa yêu cầu hoặc của phiếu thành 409 (spec 0027, AC-5).
	 */
	static RuntimeException dich(DataIntegrityViolationException ex) {
		boolean trung = LoiCoSoDuLieu.sqlState(ex).filter(LoiCoSoDuLieu.TRUNG_KHOA::equals).isPresent();
		return trung ? khoaTrung() : ex;
	}

	private static ApiException loi422(String ma, String cau) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ma, cau);
	}

}
