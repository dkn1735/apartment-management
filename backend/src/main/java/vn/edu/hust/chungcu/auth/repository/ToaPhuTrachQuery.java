package vn.edu.hust.chungcu.auth.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat;
import vn.edu.hust.chungcu.auth.service.PhamViTinhToan;

/**
 * Nơi duy nhất viết luật "tòa phụ trách" (spec 0044, Thuật ngữ): các dòng
 * {@code phan_cong_toa_nha} của tài khoản. Đoạn SQL dùng lại theo bí danh {@code n} của
 * {@code nguoi_dung_he_thong}; chuỗi của người dùng chỉ đi vào dưới dạng tham số bind.
 */
@Repository
public class ToaPhuTrachQuery {

	/**
	 * Có ít nhất một vai trò theo tòa ({@link PhamViTinhToan#THEO_TOA}) mà không có dòng
	 * phân công nào. Tên bảng lấy từ {@link BangVaiTro}, không viết tay.
	 */
	private static final String CHUA_PHAN_CONG = "(("
			+ PhamViTinhToan.THEO_TOA.stream()
				.map((v) -> "EXISTS (SELECT 1 FROM " + BangVaiTro.cua(v).bang()
						+ " x WHERE x.ma_nguoi_dung = n.ma_nguoi_dung)")
				.collect(Collectors.joining(" OR "))
			+ ") AND NOT EXISTS (SELECT 1 FROM phan_cong_toa_nha pc WHERE pc.ma_nguoi_dung = n.ma_nguoi_dung))";

	private final JdbcClient jdbc;

	public ToaPhuTrachQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Tài khoản có dòng phân công ở đúng tòa trong tham số bind {@code thamSo}. */
	public static String coPhuTrach(String thamSo) {
		return "EXISTS (SELECT 1 FROM phan_cong_toa_nha pc WHERE pc.ma_nguoi_dung = n.ma_nguoi_dung"
				+ " AND pc.ma_toa_nha = :" + thamSo + ")";
	}

	/** Tài khoản chưa được gán tòa (spec 0044, Thuật ngữ). */
	public static String chuaPhanCong() {
		return CHUA_PHAN_CONG;
	}

	/**
	 * Tòa phụ trách của nhiều tài khoản trong một truy vấn, mỗi danh sách theo tên tòa
	 * rồi mã tòa. Tài khoản không có phân công nào cho danh sách rỗng.
	 */
	public Map<String, List<ToaNhaTomTat>> toaCua(Collection<String> maNguoiDung) {
		Map<String, List<ToaNhaTomTat>> ketQua = new LinkedHashMap<>();
		maNguoiDung.forEach((ma) -> ketQua.put(ma, new ArrayList<>()));
		if (maNguoiDung.isEmpty()) {
			return ketQua;
		}
		this.jdbc
			.sql("SELECT pc.ma_nguoi_dung, tn.ma_toa_nha, tn.ten_toa_nha"
					+ " FROM phan_cong_toa_nha pc JOIN toa_nha tn ON tn.ma_toa_nha = pc.ma_toa_nha"
					+ " WHERE pc.ma_nguoi_dung IN (:ma) ORDER BY pc.ma_nguoi_dung, tn.ten_toa_nha, tn.ma_toa_nha")
			.param("ma", maNguoiDung)
			.query((rs, rowNum) -> {
				ketQua.get(rs.getString("ma_nguoi_dung"))
					.add(new ToaNhaTomTat(rs.getString("ma_toa_nha"), rs.getString("ten_toa_nha")));
				return null;
			})
			.list();
		return ketQua;
	}

}
