package vn.edu.hust.chungcu.auth.service;

/**
 * Một thư tóm tắt sẽ gửi cho một Quản trị viên (spec 0037, AC-6).
 *
 * @param email địa chỉ người nhận; không in ra log
 */
public record ThuTomTat(String email, boolean coSapChan, boolean coDaChan) {

	@Override
	public String toString() {
		return "ThuTomTat[***]";
	}

}
