package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Lượng tiêu thụ theo loại ngoại lệ (spec 0019, Thuật ngữ, AC-7). Hàm thuần; CHECK
 * {@code chk_bgcs_da_ghi_nhan} và bản TypeScript dùng cùng công thức.
 */
final class LuongNgoaiLe {

	private static final BigDecimal TOI_DA = new BigDecimal("9999999999.99");

	/** Chỉ các trường mà loại ngoại lệ dùng khác {@code null}. */
	record DauVao(BigDecimal giaTriQuayVong, BigDecimal chiSoCuoiCu, BigDecimal chiSoDauMoi, BigDecimal luongTieuThu) {
	}

	/** {@code luong} là {@code null} khi {@code loi} khác rỗng. */
	record KetQua(BigDecimal luong, List<FieldError> loi) {
	}

	private LuongNgoaiLe() {
	}

	/**
	 * @param loai một trong bốn loại ngoại lệ
	 * @param t chỉ số kỳ trước đang lưu
	 * @param v chỉ số hiện tại đang lưu
	 */
	static KetQua tinh(String loai, BigDecimal t, BigDecimal v, DauVao dauVao) {
		List<FieldError> loi = new ArrayList<>();
		BigDecimal luong = switch (loai) {
			case GiaTriNgoaiLe.CHAP_NHAN -> chapNhan(t, v, loi);
			case GiaTriNgoaiLe.QUAY_VONG -> quayVong(t, v, dauVao.giaTriQuayVong(), loi);
			case GiaTriNgoaiLe.THAY_DONG_HO -> thayDongHo(t, v, dauVao, loi);
			case GiaTriNgoaiLe.DIEU_CHINH -> dauVao.luongTieuThu();
			default -> throw new IllegalArgumentException("Loại ngoại lệ không hợp lệ: " + loai);
		};
		// Chặn trước database: cột NUMERIC(12,2) tràn sẽ thành lỗi 500
		if (loi.isEmpty() && luong.compareTo(TOI_DA) > 0) {
			loi.add(new FieldError("loaiNgoaiLe",
					"Lượng tiêu thụ tính ra (" + SoKieuViet.in(luong) + ") vượt 9999999999,99"));
		}
		return new KetQua(loi.isEmpty() ? luong : null, List.copyOf(loi));
	}

	private static BigDecimal chapNhan(BigDecimal t, BigDecimal v, List<FieldError> loi) {
		if (v.compareTo(t) < 0) {
			loi.add(new FieldError("loaiNgoaiLe", "Chỉ số " + SoKieuViet.in(v) + " nhỏ hơn chỉ số kỳ trước ("
					+ SoKieuViet.in(t) + "), không chấp nhận nguyên số được"));
		}
		return v.subtract(t);
	}

	private static BigDecimal quayVong(BigDecimal t, BigDecimal v, BigDecimal giaTriQuayVong, List<FieldError> loi) {
		if (v.compareTo(t) >= 0) {
			loi.add(new FieldError("loaiNgoaiLe", "Chỉ số " + SoKieuViet.in(v) + " không nhỏ hơn chỉ số kỳ trước ("
					+ SoKieuViet.in(t) + "), không phải quay vòng số"));
		}
		if (giaTriQuayVong.compareTo(t) <= 0) {
			loi.add(new FieldError("giaTriQuayVong",
					"Giá trị quay vòng phải lớn hơn chỉ số kỳ trước (" + SoKieuViet.in(t) + ")"));
		}
		return giaTriQuayVong.subtract(t).add(v);
	}

	private static BigDecimal thayDongHo(BigDecimal t, BigDecimal v, DauVao dauVao, List<FieldError> loi) {
		if (dauVao.chiSoCuoiCu().compareTo(t) < 0) {
			loi.add(new FieldError("chiSoCuoiCu",
					"Chỉ số cuối của đồng hồ cũ không được nhỏ hơn chỉ số kỳ trước (" + SoKieuViet.in(t) + ")"));
		}
		if (dauVao.chiSoDauMoi().compareTo(v) > 0) {
			loi.add(new FieldError("chiSoDauMoi",
					"Chỉ số đầu của đồng hồ mới không được lớn hơn chỉ số hiện tại (" + SoKieuViet.in(v) + ")"));
		}
		return dauVao.chiSoCuoiCu().subtract(t).add(v.subtract(dauVao.chiSoDauMoi()));
	}

}
