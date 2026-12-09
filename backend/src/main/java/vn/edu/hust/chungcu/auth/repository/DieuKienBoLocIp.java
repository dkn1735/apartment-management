package vn.edu.hust.chungcu.auth.repository;

import java.util.List;
import java.util.Map;

/** Phần điều kiện SQL của {@link BoLocChanIp}, trên bảng gộp đặt bí danh {@code c}. */
final class DieuKienBoLocIp {

	private DieuKienBoLocIp() {
	}

	/** Thêm điều kiện và tham số tương ứng vào danh sách của nơi gọi. */
	static void them(BoLocChanIp boLoc, List<String> dieuKien, Map<String, Object> params) {
		if (boLoc.loai() != null) {
			dieuKien.add("c.loai = :loai");
			params.put("loai", boLoc.loai().name());
		}
		if (boLoc.khoaChinhXac() != null) {
			dieuKien.add("c.khoa_ip = :khoa");
			params.put("khoa", boLoc.khoaChinhXac());
		}
		else if (boLoc.mau() != null) {
			dieuKien.add("c.khoa_ip ILIKE :mau ESCAPE '\\'");
			params.put("mau", boLoc.mau());
		}
	}

}
