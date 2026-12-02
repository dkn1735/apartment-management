package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.common.error.LoiCoSoDuLieu;

/** Lỗi dùng chung của các service đồng hồ (spec 0017). */
final class DongHoLoi {

	/** Index một phần của V21. */
	private static final String UQ_CAN_LOAI = "uq_dong_ho_can_ho_loai_hoat_dong";

	private static final String UQ_SO_SERI = "uq_dong_ho_so_seri_hoat_dong";

	private static final String CAU_TRUNG_SERI = "Số seri đã được dùng cho đồng hồ khác";

	private DongHoLoi() {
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

	static ApiException daNgung() {
		return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_DONG_HO_DA_NGUNG,
				"Đồng hồ đã ngừng sử dụng");
	}

	static ApiException daCoBanGhi() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ChiSoErrorCodes.CHISO_DA_CO_BAN_GHI,
				"Đồng hồ đã có bản ghi chỉ số, không sửa được chỉ số ban đầu và ngày lắp đặt");
	}

	static ApiException ngayKhongHopLe(String thongBao) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ChiSoErrorCodes.CHISO_NGAY_KHONG_HOP_LE, thongBao);
	}

	/**
	 * Kỳ của ngày ngừng, thay đã lập thông báo phí (spec 0024, AC-20); lỗi gắn với ô
	 * ngày.
	 */
	static ApiException kyDaTinhPhi(YearMonth ky, String truongNgay) {
		String cau = "Kỳ " + String.format("%02d/%d", ky.getMonthValue(), ky.getYear())
				+ " của căn này đã lập thông báo phí. Vui lòng chọn ngày ngừng trong tháng hiện tại hoặc một kỳ chưa tính phí.";
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ChiSoErrorCodes.CHISO_KY_DA_TINH_PHI, cau,
				List.of(new FieldError(truongNgay, cau)));
	}

	/** Số trong câu theo kiểu Việt Nam, ví dụ {@code 1.234,5} (AC-11). */
	static ApiException chiSoCuoiNhoHon(BigDecimal chiSoGanNhat) {
		String cau = "Chỉ số cuối không được nhỏ hơn chỉ số gần nhất (" + SoKieuViet.in(chiSoGanNhat) + ")";
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ChiSoErrorCodes.CHISO_CHI_SO_CUOI_NHO_HON, cau,
				List.of(new FieldError("chiSoCuoi", cau)));
	}

	/**
	 * Trùng đồng hồ được index một phần chặn lúc ghi (AC-9), kể cả khi hai request chạy
	 * song song. Gọi sau khi transaction đã rollback.
	 */
	static RuntimeException dich(DataIntegrityViolationException ex) {
		if (LoiCoSoDuLieu.sqlState(ex).filter(LoiCoSoDuLieu.TRUNG_KHOA::equals).isEmpty()) {
			return ex;
		}
		String rangBuoc = LoiCoSoDuLieu.tenRangBuoc(ex).orElse("");
		if (UQ_CAN_LOAI.equals(rangBuoc)) {
			return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_CAN_DA_CO_DONG_HO,
					"Căn hộ đã có đồng hồ loại này đang hoạt động");
		}
		if (UQ_SO_SERI.equals(rangBuoc)) {
			return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_TRUNG_SO_SERI, CAU_TRUNG_SERI,
					List.of(new FieldError("soSeri", CAU_TRUNG_SERI)));
		}
		return ex;
	}

}
