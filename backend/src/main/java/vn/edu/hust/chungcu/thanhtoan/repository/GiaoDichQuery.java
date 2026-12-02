package vn.edu.hust.chungcu.thanhtoan.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;

/**
 * Đọc giao dịch thanh toán bằng SQL thuần cho danh sách, số tổng, phiếu và chạy đối soát
 * (spec 0027). Join chỉ đọc sang thông báo, căn và tầng để lọc tòa và lấy dư nợ; điều
 * kiện lọc viết một lần cho danh sách và số tổng.
 */
@Repository
public class GiaoDichQuery {

	/** Điều kiện lọc; mảng rỗng là không lọc, {@code null} là vắng. */
	public record DieuKien(String[] trangThai, String[] ketQua, String[] phuongThuc, String ky, String maToaNha,
			String q, String soPhieu, Instant tu, Instant den) {
	}

	/** Một giao dịch đủ cột cho {@code GiaoDichDoiSoat} và {@code PhieuThu}. */
	public record Dong(String maGiaoDich, String thamChieu, String maThongBaoPhi, String maCuDan, String phuongThuc,
			BigDecimal soTien, Instant thoiGian, String trangThai, String ketQua, Instant phanLoaiLuc,
			String maKeToanThu, String maKeToanDoiSoat, Instant thoiGianDoiSoat, String ghiChu, String lyDoHuy,
			String maKeToanHuy, Instant huyLuc, String ky, String maCanHo, String maToaNha, BigDecimal duNo) {
	}

	/** Số tổng khớp một điều kiện. */
	public record Tong(long soGiaoDich, BigDecimal tongTien) {
	}

	private static final Map<String, String> COT_SAP = Map.of("thoiGianGiaoDich", "g.thoi_gian_giao_dich", "soTien",
			"g.so_tien_giao_dich", "maGiaoDich", "g.ma_giao_dich");

	private static final String CHON = """
			SELECT g.ma_giao_dich, g.ma_tham_chieu_hoa_don, g.ma_thong_bao_phi, g.ma_cu_dan, g.phuong_thuc_thanh_toan,
			       g.so_tien_giao_dich, g.thoi_gian_giao_dich, g.trang_thai_giao_dich, g.ket_qua_doi_soat,
			       g.phan_loai_luc, g.ma_ke_toan_thu, g.ma_ke_toan_doi_soat, g.thoi_gian_doi_soat,
			       g.ghi_chu_doi_soat, g.ly_do_huy, g.ma_ke_toan_huy, g.huy_luc, t.ky_tinh_phi, t.ma_can_ho,
			       tg.ma_toa_nha,
			       CASE WHEN g.trang_thai_giao_dich = 'Đang xác minh' THEN t.du_no_con_lai END AS du_no
			""";

	private static final String TU = """
			FROM giao_dich_thanh_toan g
			LEFT JOIN thong_bao_phi t ON t.ma_thong_bao_phi = g.ma_thong_bao_phi
			LEFT JOIN can_ho c ON c.ma_can_ho = t.ma_can_ho
			LEFT JOIN tang tg ON tg.ma_tang = c.ma_tang
			""";

	private static final String LOC = """
			WHERE (cardinality(:trangThai) = 0 OR g.trang_thai_giao_dich = ANY(:trangThai))
			  AND (cardinality(:ketQua) = 0 OR g.ket_qua_doi_soat = ANY(:ketQua))
			  AND (cardinality(:phuongThuc) = 0 OR g.phuong_thuc_thanh_toan = ANY(:phuongThuc))
			  AND (CAST(:ky AS varchar) IS NULL OR t.ky_tinh_phi = :ky)
			  AND (CAST(:toa AS varchar) IS NULL OR tg.ma_toa_nha = :toa)
			  AND (CAST(:q AS varchar) IS NULL OR position(:q in t.ma_can_ho) > 0)
			  AND (CAST(:soPhieu AS varchar) IS NULL
			       OR (g.phuong_thuc_thanh_toan = 'Tiền mặt' AND g.ma_tham_chieu_hoa_don = :soPhieu))
			  AND (CAST(:tu AS timestamptz) IS NULL OR g.thoi_gian_giao_dich >= :tu)
			  AND (CAST(:den AS timestamptz) IS NULL OR g.thoi_gian_giao_dich < :den)
			""";

	private final JdbcClient jdbc;

	public GiaoDichQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Tong tong(DieuKien dk) {
		return rap(this.jdbc.sql("SELECT count(*), COALESCE(SUM(g.so_tien_giao_dich), 0) " + TU + LOC), dk)
			.query((rs, n) -> new Tong(rs.getLong(1), rs.getBigDecimal(2)))
			.single();
	}

	/** Một trang, sắp theo khóa của API rồi {@code ma_giao_dich DESC}. */
	public List<Dong> danhSach(DieuKien dk, TrangYeuCau trang) {
		return rap(this.jdbc.sql(CHON + TU + LOC + thuTu(trang) + "LIMIT :size OFFSET :offset"), dk)
			.param("size", trang.size())
			.param("offset", trang.offset())
			.query(GiaoDichQuery::dong)
			.list();
	}

	/** Mọi dòng khớp điều kiện, dùng cho chạy đối soát (không phân trang). */
	public List<Dong> tatCa(DieuKien dk) {
		return rap(this.jdbc.sql(CHON + TU + LOC + "ORDER BY g.ma_giao_dich"), dk).query(GiaoDichQuery::dong).list();
	}

	/** Một giao dịch theo mã. */
	public Optional<Dong> mot(String maGiaoDich) {
		return this.jdbc.sql(CHON + TU + "WHERE g.ma_giao_dich = :ma")
			.param("ma", maGiaoDich)
			.query(GiaoDichQuery::dong)
			.optional();
	}

	/** Các dòng của một phiếu tiền mặt, kỳ cũ trước. */
	public List<Dong> theoPhieu(String soPhieu) {
		return this.jdbc.sql(CHON + TU + """
				WHERE g.phuong_thuc_thanh_toan = 'Tiền mặt' AND g.ma_tham_chieu_hoa_don = :soPhieu
				ORDER BY t.ky_tinh_phi, g.ma_giao_dich""").param("soPhieu", soPhieu).query(GiaoDichQuery::dong).list();
	}

	/** Giao dịch của một thông báo cho lịch sử nộp, theo thời gian tăng dần. */
	public List<Dong> theoThongBao(String maThongBaoPhi, String[] trangThai) {
		return this.jdbc.sql(CHON + TU + """
				WHERE g.ma_thong_bao_phi = :ma AND (cardinality(:tt) = 0 OR g.trang_thai_giao_dich = ANY(:tt))
				ORDER BY g.thoi_gian_giao_dich ASC, g.ma_giao_dich ASC""")
			.param("ma", maThongBaoPhi)
			.param("tt", trangThai)
			.query(GiaoDichQuery::dong)
			.list();
	}

	private static JdbcClient.StatementSpec rap(JdbcClient.StatementSpec sql, DieuKien dk) {
		return sql.param("trangThai", dk.trangThai())
			.param("ketQua", dk.ketQua())
			.param("phuongThuc", dk.phuongThuc())
			.param("ky", dk.ky())
			.param("toa", dk.maToaNha())
			.param("q", dk.q())
			.param("soPhieu", dk.soPhieu())
			.param("tu", (dk.tu() == null) ? null : dk.tu().atOffset(ZoneOffset.UTC))
			.param("den", (dk.den() == null) ? null : dk.den().atOffset(ZoneOffset.UTC));
	}

	private static String thuTu(TrangYeuCau trang) {
		String cot = COT_SAP.get(trang.sortField());
		List<String> khoa = new ArrayList<>();
		khoa.add(cot + (trang.dir() == Sort.Direction.ASC ? " ASC" : " DESC"));
		if (!cot.equals("g.ma_giao_dich")) {
			khoa.add("g.ma_giao_dich DESC");
		}
		return "ORDER BY " + String.join(", ", khoa) + " ";
	}

	private static Instant gio(ResultSet rs, String cot) throws SQLException {
		var ts = rs.getTimestamp(cot);
		return (ts == null) ? null : ts.toInstant();
	}

	private static Dong dong(ResultSet rs, int n) throws SQLException {
		return new Dong(rs.getString("ma_giao_dich"), rs.getString("ma_tham_chieu_hoa_don"),
				rs.getString("ma_thong_bao_phi"), rs.getString("ma_cu_dan"), rs.getString("phuong_thuc_thanh_toan"),
				rs.getBigDecimal("so_tien_giao_dich"), gio(rs, "thoi_gian_giao_dich"),
				rs.getString("trang_thai_giao_dich"), rs.getString("ket_qua_doi_soat"), gio(rs, "phan_loai_luc"),
				rs.getString("ma_ke_toan_thu"), rs.getString("ma_ke_toan_doi_soat"), gio(rs, "thoi_gian_doi_soat"),
				rs.getString("ghi_chu_doi_soat"), rs.getString("ly_do_huy"), rs.getString("ma_ke_toan_huy"),
				gio(rs, "huy_luc"), rs.getString("ky_tinh_phi"), rs.getString("ma_can_ho"), rs.getString("ma_toa_nha"),
				rs.getBigDecimal("du_no"));
	}

}
