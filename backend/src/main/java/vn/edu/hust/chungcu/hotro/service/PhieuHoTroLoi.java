package vn.edu.hust.chungcu.hotro.service;

import java.util.List;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.common.tep.TepErrorCodes;

/** Lỗi dùng chung của các service phiếu hỗ trợ (spec 0038). */
final class PhieuHoTroLoi {

	private static final String CAU_TEP_KHONG_GAN_DUOC = "Tệp đính kèm đã hết hạn hoặc không dùng được, vui lòng tải lại tệp.";

	private PhieuHoTroLoi() {
	}

	static ApiException duLieuKhongHopLe(List<FieldError> loi) {
		return new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dữ liệu không hợp lệ", loi);
	}

	/** Không tồn tại và ngoài phạm vi dùng chung một câu (spec 0006). */
	static ApiException khongThay() {
		return ApiException.notFound(PhamViTruyCap.KHONG_TIM_THAY);
	}

	/**
	 * Một mã cho mọi lý do (spec 0039, AC-8); {@code chiSo} là vị trí trong mảng request,
	 * rỗng khi lỗi đến từ ràng buộc database.
	 */
	static ApiException tepKhongGanDuoc(List<Integer> chiSo) {
		List<FieldError> loi = chiSo.stream()
			.map(i -> new FieldError("maTepDinhKem[" + i + "]", CAU_TEP_KHONG_GAN_DUOC))
			.toList();
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, TepErrorCodes.TEP_KHONG_GAN_DUOC,
				CAU_TEP_KHONG_GAN_DUOC, loi);
	}

}
