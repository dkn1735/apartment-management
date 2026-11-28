package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;

/** Phân loại một số đọc và các giá trị cần lưu (spec 0018, Thuật ngữ). Hàm thuần. */
final class PhanLoaiChiSo {

	static final String DA_GHI_NHAN = "Đã ghi nhận";

	static final String CHO_XAC_MINH = "Chờ xác minh ngoại lệ";

	static final String DONG_HO_LOI = "Chưa ghi nhận/Đồng hồ lỗi";

	/** Tiêu thụ lớn hơn từng này lần mức so sánh là tăng vọt. */
	private static final BigDecimal HE_SO = new BigDecimal("3");

	enum Loai {

		BINH_THUONG, TANG_VOT, GIAM

	}

	/** {@code luongTieuThu} là {@code null} khi chỉ số giảm. */
	record KetQua(Loai loai, String trangThaiGhi, BigDecimal luongTieuThu, boolean tangBatThuong) {

		boolean batThuong() {
			return this.loai != Loai.BINH_THUONG;
		}

	}

	private PhanLoaiChiSo() {
	}

	/**
	 * @param mucSoSanh {@code null} khi đồng hồ chưa có lịch sử, khi đó không bao giờ
	 * tăng vọt
	 */
	static KetQua cua(BigDecimal chiSo, BigDecimal chiSoKyTruoc, BigDecimal mucSoSanh) {
		if (chiSo.compareTo(chiSoKyTruoc) < 0) {
			return new KetQua(Loai.GIAM, CHO_XAC_MINH, null, false);
		}
		BigDecimal luong = chiSo.subtract(chiSoKyTruoc);
		boolean tangVot = mucSoSanh != null && mucSoSanh.signum() > 0 && luong.compareTo(mucSoSanh.multiply(HE_SO)) > 0;
		return new KetQua(tangVot ? Loai.TANG_VOT : Loai.BINH_THUONG, DA_GHI_NHAN, luong, tangVot);
	}

}
