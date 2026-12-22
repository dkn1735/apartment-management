package vn.edu.hust.chungcu.auth.service;

import java.util.Collection;
import java.util.List;

/**
 * Phạm vi theo tòa của người quản lý tài khoản (spec 0042). {@code toanBo} không lọc theo
 * tòa; ngược lại chỉ thấy cư dân chưa có hồ sơ hoặc cư dân có tòa nằm trong
 * {@code maToaNha}, danh sách này có thể rỗng.
 */
public record PhamViToaTaiKhoan(boolean toanBo, List<String> maToaNha) {

	public static final PhamViToaTaiKhoan TOAN_BO = new PhamViToaTaiKhoan(true, List.of());

	public PhamViToaTaiKhoan {
		maToaNha = List.copyOf(maToaNha);
	}

	public static PhamViToaTaiKhoan chiToa(Collection<String> maToaNha) {
		return new PhamViToaTaiKhoan(false, List.copyOf(maToaNha));
	}

	/**
	 * Cư dân có tòa {@code toaCuaCuDan} (rỗng là chưa có hồ sơ) có trong phạm vi không.
	 */
	public boolean choPhep(Collection<String> toaCuaCuDan) {
		return this.toanBo || toaCuaCuDan.isEmpty() || toaCuaCuDan.stream().anyMatch(this.maToaNha::contains);
	}

}
