package vn.edu.hust.chungcu.auth.repository;

/** Mẫu tìm kiếm {@code LIKE} dùng chung cho các truy vấn tra cứu của phân hệ auth. */
final class MauTimKiem {

	private MauTimKiem() {
	}

	/** Thoát {@code \}, {@code %}, {@code _} để so như chữ thường. */
	static String thoat(String q) {
		return q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
