package vn.edu.hust.chungcu.bieuphi.service;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.common.error.LoiCoSoDuLieu;

/** Lỗi dùng chung của các service biểu phí (spec 0023). */
final class BieuPhiLoi {

	/** Index một phần chặn hai bản đã ban hành cùng khoản cùng ngày (V26). */
	static final String UQ_KHOAN_NGAY = "uq_bieu_phi_khoan_ngay";

	private static final DateTimeFormatter THANG_VIET = DateTimeFormatter.ofPattern("MM/yyyy");

	private BieuPhiLoi() {
	}

	static ApiException duLieuKhongHopLe(List<FieldError> loi) {
		return new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dữ liệu không hợp lệ", loi);
	}

	/** Body không phải object JSON: không có mục lỗi theo trường. */
	static ApiException bodyKhongHopLe() {
		return duLieuKhongHopLe(List.of());
	}

	static ApiException khongCoQuyen() {
		return new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN,
				"Bạn không có quyền thực hiện thao tác này");
	}

	static ApiException khongThay() {
		return ApiException.notFound(PhamViTruyCap.KHONG_TIM_THAY);
	}

	static ApiException thangDaQua(YearMonth thangHienTai) {
		String cau = "Tháng hiệu lực phải từ tháng " + THANG_VIET.format(thangHienTai) + " trở đi";
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, BieuPhiErrorCodes.BIEUPHI_THANG_DA_QUA, cau,
				List.of(new FieldError("thangHieuLuc", cau)));
	}

	static ApiException trungThang(YearMonth thang) {
		String cau = "Khoản phí này đã có biểu phí bắt đầu từ tháng " + THANG_VIET.format(thang)
				+ ". Hãy hủy bản đó trước nếu muốn thay";
		return new ApiException(HttpStatus.CONFLICT, BieuPhiErrorCodes.BIEUPHI_TRUNG_THANG, cau,
				List.of(new FieldError("thangHieuLuc", cau)));
	}

	static ApiException daHuy() {
		return new ApiException(HttpStatus.CONFLICT, BieuPhiErrorCodes.BIEUPHI_DA_HUY,
				"Biểu phí này đã bị hủy trước đó");
	}

	static ApiException daKhoa() {
		return new ApiException(HttpStatus.CONFLICT, BieuPhiErrorCodes.BIEUPHI_DA_KHOA,
				"Biểu phí đã áp dụng cho tháng đã qua nên không thể hủy");
	}

	/**
	 * Hai request cùng khoản cùng tháng chạy đua cùng lọt bước kiểm thì index chặn lúc
	 * ghi (AC-7). Gọi sau khi transaction đã rollback.
	 */
	static RuntimeException dich(DataIntegrityViolationException ex, YearMonth thang) {
		boolean trungKhoa = LoiCoSoDuLieu.sqlState(ex).filter(LoiCoSoDuLieu.TRUNG_KHOA::equals).isPresent();
		if (trungKhoa && thang != null && LoiCoSoDuLieu.tenRangBuoc(ex).filter(UQ_KHOAN_NGAY::equals).isPresent()) {
			return trungThang(thang);
		}
		return ex;
	}

}
