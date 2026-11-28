package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.common.error.LoiCoSoDuLieu;

/** Lỗi của ghi và sửa chỉ số (spec 0018, AC-5, AC-8). */
final class BanGhiLoi {

	private static final String UQ_DONG_HO_KY = "uq_bgcs_dongho_ky";

	private static final DateTimeFormatter THANG_NAM = DateTimeFormatter.ofPattern("MM/yyyy");

	private BanGhiLoi() {
	}

	static ApiException saiKy(String kyHienTai) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ChiSoErrorCodes.CHISO_SAI_KY, "Kỳ ghi đã chuyển sang "
				+ YearMonth.parse(kyHienTai).format(THANG_NAM) + ". Vui lòng tải lại để ghi kỳ mới.");
	}

	static ApiException daGhiKyNay() {
		return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_DA_GHI_KY_NAY,
				"Đồng hồ này đã được ghi trong kỳ");
	}

	static ApiException khongSuaDuoc() {
		return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_BAN_GHI_KHONG_SUA_DUOC,
				"Bản ghi đồng hồ lỗi chưa sửa được ở đây");
	}

	static ApiException hetKySua() {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ChiSoErrorCodes.CHISO_HET_KY_SUA,
				"Chỉ sửa được bản ghi của kỳ hiện tại");
	}

	/** Ném 422 khi số đọc bất thường mà người gửi chưa xác nhận. */
	static void yeuCauXacNhan(PhanLoaiChiSo.KetQua ketQua, boolean daXacNhan, BigDecimal chiSoKyTruoc,
			BigDecimal mucSoSanh) {
		if (daXacNhan || !ketQua.batThuong()) {
			return;
		}
		if (ketQua.loai() == PhanLoaiChiSo.Loai.GIAM) {
			throw batThuong(ChiSoErrorCodes.CHISO_CHI_SO_GIAM, "Chỉ số mới nhỏ hơn chỉ số kỳ trước ("
					+ SoKieuViet.in(chiSoKyTruoc) + "). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú.");
		}
		throw batThuong(ChiSoErrorCodes.CHISO_TANG_BAT_THUONG,
				"Lượng tiêu thụ " + SoKieuViet.in(ketQua.luongTieuThu()) + " cao hơn 3 lần mức trung bình ("
						+ SoKieuViet.in(mucSoSanh) + "). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú.");
	}

	/** Trùng kỳ lọt qua khóa được UNIQUE chặn. Gọi sau khi transaction đã rollback. */
	static RuntimeException dich(DataIntegrityViolationException ex) {
		boolean trungKy = LoiCoSoDuLieu.sqlState(ex).filter(LoiCoSoDuLieu.TRUNG_KHOA::equals).isPresent()
				&& LoiCoSoDuLieu.tenRangBuoc(ex).filter(UQ_DONG_HO_KY::equals).isPresent();
		return trungKy ? daGhiKyNay() : ex;
	}

	private static ApiException batThuong(String ma, String cau) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ma, cau,
				List.of(new FieldError("chiSoHienTai", cau)));
	}

}
