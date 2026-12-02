package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.common.error.LoiCoSoDuLieu;

/** Lỗi dùng chung của các service thông báo phí (spec 0024). */
final class ThongBaoPhiLoi {

	private static final DateTimeFormatter THANG_VIET = DateTimeFormatter.ofPattern("MM/yyyy");

	private static final DateTimeFormatter NGAY_VIET = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private ThongBaoPhiLoi() {
	}

	static ApiException duLieuKhongHopLe(List<FieldError> loi) {
		return new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dữ liệu không hợp lệ", loi);
	}

	static ApiException khongCoQuyen() {
		return new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN,
				"Bạn không có quyền thực hiện thao tác này");
	}

	static ApiException khongThay() {
		return ApiException.notFound(PhamViTruyCap.KHONG_TIM_THAY);
	}

	static ApiException kyChuaKetThuc(YearMonth kyHienTai) {
		String cau = "Chỉ tính phí cho kỳ đã kết thúc (trước " + THANG_VIET.format(kyHienTai) + ")";
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ThongBaoPhiErrorCodes.THONGBAOPHI_KY_CHUA_KET_THUC,
				cau, List.of(new FieldError("kyTinhPhi", cau)));
	}

	static ApiException hanDaQua(long soThongBao, LocalDate somNhat) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ThongBaoPhiErrorCodes.THONGBAOPHI_HAN_DA_QUA,
				"Có " + soThongBao + " thông báo đã quá hạn thanh toán (sớm nhất " + NGAY_VIET.format(somNhat)
						+ "). Vui lòng chọn hạn thanh toán mới cho cả lô.");
	}

	static ApiException chuaPhatHanh() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ThongBaoPhiErrorCodes.THONGBAOPHI_CHUA_PHAT_HANH,
				"Thông báo phí chưa phát hành");
	}

	static ApiException dangGui() {
		return new ApiException(HttpStatus.CONFLICT, ThongBaoPhiErrorCodes.THONGBAOPHI_DANG_GUI,
				"Thông báo phí đang được gửi, vui lòng chờ gửi xong rồi thử lại");
	}

	static ApiException khongNguoiNhan() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ThongBaoPhiErrorCodes.THONGBAOPHI_KHONG_NGUOI_NHAN,
				"Căn hộ không có cư dân nào có tài khoản đang hoạt động để nhận thông báo");
	}

	static ApiException thieuBieuPhi(YearMonth ky, List<KhoanBieuPhi> khoan) {
		String ten = khoan.stream().map(KhoanBieuPhi::tenKhoan).collect(Collectors.joining(", "));
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ThongBaoPhiErrorCodes.THONGBAOPHI_THIEU_BIEU_PHI,
				"Chưa có biểu phí kỳ " + THANG_VIET.format(ky) + " cho: " + ten);
	}

	/**
	 * Xóa bản nháp mà lỡ có giao dịch thanh toán (khóa ngoại, vi phạm bất biến) thì lần
	 * chạy hoàn tác và trả 409. Gọi sau khi transaction đã rollback.
	 */
	static RuntimeException dich(DataIntegrityViolationException ex) {
		boolean khoaNgoai = LoiCoSoDuLieu.sqlState(ex).filter(LoiCoSoDuLieu.KHOA_NGOAI::equals).isPresent();
		if (khoaNgoai) {
			return new ApiException(HttpStatus.CONFLICT, ErrorCodes.CONFLICT,
					"Thông báo phí đã có giao dịch thanh toán nên không thể tính lại");
		}
		return ex;
	}

}
