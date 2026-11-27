package vn.edu.hust.chungcu.chiso.service;

import java.util.List;
import java.util.Map;

/** Các giá trị cố định của đồng hồ (spec 0017, Thuật ngữ). */
final class GiaTriDongHo {

	static final String DANG_HOAT_DONG = "Đang hoạt động";

	static final String NGUNG_SU_DUNG = "Ngừng sử dụng";

	static final List<String> LOAI = List.of("Điện", "Nước");

	static final List<String> TRANG_THAI = List.of(DANG_HOAT_DONG, NGUNG_SU_DUNG);

	private static final String CHUA_GHI = "Chưa ghi";

	/** Tình trạng ghi của kỳ sang trạng thái bản ghi; {@code ""} là chưa có bản ghi. */
	static final Map<String, String> TRANG_THAI_GHI = Map.of(CHUA_GHI, "", "Đã ghi", "Đã ghi nhận", "Chờ xác minh",
			"Chờ xác minh ngoại lệ", "Không ghi được", "Chưa ghi nhận/Đồng hồ lỗi");

	private GiaTriDongHo() {
	}

	static String tinhTrangKy(String trangThaiGhi) {
		if (trangThaiGhi == null) {
			return CHUA_GHI;
		}
		return TRANG_THAI_GHI.entrySet()
			.stream()
			.filter(e -> e.getValue().equals(trangThaiGhi))
			.map(Map.Entry::getKey)
			.findFirst()
			.orElseThrow();
	}

}
