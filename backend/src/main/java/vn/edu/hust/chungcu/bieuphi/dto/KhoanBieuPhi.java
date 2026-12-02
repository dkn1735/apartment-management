package vn.edu.hust.chungcu.bieuphi.dto;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

/**
 * Bảy khoản phí cố định của biểu phí (spec 0023). Thứ tự khai báo là thứ tự hiển thị. Mọi
 * giá là đồng, số nguyên, đã gồm thuế và phí.
 */
public enum KhoanBieuPhi {

	PHI_QUAN_LY("Phí quản lý", null, "Phí quản lý", "m²", false),
	GUI_XE_O_TO("Gửi xe", "Ô tô", "Phí gửi xe ô tô", "xe", false),
	GUI_XE_MAY("Gửi xe", "Xe máy", "Phí gửi xe máy", "xe", false),
	GUI_XE_MAY_DIEN("Gửi xe", "Xe máy điện", "Phí gửi xe máy điện", "xe", false),
	GUI_XE_DAP("Gửi xe", "Xe đạp", "Phí gửi xe đạp", "xe", false), DIEN("Điện", null, "Điện sinh hoạt", "kWh", true),
	NUOC("Nước", null, "Nước sinh hoạt", "m³", true);

	private final String loaiDichVu;

	private final String loaiPhuongTien;

	private final String tenKhoan;

	private final String donViTinh;

	private final boolean bacGia;

	KhoanBieuPhi(String loaiDichVu, String loaiPhuongTien, String tenKhoan, String donViTinh, boolean bacGia) {
		this.loaiDichVu = loaiDichVu;
		this.loaiPhuongTien = loaiPhuongTien;
		this.tenKhoan = tenKhoan;
		this.donViTinh = donViTinh;
		this.bacGia = bacGia;
	}

	/** Giá trị cột {@code loai_dich_vu}. */
	public String loaiDichVu() {
		return this.loaiDichVu;
	}

	/** Giá trị cột {@code loai_phuong_tien}; {@code null} khi không phải gửi xe. */
	public String loaiPhuongTien() {
		return this.loaiPhuongTien;
	}

	/** Giá trị cột {@code ten_bieu_phi}. */
	public String tenKhoan() {
		return this.tenKhoan;
	}

	/** Giá trị cột {@code don_vi_tinh}. */
	public String donViTinh() {
		return this.donViTinh;
	}

	/** Điện và nước tính theo bậc lũy tiến, các khoản còn lại theo đơn giá. */
	public boolean theoBacGia() {
		return this.bacGia;
	}

	/** Khoản ứng với hai cột của một dòng; không khớp thì rỗng. */
	public static Optional<KhoanBieuPhi> tu(String loaiDichVu, String loaiPhuongTien) {
		return Arrays.stream(values())
			.filter(k -> k.loaiDichVu.equals(loaiDichVu) && Objects.equals(k.loaiPhuongTien, loaiPhuongTien))
			.findFirst();
	}

}
