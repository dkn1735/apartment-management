package vn.edu.hust.chungcu.chiso.repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;

/** Đọc đồng hồ và bản ghi chỉ số bằng SQL thuần (spec 0017). Mỗi hàm là một câu SQL. */
@Repository
public class DongHoQuery {

	/** Trường sắp xếp được phép; chuỗi của người dùng không vào SQL. */
	private static final Map<String, List<String>> COT_SAP_XEP = Map.of("noiLap",
			List.of("(d.ma_can_ho IS NULL)", "COALESCE(d.ma_can_ho, d.ma_khu_vuc)"), "maDongHo",
			List.of("d.ma_dong_ho"), "loaiDongHo", List.of("d.loai_dong_ho"), "ngayLapDat", List.of("d.ngay_lap_dat"));

	public static final Set<String> TRUONG_SAP_XEP = COT_SAP_XEP.keySet();

	private final JdbcClient jdbc;

	public DongHoQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public long dem(DongHoBoLoc loc, String ky) {
		Map<String, Object> thamSo = new LinkedHashMap<>();
		String where = where(loc, thamSo);
		thamSo.put("ky", ky);
		return this.jdbc.sql("""
				SELECT count(*) FROM dong_ho_tieu_thu d
				LEFT JOIN bang_ghi_chi_so k ON k.ma_dong_ho = d.ma_dong_ho AND k.ky_ghi_chi_so = :ky
				""" + where).params(thamSo).query(Long.class).single();
	}

	/** {@code trang.sortField()} phải thuộc {@link #TRUONG_SAP_XEP}. */
	public List<DongHoDong> danhSach(DongHoBoLoc loc, String ky, TrangYeuCau trang) {
		List<String> cot = COT_SAP_XEP.get(trang.sortField());
		if (cot == null) {
			throw new IllegalArgumentException("Trường sắp xếp không hợp lệ: " + trang.sortField());
		}
		Map<String, Object> thamSo = new LinkedHashMap<>();
		String where = where(loc, thamSo);
		thamSo.put("ky", ky);
		thamSo.put("size", trang.size());
		thamSo.put("offset", trang.offset());
		String chieu = " " + trang.dir().name() + ", ";
		String thuTu = " ORDER BY " + String.join(chieu, cot) + chieu + "d.loai_dong_ho ASC, d.ma_dong_ho ASC";
		return this.jdbc.sql(DongHoDong.CHON + where + thuTu + " LIMIT :size OFFSET :offset")
			.params(thamSo)
			.query(DongHoDong::doc)
			.list();
	}

	public Optional<DongHoDong> cua(String maDongHo, String ky) {
		return this.jdbc.sql(DongHoDong.CHON + "WHERE d.ma_dong_ho = :ma")
			.param("ma", maDongHo)
			.param("ky", ky)
			.query(DongHoDong::doc)
			.optional();
	}

	public List<DongHoDong> dangDungCuaCan(String maCanHo, String ky) {
		return this.jdbc.sql(DongHoDong.CHON + """
				WHERE d.ma_can_ho = :canHo AND d.trang_thai_dong_ho = 'Đang hoạt động'
				ORDER BY d.loai_dong_ho, d.ma_dong_ho""")
			.param("canHo", maCanHo)
			.param("ky", ky)
			.query(DongHoDong::doc)
			.list();
	}

	public List<DongHoDong> daNgungCuaCan(String maCanHo, String ky, int toiDa) {
		return this.jdbc.sql(DongHoDong.CHON + """
				WHERE d.ma_can_ho = :canHo AND d.trang_thai_dong_ho = 'Ngừng sử dụng'
				ORDER BY d.ngay_ngung DESC, d.ma_dong_ho DESC LIMIT :toiDa""")
			.param("canHo", maCanHo)
			.param("ky", ky)
			.param("toiDa", toiDa)
			.query(DongHoDong::doc)
			.list();
	}

	/**
	 * Khóa dòng tới hết transaction. Chỉ khóa; đọc dữ liệu bằng câu lệnh sau để thấy mọi
	 * thay đổi đã commit trong lúc chờ khóa.
	 */
	public boolean khoaDong(String maDongHo) {
		return this.jdbc.sql("SELECT ma_dong_ho FROM dong_ho_tieu_thu WHERE ma_dong_ho = :ma FOR UPDATE")
			.param("ma", maDongHo)
			.query(String.class)
			.optional()
			.isPresent();
	}

	/** Kỳ lớn nhất trong mọi bản ghi của đồng hồ, mọi trạng thái. */
	public Optional<String> kyLonNhat(String maDongHo) {
		return this.jdbc.sql("""
				SELECT ky_ghi_chi_so FROM bang_ghi_chi_so WHERE ma_dong_ho = :ma
				ORDER BY ky_ghi_chi_so DESC LIMIT 1""").param("ma", maDongHo).query(String.class).optional();
	}

	private static String where(DongHoBoLoc loc, Map<String, Object> thamSo) {
		List<String> noiLap = new ArrayList<>();
		if (!loc.maCanHo().isEmpty()) {
			noiLap.add("d.ma_can_ho IN (:canHo)");
			thamSo.put("canHo", loc.maCanHo());
		}
		if (!loc.maKhuVuc().isEmpty()) {
			noiLap.add("d.ma_khu_vuc IN (:khuVuc)");
			thamSo.put("khuVuc", loc.maKhuVuc());
		}
		StringBuilder sql = new StringBuilder("WHERE (").append(String.join(" OR ", noiLap)).append(')');
		sql.append(" AND d.trang_thai_dong_ho IN (:trangThai)");
		thamSo.put("trangThai", loc.trangThaiDongHo());
		if (loc.loaiDongHo() != null) {
			sql.append(" AND d.loai_dong_ho = :loai");
			thamSo.put("loai", loc.loaiDongHo());
		}
		if (loc.trangThaiGhi() != null) {
			sql.append(" AND d.trang_thai_dong_ho = 'Đang hoạt động' AND COALESCE(k.trang_thai_ghi, '') IN (:ghi)");
			thamSo.put("ghi", loc.trangThaiGhi());
		}
		if (loc.q() != null) {
			// Text block bỏ thụt lề đầu dòng, nên cần dấu cách để không dính vào tham số
			// trước (:loaiAND).
			sql.append(' ')
				.append("""
						AND (upper(d.ma_dong_ho) LIKE upper(:mau) ESCAPE '\\' OR upper(d.so_seri) LIKE upper(:mau) ESCAPE '\\'
						     OR upper(d.ma_can_ho) LIKE upper(:mau) ESCAPE '\\')""");
			thamSo.put("mau", "%" + loc.q().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
		}
		return sql.append(' ').toString();
	}

}
