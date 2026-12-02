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
import vn.edu.hust.chungcu.common.tep.TepLoi;

/** Lỗi của ghi, sửa và xác minh chỉ số (spec 0018, AC-5, AC-8; spec 0019; spec 0021). */
final class BanGhiLoi {

	private static final String UQ_DONG_HO_KY = "uq_bgcs_dongho_ky";

	/** Khóa ngoại và UNIQUE của {@code anh_minh_chung} (V24). */
	private static final String FK_ANH = "fk_bgcs_anh_minh_chung";

	private static final String UQ_ANH = "uq_bgcs_anh_minh_chung";

	private static final DateTimeFormatter THANG_NAM = DateTimeFormatter.ofPattern("MM/yyyy");

	private BanGhiLoi() {
	}

	static ApiException saiKy(String kyHienTai) {
		return khongXuLyDuoc(ChiSoErrorCodes.CHISO_SAI_KY,
				"Kỳ ghi đã chuyển sang " + thangNam(kyHienTai) + ". Vui lòng tải lại để ghi kỳ mới.");
	}

	static ApiException daGhiKyNay() {
		return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_DA_GHI_KY_NAY,
				"Đồng hồ này đã được ghi trong kỳ");
	}

	static ApiException daXacMinh() {
		return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_DA_XAC_MINH,
				"Bản ghi đã được BQL xác minh, không sửa được");
	}

	static ApiException canGhiChu() {
		return theoTruong(ChiSoErrorCodes.CHISO_CAN_GHI_CHU, "ghiChu", "Vui lòng ghi chú lý do bất thường");
	}

	static ApiException daTinhPhi() {
		return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_DA_TINH_PHI,
				"Số liệu của đồng hồ này đã được dùng để lập thông báo phí, không thể duyệt làm thay đổi lượng tiêu thụ");
	}

	static ApiException khongChoXacMinh() {
		return new ApiException(HttpStatus.CONFLICT, ChiSoErrorCodes.CHISO_KHONG_CHO_XAC_MINH,
				"Bản ghi này không còn chờ xác minh");
	}

	static ApiException conBanGhiCuHon(String kyCu) {
		return khongXuLyDuoc(ChiSoErrorCodes.CHISO_CON_BAN_GHI_CU_HON,
				"Còn bản ghi chờ xác minh của kỳ " + thangNam(kyCu) + ". Vui lòng xử lý kỳ đó trước.");
	}

	static ApiException thieuChiSo() {
		return khongXuLyDuoc(ChiSoErrorCodes.CHISO_THIEU_CHI_SO, "Bản ghi không có chỉ số, chỉ từ chối được");
	}

	/** Câu chính là câu của điều kiện sai đầu tiên. */
	static ApiException dauVaoXacMinh(List<FieldError> loi) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ChiSoErrorCodes.CHISO_DAU_VAO_XAC_MINH,
				loi.get(0).message(), loi);
	}

	static ApiException vuotChiSoCuoi(BigDecimal chiSo, BigDecimal chiSoCuoi) {
		return khongXuLyDuoc(ChiSoErrorCodes.CHISO_VUOT_CHI_SO_CUOI, "Chỉ số " + SoKieuViet.in(chiSo)
				+ " lớn hơn chỉ số cuối lúc ngừng đồng hồ (" + SoKieuViet.in(chiSoCuoi) + ")");
	}

	static ApiException tinhLaiAm(String ky, BigDecimal chiSoKySau, BigDecimal chiSoDuyet) {
		return khongXuLyDuoc(ChiSoErrorCodes.CHISO_TINH_LAI_AM,
				"Bản ghi kỳ " + thangNam(ky) + " có chỉ số " + SoKieuViet.in(chiSoKySau) + " nhỏ hơn số đang duyệt ("
						+ SoKieuViet.in(chiSoDuyet) + "). Vui lòng xem lại trước khi duyệt.");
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
			throw theoTruong(ChiSoErrorCodes.CHISO_CHI_SO_GIAM, "chiSoHienTai", "Chỉ số mới nhỏ hơn chỉ số kỳ trước ("
					+ SoKieuViet.in(chiSoKyTruoc) + "). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú.");
		}
		throw theoTruong(ChiSoErrorCodes.CHISO_TANG_BAT_THUONG, "chiSoHienTai",
				"Lượng tiêu thụ " + SoKieuViet.in(ketQua.luongTieuThu()) + " cao hơn 3 lần mức trung bình ("
						+ SoKieuViet.in(mucSoSanh) + "). Kiểm tra lại, nếu đúng thì xác nhận và ghi chú.");
	}

	/** Bản ghi chờ xác minh phải có ảnh (spec 0021, AC-5). */
	static void yeuCauAnh(String trangThaiGhi, String maTepAnh) {
		if (maTepAnh == null && PhanLoaiChiSo.CHO_XAC_MINH.equals(trangThaiGhi)) {
			throw theoTruong(ChiSoErrorCodes.CHISO_CAN_ANH_MINH_CHUNG, "maTepAnh",
					"Bản ghi cần xác minh phải có ảnh chụp đồng hồ.");
		}
	}

	/**
	 * Trùng kỳ hoặc tệp lọt qua khóa được ràng buộc chặn. Gọi sau khi transaction đã
	 * rollback.
	 */
	static RuntimeException dich(DataIntegrityViolationException ex) {
		String sqlState = LoiCoSoDuLieu.sqlState(ex).orElse("");
		String rangBuoc = LoiCoSoDuLieu.tenRangBuoc(ex).orElse("");
		boolean trung = LoiCoSoDuLieu.TRUNG_KHOA.equals(sqlState);
		if (trung && UQ_DONG_HO_KY.equals(rangBuoc)) {
			return daGhiKyNay();
		}
		if ((trung && UQ_ANH.equals(rangBuoc))
				|| (LoiCoSoDuLieu.KHOA_NGOAI.equals(sqlState) && FK_ANH.equals(rangBuoc))) {
			return TepLoi.khongGanDuoc();
		}
		return ex;
	}

	private static String thangNam(String ky) {
		return YearMonth.parse(ky).format(THANG_NAM);
	}

	private static ApiException khongXuLyDuoc(String ma, String cau) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ma, cau);
	}

	private static ApiException theoTruong(String ma, String truong, String cau) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, ma, cau, List.of(new FieldError(truong, cau)));
	}

}
