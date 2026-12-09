package vn.edu.hust.chungcu.nhatky.dto;

import java.util.regex.Pattern;

/**
 * Đối tượng bị tác động, lưu dạng {@code Loai:ma} hoặc {@code Loai} khi không có mã (spec
 * 0007). Sai định dạng thì ném {@link IllegalArgumentException} ngay ở nơi dựng.
 */
public record DoiTuongTacDong(String loai, String ma) {

	static final int DO_DAI_TOI_DA = 150;

	private static final String NGUOI_DUNG = "NguoiDungHeThong";

	private static final Pattern LOAI = Pattern.compile("^[A-Z][A-Za-z]*$");

	private static final Pattern MA = Pattern.compile("^[A-Za-z0-9-]+$");

	public DoiTuongTacDong {
		if (loai == null || !LOAI.matcher(loai).matches()) {
			throw new IllegalArgumentException("Loại đối tượng không hợp lệ: " + loai);
		}
		if (ma != null && !MA.matcher(ma).matches()) {
			throw new IllegalArgumentException("Mã đối tượng không hợp lệ");
		}
		if (dang(loai, ma).length() > DO_DAI_TOI_DA) {
			throw new IllegalArgumentException("Đối tượng dài quá " + DO_DAI_TOI_DA + " ký tự");
		}
	}

	/** Người dùng hệ thống; {@code maNguoiDung} null cho ra {@code NguoiDungHeThong}. */
	public static DoiTuongTacDong nguoiDung(String maNguoiDung) {
		return new DoiTuongTacDong(NGUOI_DUNG, maNguoiDung);
	}

	/** Địa chỉ IP bị chặn đăng nhập, không có mã (spec 0030, AC-10). */
	public static DoiTuongTacDong diaChiIp() {
		return new DoiTuongTacDong("DiaChiIp", null);
	}

	/** Tòa nhà {@code ToaNha:<ma>} (spec 0011, AC-14). */
	public static DoiTuongTacDong toaNha(String maToaNha) {
		return new DoiTuongTacDong("ToaNha", maToaNha);
	}

	/** Tầng {@code Tang:<maTang>} (spec 0011, AC-14). */
	public static DoiTuongTacDong tang(String maTang) {
		return new DoiTuongTacDong("Tang", maTang);
	}

	/** Căn hộ {@code CanHo:<maCanHo>} (spec 0012, AC-14). */
	public static DoiTuongTacDong canHo(String maCanHo) {
		return new DoiTuongTacDong("CanHo", maCanHo);
	}

	/** Hồ sơ cư trú {@code HoSoCuTru:<maHoSo>} (spec 0014, AC-12). */
	public static DoiTuongTacDong hoSoCuTru(String maHoSo) {
		return new DoiTuongTacDong("HoSoCuTru", maHoSo);
	}

	/** Phương tiện {@code PhuongTien:<maPhuongTien>} (spec 0016, AC-12). */
	public static DoiTuongTacDong phuongTien(String maPhuongTien) {
		return new DoiTuongTacDong("PhuongTien", maPhuongTien);
	}

	/** Đồng hồ {@code DongHo:<maDongHo>} (spec 0017, AC-15). */
	public static DoiTuongTacDong dongHo(String maDongHo) {
		return new DoiTuongTacDong("DongHo", maDongHo);
	}

	/** Bản ghi chỉ số {@code BanGhiChiSo:<maBanGhi>} (spec 0018, AC-12). */
	public static DoiTuongTacDong banGhiChiSo(String maBanGhi) {
		return new DoiTuongTacDong("BanGhiChiSo", maBanGhi);
	}

	/** Biểu phí {@code BieuPhi:<maBieuPhi>} (spec 0023, AC-11). */
	public static DoiTuongTacDong bieuPhi(String maBieuPhi) {
		return new DoiTuongTacDong("BieuPhi", maBieuPhi);
	}

	/** Kỳ tính phí {@code KyTinhPhi:<YYYY-MM>} (spec 0024, AC-12). */
	public static DoiTuongTacDong kyTinhPhi(String kyTinhPhi) {
		return new DoiTuongTacDong("KyTinhPhi", kyTinhPhi);
	}

	/** Thông báo phí {@code ThongBaoPhi:<maThongBaoPhi>} (spec 0026, AC-16). */
	public static DoiTuongTacDong thongBaoPhi(String maThongBaoPhi) {
		return new DoiTuongTacDong("ThongBaoPhi", maThongBaoPhi);
	}

	/** Phiếu thu {@code PhieuThu:<soPhieu>} (spec 0027, AC-17). */
	public static DoiTuongTacDong phieuThu(String soPhieu) {
		return new DoiTuongTacDong("PhieuThu", soPhieu);
	}

	/** Giao dịch thanh toán {@code GiaoDichThanhToan:<maGiaoDich>} (spec 0027, AC-17). */
	public static DoiTuongTacDong giaoDichThanhToan(String maGiaoDich) {
		return new DoiTuongTacDong("GiaoDichThanhToan", maGiaoDich);
	}

	/**
	 * Yêu cầu thanh toán cổng {@code YeuCauThanhToanCong:<maYeuCau>} (spec 0028, AC-16).
	 */
	public static DoiTuongTacDong yeuCauThanhToanCong(String maYeuCau) {
		return new DoiTuongTacDong("YeuCauThanhToanCong", maYeuCau);
	}

	@Override
	public String toString() {
		return dang(this.loai, this.ma);
	}

	private static String dang(String loai, String ma) {
		return (ma != null) ? loai + ":" + ma : loai;
	}

}
