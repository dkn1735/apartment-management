package vn.edu.hust.chungcu.chiso.repository;

import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Đồng hồ của kỳ, bản ghi kỳ đó và số tổng hợp theo đồng hồ trong <strong>một</strong>
 * câu, nên luôn thấy một ảnh chụp dữ liệu (spec 0020, AC-8).
 */
@Repository
public class TongHopKyQuery {

	/** Bản ghi chờ của đồng hồ {@code d}, kỳ nhỏ nhất. */
	private static final String KY_CHO = "SELECT min(c.ky_ghi_chi_so) FROM bang_ghi_chi_so c"
			+ " WHERE c.ma_dong_ho = d.ma_dong_ho AND c.trang_thai_ghi = 'Chờ xác minh ngoại lệ'";

	private static final String TRUOC_KY = " AND b.ky_ghi_chi_so < :ky";

	/*
	 * r_m là R(M), r là R. Không có thì NULL, so với '' để mọi kỳ chờ đều tính.
	 */
	private static final String SQL = "SELECT d.ma_dong_ho, d.ma_can_ho, d.loai_dong_ho, d.so_seri, d.chi_so_ban_dau,"
			+ " d.ngay_lap_dat, d.ngay_ngung, d.chi_so_cuoi, m.ma_ban_ghi, m.trang_thai_ghi, m.chi_so_ky_truoc,"
			+ " m.chi_so_hien_tai, m.luong_tieu_thu, m.tang_bat_thuong, m.ma_nguoi_sua, m.loai_ngoai_le,"
			+ " m.ket_qua_xac_minh, m.ghi_chu_xac_minh, m.loai_su_co, g.chi_so_ghi_nhan, w.ky_cho_truoc, w.ky_cho_sau"
			+ " FROM dong_ho_tieu_thu d"
			+ " LEFT JOIN bang_ghi_chi_so m ON m.ma_dong_ho = d.ma_dong_ho AND m.ky_ghi_chi_so = :ky"
			+ " CROSS JOIN LATERAL (SELECT (" + SqlBanGhi.ghiNhanGanNhat("b.ky_ghi_chi_so", "d.ma_dong_ho", TRUOC_KY)
			+ ") AS r_m, (" + SqlBanGhi.ghiNhanGanNhat("b.ky_ghi_chi_so", "d.ma_dong_ho", "") + ") AS r, ("
			+ SqlBanGhi.ghiNhanGanNhat("b.chi_so_hien_tai", "d.ma_dong_ho", "") + ") AS chi_so_ghi_nhan) g"
			+ " CROSS JOIN LATERAL (SELECT (" + KY_CHO
			+ " AND c.ky_ghi_chi_so < :ky AND c.ky_ghi_chi_so > COALESCE(g.r_m, '')) AS ky_cho_truoc, (" + KY_CHO
			+ " AND c.ky_ghi_chi_so > COALESCE(g.r, '')) AS ky_cho_sau) w"
			+ " WHERE d.ma_can_ho = ANY(:maCanHo) AND d.ngay_lap_dat <= :cuoiKy"
			+ " AND (d.ngay_ngung IS NULL OR d.ngay_ngung >= :dauKy)"
			+ " ORDER BY d.ma_can_ho, d.loai_dong_ho, d.ngay_lap_dat, d.ma_dong_ho";

	private final JdbcClient jdbc;

	public TongHopKyQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Đồng hồ căn hộ của kỳ thuộc các căn đã cho, theo ngày lắp rồi mã trong mỗi căn và
	 * loại. Đồng hồ khu vực dùng chung không có mã căn nên không bao giờ được chọn.
	 */
	public List<DongHoKyDong> dongHoCuaKy(YearMonth ky, Collection<String> maCanHo) {
		// Mảng, không phải Collection: JdbcClient bung Collection thành nhiều tham số
		return this.jdbc.sql(SQL)
			.param("ky", ky.toString())
			.param("dauKy", ky.atDay(1))
			.param("cuoiKy", ky.atEndOfMonth())
			.param("maCanHo", maCanHo.toArray(String[]::new))
			.query(DongTongHopSql::doc)
			.list();
	}

}
