package vn.edu.hust.chungcu.auth.dto;

/**
 * Loại chặn theo IP (spec 0032): {@code DANG_NHAP} ứng với bảng {@code dang_nhap_sai_ip}
 * (spec 0030), {@code QUEN_MAT_KHAU} ứng với {@code yeu_cau_dat_lai_ip} (spec 0031). Cùng
 * một chuỗi ở JSON, query và đường dẫn.
 */
public enum LoaiChanIp {

	DANG_NHAP, QUEN_MAT_KHAU;

	/** Đọc từ chuỗi; sai thì trả {@code null} để service gom lỗi theo field. */
	public static LoaiChanIp tu(String chuoi) {
		for (LoaiChanIp loai : values()) {
			if (loai.name().equals(chuoi)) {
				return loai;
			}
		}
		return null;
	}

}
