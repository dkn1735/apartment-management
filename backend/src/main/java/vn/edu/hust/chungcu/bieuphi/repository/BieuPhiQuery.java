package vn.edu.hust.chungcu.bieuphi.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;

/**
 * Đọc biểu phí bằng SQL thuần (spec 0023). Mảnh SQL "phiên bản áp dụng tại một ngày" chỉ
 * viết một lần ({@link #APDUNG_TAI_NGAY}) cho cả danh mục, lịch sử và tính năng tính phí.
 */
@Repository
public class BieuPhiQuery {

	/**
	 * Mỗi khoản lấy bản {@code 'Đã ban hành'} có ngày hiệu lực lớn nhất không muộn hơn
	 * {@code :ngay}. DISTINCT ON coi NULL của loại phương tiện là bằng nhau.
	 */
	static final String APDUNG_TAI_NGAY = "SELECT DISTINCT ON (loai_dich_vu, loai_phuong_tien) " + BieuPhiDong.COT
			+ " FROM bieu_phi_dich_vu WHERE trang_thai_hieu_luc = 'Đã ban hành' AND ngay_hieu_luc <= :ngay"
			+ " ORDER BY loai_dich_vu, loai_phuong_tien, ngay_hieu_luc DESC";

	private static final String KHOAN_LOC = " (loai_dich_vu = :loai AND loai_phuong_tien IS NOT DISTINCT FROM CAST(:phuongTien AS varchar))";

	private static final String THU_TU_LICH_SU = " ORDER BY ngay_hieu_luc DESC, ban_hanh_luc DESC, ma_bieu_phi DESC";

	private final JdbcClient jdbc;

	public BieuPhiQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Mỗi khoản đã cấu hình có đúng một dòng áp dụng tại ngày đó. */
	public List<BieuPhiDong> apDungTai(LocalDate ngay) {
		return this.jdbc.sql(APDUNG_TAI_NGAY).param("ngay", ngay).query(BieuPhiDong::doc).list();
	}

	/**
	 * Một câu cho danh mục: bản áp dụng tại {@code ngayApDung} và mọi bản
	 * {@code 'Đã ban hành'} có ngày hiệu lực sau {@code homNay}.
	 */
	public List<BieuPhiDong> apDungVaSapApDung(LocalDate ngayApDung, LocalDate homNay) {
		return this.jdbc
			.sql("(" + APDUNG_TAI_NGAY + ") UNION ALL (SELECT " + BieuPhiDong.COT
					+ " FROM bieu_phi_dich_vu WHERE trang_thai_hieu_luc = 'Đã ban hành' AND ngay_hieu_luc > :homNay)")
			.param("ngay", ngayApDung)
			.param("homNay", homNay)
			.query(BieuPhiDong::doc)
			.list();
	}

	/** Mã các bản áp dụng tại một ngày (nhãn trạng thái của trang lịch sử). */
	public List<String> maApDungTai(LocalDate ngay) {
		return this.jdbc.sql("SELECT ma_bieu_phi FROM (" + APDUNG_TAI_NGAY + ") ap")
			.param("ngay", ngay)
			.query(String.class)
			.list();
	}

	/** Bậc giá của mọi mã, mỗi mã sắp theo thứ tự bậc; tập rỗng thì không truy vấn. */
	public Map<String, List<BacGiaDong>> bacTheoMa(Collection<String> maBieuPhi) {
		Map<String, List<BacGiaDong>> ketQua = new LinkedHashMap<>();
		if (maBieuPhi.isEmpty()) {
			return ketQua;
		}
		this.jdbc.sql("""
				SELECT ma_bieu_phi, thu_tu, den_muc, don_gia FROM bac_gia_bieu_phi
				WHERE ma_bieu_phi IN (:ma) ORDER BY ma_bieu_phi, thu_tu""")
			.param("ma", maBieuPhi)
			.query((rs, rowNum) -> new BacGiaDong(rs.getString("ma_bieu_phi"), rs.getInt("thu_tu"),
					(Integer) rs.getObject("den_muc"), rs.getBigDecimal("don_gia").longValueExact()))
			.list()
			.forEach(bac -> ketQua.computeIfAbsent(bac.maBieuPhi(), k -> new ArrayList<>()).add(bac));
		return ketQua;
	}

	/** Đã có bản {@code 'Đã ban hành'} cùng khoản cùng ngày hiệu lực chưa. */
	public boolean daCoBanHanh(KhoanBieuPhi khoan, LocalDate ngayHieuLuc) {
		return this.jdbc
			.sql("SELECT EXISTS (SELECT 1 FROM bieu_phi_dich_vu WHERE trang_thai_hieu_luc = 'Đã ban hành'"
					+ " AND ngay_hieu_luc = :ngay AND" + KHOAN_LOC + ")")
			.param("ngay", ngayHieuLuc)
			.param("loai", khoan.loaiDichVu())
			.param("phuongTien", khoan.loaiPhuongTien())
			.query(Boolean.class)
			.single();
	}

	/** Khóa dòng tới hết transaction. */
	public Optional<BieuPhiDong> khoaDong(String maBieuPhi) {
		return this.jdbc.sql("SELECT " + BieuPhiDong.COT + " FROM bieu_phi_dich_vu WHERE ma_bieu_phi = :ma FOR UPDATE")
			.param("ma", maBieuPhi)
			.query(BieuPhiDong::doc)
			.optional();
	}

	/** Một trang lịch sử, mới nhất trước; {@code khoan} null là mọi khoản. */
	public List<BieuPhiDong> lichSu(KhoanBieuPhi khoan, long offset, int size) {
		JdbcClient.StatementSpec sql = this.jdbc
			.sql("SELECT " + BieuPhiDong.COT + " FROM bieu_phi_dich_vu" + dieuKien(khoan) + THU_TU_LICH_SU
					+ " LIMIT :size OFFSET :offset")
			.param("size", size)
			.param("offset", offset);
		return thamSoKhoan(sql, khoan).query(BieuPhiDong::doc).list();
	}

	public long demLichSu(KhoanBieuPhi khoan) {
		return thamSoKhoan(this.jdbc.sql("SELECT count(*) FROM bieu_phi_dich_vu" + dieuKien(khoan)), khoan)
			.query(Long.class)
			.single();
	}

	private static String dieuKien(KhoanBieuPhi khoan) {
		return (khoan != null) ? " WHERE" + KHOAN_LOC : "";
	}

	private static JdbcClient.StatementSpec thamSoKhoan(JdbcClient.StatementSpec sql, KhoanBieuPhi khoan) {
		return (khoan != null) ? sql.param("loai", khoan.loaiDichVu()).param("phuongTien", khoan.loaiPhuongTien())
				: sql;
	}

}
