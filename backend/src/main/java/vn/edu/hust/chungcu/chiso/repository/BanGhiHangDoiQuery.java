package vn.edu.hust.chungcu.chiso.repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;

/** Hàng đợi bản ghi chờ xác minh và đồng hồ lỗi (spec 0019, AC-5). */
@Repository
public class BanGhiHangDoiQuery {

	private static final String SAP_KY = "kyGhiChiSo";

	private static final String SAP_NOI_LAP = "noiLap";

	/** Trường sắp xếp được phép; chuỗi của người dùng không vào SQL. */
	public static final Set<String> TRUONG_SAP_XEP = Set.of(SAP_KY, SAP_NOI_LAP);

	private static final String TU = "FROM bang_ghi_chi_so b JOIN dong_ho_tieu_thu d ON d.ma_dong_ho = b.ma_dong_ho ";

	private static final String CON_LOI = " AND b.trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi'"
			+ " AND d.trang_thai_dong_ho = 'Đang hoạt động' AND NOT EXISTS (SELECT 1 FROM bang_ghi_chi_so s"
			+ " WHERE s.ma_dong_ho = b.ma_dong_ho AND s.ky_ghi_chi_so > b.ky_ghi_chi_so)";

	private final JdbcClient jdbc;

	public BanGhiHangDoiQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public long dem(BanGhiHangDoiBoLoc loc) {
		Map<String, Object> thamSo = new LinkedHashMap<>();
		String where = where(loc, thamSo);
		return this.jdbc.sql("SELECT count(*) " + TU + where).params(thamSo).query(Long.class).single();
	}

	/** {@code trang.sortField()} phải thuộc {@link #TRUONG_SAP_XEP}. */
	public List<BanGhiChiSoDong> danhSach(BanGhiHangDoiBoLoc loc, TrangYeuCau trang) {
		Map<String, Object> thamSo = new LinkedHashMap<>();
		String where = where(loc, thamSo);
		thamSo.put("size", trang.size());
		thamSo.put("offset", trang.offset());
		return this.jdbc.sql("SELECT b.* " + TU + where + thuTu(trang) + " LIMIT :size OFFSET :offset")
			.params(thamSo)
			.query(BanGhiChiSoDong::doc)
			.list();
	}

	private static String thuTu(TrangYeuCau trang) {
		String chieu = " " + trang.dir().name();
		if (SAP_KY.equals(trang.sortField())) {
			return " ORDER BY b.ky_ghi_chi_so" + chieu + ", (d.ma_can_ho IS NULL), "
					+ "COALESCE(d.ma_can_ho, d.ma_khu_vuc), d.loai_dong_ho, d.ma_dong_ho, b.ma_ban_ghi";
		}
		if (SAP_NOI_LAP.equals(trang.sortField())) {
			return " ORDER BY (d.ma_can_ho IS NULL)" + chieu + ", COALESCE(d.ma_can_ho, d.ma_khu_vuc)" + chieu
					+ ", d.loai_dong_ho, d.ma_dong_ho, b.ky_ghi_chi_so, b.ma_ban_ghi";
		}
		throw new IllegalArgumentException("Trường sắp xếp không hợp lệ: " + trang.sortField());
	}

	private static String where(BanGhiHangDoiBoLoc loc, Map<String, Object> thamSo) {
		StringBuilder sql = new StringBuilder("WHERE ").append(SqlDongHo.noiLap(loc.maCanHo(), loc.maKhuVuc(), thamSo));
		sql.append(" AND b.trang_thai_ghi IN (:trangThai)");
		thamSo.put("trangThai", loc.trangThaiGhi());
		if (loc.loaiDongHo() != null) {
			sql.append(" AND d.loai_dong_ho = :loai");
			thamSo.put("loai", loc.loaiDongHo());
		}
		if (loc.kyGhiChiSo() != null) {
			sql.append(" AND b.ky_ghi_chi_so = :ky");
			thamSo.put("ky", loc.kyGhiChiSo());
		}
		if (loc.conLoi()) {
			sql.append(CON_LOI);
		}
		if (loc.q() != null) {
			sql.append(SqlDongHo.tuKhoa(loc.q(), thamSo));
		}
		return sql.toString();
	}

}
