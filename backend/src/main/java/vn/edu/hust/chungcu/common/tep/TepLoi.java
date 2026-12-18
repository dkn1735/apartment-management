package vn.edu.hust.chungcu.common.tep;

import java.util.List;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Lỗi của kho tệp (spec 0021, AC-3, AC-4). */
public final class TepLoi {

	private TepLoi() {
	}

	/** Một mã cho mọi lý do, để không lộ tệp của ai (AC-4). */
	public static ApiException khongGanDuoc() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, TepErrorCodes.TEP_KHONG_GAN_DUOC,
				"Ảnh đã hết hạn hoặc không dùng được, vui lòng tải lại ảnh.");
	}

	static ApiException rong() {
		return new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dữ liệu không hợp lệ",
				List.of(new FieldError("tep", "Tệp trống")));
	}

	static ApiException loaiKhongHoTro(MucDichTep mucDich) {
		return new ApiException(HttpStatus.BAD_REQUEST, TepErrorCodes.TEP_LOAI_KHONG_HO_TRO, mucDich.cauSaiLoai());
	}

	static ApiException quaNhieuChuaGan() {
		return new ApiException(HttpStatus.TOO_MANY_REQUESTS, TepErrorCodes.TEP_QUA_NHIEU_CHUA_GAN,
				"Bạn đã tải quá nhiều tệp chưa gửi kèm phiếu. Hãy bỏ bớt tệp, gửi phiếu hoặc thử lại sau.");
	}

	static ApiException quaLon() {
		return new ApiException(HttpStatus.CONTENT_TOO_LARGE, ErrorCodes.PAYLOAD_TOO_LARGE,
				"Tệp quá lớn so với giới hạn cho phép.");
	}

	static ApiException matNoiDung() {
		return new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL_ERROR,
				"Hệ thống gặp lỗi, vui lòng thử lại sau");
	}

}
