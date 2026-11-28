package vn.edu.hust.chungcu.chiso.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Điều kiện lọc đồng hồ dùng chung cho danh sách đồng hồ và hàng đợi bản ghi (spec 0017,
 * AC-3; spec 0019, AC-5). Bí danh bảng đồng hồ là {@code d}.
 */
final class SqlDongHo {

	private SqlDongHo() {
	}

	/** {@code maCanHo} và {@code maKhuVuc} không đồng thời rỗng. */
	static String noiLap(Collection<String> maCanHo, Collection<String> maKhuVuc, Map<String, Object> thamSo) {
		List<String> dieuKien = new ArrayList<>();
		if (!maCanHo.isEmpty()) {
			dieuKien.add("d.ma_can_ho IN (:canHo)");
			thamSo.put("canHo", maCanHo);
		}
		if (!maKhuVuc.isEmpty()) {
			dieuKien.add("d.ma_khu_vuc IN (:khuVuc)");
			thamSo.put("khuVuc", maKhuVuc);
		}
		return "(" + String.join(" OR ", dieuKien) + ")";
	}

	/** Mã đồng hồ, số seri hoặc mã căn chứa từ khóa; bắt đầu bằng {@code " AND "}. */
	static String tuKhoa(String q, Map<String, Object> thamSo) {
		thamSo.put("mau", "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
		return " AND (upper(d.ma_dong_ho) LIKE upper(:mau) ESCAPE '\\' OR upper(d.so_seri) LIKE upper(:mau) ESCAPE '\\'"
				+ " OR upper(d.ma_can_ho) LIKE upper(:mau) ESCAPE '\\')";
	}

}
