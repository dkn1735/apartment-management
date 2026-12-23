package vn.edu.hust.chungcu.auth.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat;

/**
 * Nơi duy nhất viết luật "tòa của cư dân" (spec 0042, Thuật ngữ): các tòa có hồ sơ cư trú
 * {@code Hợp lệ}, {@code Chờ xác minh} hoặc {@code Hết hiệu lực}, nối qua
 * {@code can_ho → tang}. Các đoạn SQL dùng lại theo bí danh {@code n} của
 * {@code nguoi_dung_he_thong}; chuỗi của người dùng chỉ đi vào dưới dạng tham số bind.
 */
@Repository
public class ToaCuDanQuery {

	/** Ba trạng thái hồ sơ được tính; {@code Từ chối} và {@code Đã hủy} không tính. */
	static final String TRANG_THAI_TINH = "('Hợp lệ', 'Chờ xác minh', 'Hết hiệu lực')";

	private static final String HO_SO_TINH = "FROM cu_dan cd"
			+ " JOIN ho_so_cu_tru h ON h.ma_cu_dan = cd.ma_cu_dan AND h.trang_thai_ho_so IN " + TRANG_THAI_TINH
			+ " JOIN can_ho ch ON ch.ma_can_ho = h.ma_can_ho JOIN tang t ON t.ma_tang = ch.ma_tang"
			+ " WHERE cd.ma_nguoi_dung = n.ma_nguoi_dung";

	private final JdbcClient jdbc;

	public ToaCuDanQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Tài khoản có hồ sơ được tính ở một trong các tòa trong tham số bind {@code thamSo}
	 * (kiểu {@code IN (:thamSo)}, danh sách truyền vào không được rỗng).
	 */
	public static String coToaTrong(String thamSo) {
		return "EXISTS (SELECT 1 " + HO_SO_TINH + " AND t.ma_toa_nha IN (:" + thamSo + "))";
	}

	/** Tài khoản có dòng {@code cu_dan} mà không có hồ sơ được tính nào. */
	public static String chuaCoHoSo() {
		return "(EXISTS (SELECT 1 FROM cu_dan cx WHERE cx.ma_nguoi_dung = n.ma_nguoi_dung)"
				+ " AND NOT EXISTS (SELECT 1 " + HO_SO_TINH + "))";
	}

	/**
	 * Tài khoản có hồ sơ còn tính (spec 0047) ở bất kỳ tòa nào: hồ sơ được tính, trừ hồ
	 * sơ {@code Hết hiệu lực} đã kết thúc trước ngày ở tham số bind {@code moc}.
	 */
	public static String conHoSoTinh(String moc) {
		return "EXISTS (SELECT 1 " + HO_SO_TINH + conHan(moc) + ")";
	}

	/** Như {@link #conHoSoTinh}, chỉ xét các tòa trong tham số bind {@code thamSo}. */
	public static String conHoSoTinhTrong(String thamSo, String moc) {
		return "EXISTS (SELECT 1 " + HO_SO_TINH + " AND t.ma_toa_nha IN (:" + thamSo + ")" + conHan(moc) + ")";
	}

	private static String conHan(String moc) {
		return " AND (h.trang_thai_ho_so <> 'Hết hiệu lực' OR h.ngay_ket_thuc >= :" + moc + ")";
	}

	/**
	 * Tòa của nhiều tài khoản trong một truy vấn, mỗi danh sách theo tên tòa (collation
	 * {@code vi-VN-x-icu} của cột) rồi mã tòa (spec 0045), không lặp. Tài khoản không có
	 * tòa nào cho danh sách rỗng.
	 */
	public Map<String, List<ToaNhaTomTat>> toaCua(Collection<String> maNguoiDung) {
		Map<String, List<ToaNhaTomTat>> ketQua = new LinkedHashMap<>();
		maNguoiDung.forEach((ma) -> ketQua.put(ma, new ArrayList<>()));
		if (maNguoiDung.isEmpty()) {
			return ketQua;
		}
		this.jdbc
			.sql("SELECT DISTINCT cd.ma_nguoi_dung, tn.ma_toa_nha, tn.ten_toa_nha"
					+ " FROM cu_dan cd JOIN ho_so_cu_tru h ON h.ma_cu_dan = cd.ma_cu_dan AND h.trang_thai_ho_so IN "
					+ TRANG_THAI_TINH + " JOIN can_ho ch ON ch.ma_can_ho = h.ma_can_ho"
					+ " JOIN tang t ON t.ma_tang = ch.ma_tang JOIN toa_nha tn ON tn.ma_toa_nha = t.ma_toa_nha"
					+ " WHERE cd.ma_nguoi_dung IN (:ma) ORDER BY cd.ma_nguoi_dung, tn.ten_toa_nha, tn.ma_toa_nha")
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
