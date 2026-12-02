package vn.edu.hust.chungcu.thongbaophi.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;

/**
 * Đọc thông báo phí bằng SQL thuần (spec 0024). Tập mã căn truyền vào là
 * {@code String[]}.
 */
@Repository
public class ThongBaoPhiQuery {

	/** Thông báo kỳ đang có của một căn. */
	public record TheoKy(String maThongBaoPhi, String maCanHo, String trangThaiPhatHanh) {
	}

	/** Một thông báo; {@code maKeToan} chỉ dùng cho chi tiết. */
	public record Dong(String maThongBaoPhi, String maCanHo, String kyTinhPhi, BigDecimal tong, LocalDate han,
			String trangThaiPhatHanh, String trangThaiThanhToan, boolean coGhiChu, Instant tinhLuc, String maKeToan) {
	}

	/** Một dòng chi tiết. */
	public record DongKhoan(int thuTu, String khoanPhi, Integer bac, String tenKhoanMuc, BigDecimal soLuong,
			BigDecimal donGia, BigDecimal thanhTien, String ghiChu) {
	}

	/** Một đoạn đã tính. */
	public record DoanDong(String maDongHo, String nguon, String maBanGhi, BigDecimal luong) {
	}

	private static final String CHON = """
			SELECT t.ma_thong_bao_phi, t.ma_can_ho, t.ky_tinh_phi, t.tong_tien_phai_thu, t.han_thanh_toan,
			       t.trang_thai_phat_hanh, t.trang_thai_thanh_toan, t.tinh_luc, t.ma_ke_toan,
			       EXISTS (SELECT 1 FROM chi_tiet_khoan_phi c
			               WHERE c.ma_thong_bao_phi = t.ma_thong_bao_phi AND c.ghi_chu IS NOT NULL) AS co_ghi_chu
			FROM thong_bao_phi t
			""";

	private final JdbcClient jdbc;

	public ThongBaoPhiQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Mọi thông báo kỳ {@code ky} của các căn, một câu SQL. */
	public List<TheoKy> theoKy(String ky, String[] maCanHo) {
		return this.jdbc.sql("""
				SELECT ma_thong_bao_phi, ma_can_ho, trang_thai_phat_hanh FROM thong_bao_phi
				WHERE ky_tinh_phi = :ky AND ma_can_ho = ANY(:ma) ORDER BY ma_can_ho""")
			.param("ky", ky)
			.param("ma", maCanHo)
			.query((rs, n) -> new TheoKy(rs.getString(1), rs.getString(2), rs.getString(3)))
			.list();
	}

	public long dem(String[] maCanHo, String ky) {
		return this.jdbc.sql("""
				SELECT count(*) FROM thong_bao_phi WHERE ma_can_ho = ANY(:ma)
				AND (CAST(:ky AS varchar) IS NULL OR ky_tinh_phi = :ky)""")
			.param("ma", maCanHo)
			.param("ky", ky)
			.query(Long.class)
			.single();
	}

	/** Thứ tự cố định {@code ky_tinh_phi DESC, ma_can_ho ASC}. */
	public List<Dong> danhSach(String[] maCanHo, String ky, TrangYeuCau trang) {
		return this.jdbc.sql(CHON + """
				WHERE t.ma_can_ho = ANY(:ma) AND (CAST(:ky AS varchar) IS NULL OR t.ky_tinh_phi = :ky)
				ORDER BY t.ky_tinh_phi DESC, t.ma_can_ho ASC LIMIT :size OFFSET :offset""")
			.param("ma", maCanHo)
			.param("ky", ky)
			.param("size", trang.size())
			.param("offset", trang.offset())
			.query(ThongBaoPhiQuery::dong)
			.list();
	}

	public Optional<Dong> cua(String maThongBaoPhi) {
		return this.jdbc.sql(CHON + "WHERE t.ma_thong_bao_phi = :ma")
			.param("ma", maThongBaoPhi)
			.query(ThongBaoPhiQuery::dong)
			.optional();
	}

	public List<DongKhoan> dongChiTiet(String maThongBaoPhi) {
		return this.jdbc.sql("""
				SELECT thu_tu, khoan_phi, bac, ten_khoan_muc, so_luong_tieu_thu, don_gia_ap_dung, thanh_tien, ghi_chu
				FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi = :ma ORDER BY thu_tu""")
			.param("ma", maThongBaoPhi)
			.query((rs, n) -> new DongKhoan(rs.getInt("thu_tu"), rs.getString("khoan_phi"),
					(Integer) rs.getObject("bac"), rs.getString("ten_khoan_muc"), rs.getBigDecimal("so_luong_tieu_thu"),
					rs.getBigDecimal("don_gia_ap_dung"), rs.getBigDecimal("thanh_tien"), rs.getString("ghi_chu")))
			.list();
	}

	public List<DoanDong> doan(String maThongBaoPhi) {
		return this.jdbc.sql("""
				SELECT ma_dong_ho, nguon, ma_ban_ghi_chi_so, luong_tieu_thu FROM doan_tinh_phi
				WHERE ma_thong_bao_phi = :ma""")
			.param("ma", maThongBaoPhi)
			.query((rs, n) -> new DoanDong(rs.getString(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4)))
			.list();
	}

	private static Dong dong(ResultSet rs, int n) throws SQLException {
		return new Dong(rs.getString("ma_thong_bao_phi"), rs.getString("ma_can_ho"), rs.getString("ky_tinh_phi"),
				rs.getBigDecimal("tong_tien_phai_thu"), rs.getObject("han_thanh_toan", LocalDate.class),
				rs.getString("trang_thai_phat_hanh"), rs.getString("trang_thai_thanh_toan"),
				rs.getBoolean("co_ghi_chu"), rs.getTimestamp("tinh_luc").toInstant(), rs.getString("ma_ke_toan"));
	}

}
