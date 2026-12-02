package vn.edu.hust.chungcu.thongbaophi.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;

/**
 * Đọc thông báo phí bằng SQL thuần (spec 0024, 0025). Tập mã căn và hai tập trạng thái
 * truyền vào là {@code String[]}. Nợ đọng và trạng thái hiển thị chỉ viết một lần trong
 * {@link #BANG}, dùng chung cho lọc, đếm, cộng và cột trả về.
 */
@Repository
public class ThongBaoPhiQuery {

	/** Thông báo kỳ đang có của một căn. */
	public record TheoKy(String maThongBaoPhi, String maCanHo, String trangThaiPhatHanh) {
	}

	/**
	 * Một thông báo; {@code maKeToan}, {@code phatHanhLuc} và {@code maKeToanPhatHanh}
	 * chỉ dùng cho chi tiết.
	 */
	public record Dong(String maThongBaoPhi, String maCanHo, String kyTinhPhi, BigDecimal tong, BigDecimal daThu,
			BigDecimal duNo, LocalDate ngayPhatHanh, LocalDate han, String trangThaiPhatHanh, String trangThaiThanhToan,
			Integer soNgayQuaHan, boolean coGhiChu, Instant tinhLuc, String maKeToan, Instant phatHanhLuc,
			String maKeToanPhatHanh) {
	}

	/**
	 * Điều kiện lọc chung của danh sách và số tổng; hai tập trạng thái rỗng là không lọc.
	 */
	public record DieuKien(String[] maCanHo, boolean chiDaPhatHanh, String ky, String q, String[] trangThaiPhatHanh,
			String[] trangThaiThanhToan, LocalDate homNay) {
	}

	/** Số tổng khớp một điều kiện. */
	public record Tong(long soThongBao, BigDecimal phaiThu, BigDecimal daThu, BigDecimal duNo) {
	}

	/**
	 * Ảnh chụp công nợ của một thông báo cho {@code thanhtoan} (spec 0027);
	 * {@code trangThaiThanhToan} là cột, {@code trangThaiHienThi} suy ra theo
	 * {@code homNay}.
	 */
	public record CongNoDong(String maThongBaoPhi, String maCanHo, String kyTinhPhi, String trangThaiPhatHanh,
			LocalDate han, BigDecimal tong, BigDecimal daThu, BigDecimal duNo, String trangThaiThanhToan,
			String trangThaiHienThi) {
	}

	/** Khóa sắp xếp của API sang cột, cố định (không ghép chuỗi từ đầu vào). */
	private static final Map<String, String> COT_SAP = Map.of("kyTinhPhi", "t.ky_tinh_phi", "maCanHo", "t.ma_can_ho",
			"tongTienPhaiThu", "t.tong_tien_phai_thu", "duNoConLai", "t.du_no_con_lai", "hanThanhToan",
			"t.han_thanh_toan");

	/**
	 * Nợ đọng: đã phát hành rộng, còn dư nợ, hạn đã qua. Trạng thái hiển thị và số ngày
	 * quá hạn suy ra từ đó; không code nào ghi {@code 'Nợ đọng'} vào cột.
	 */
	private static final String BANG = """
			(SELECT n.*,
			        CASE WHEN n.no_dong THEN 'Nợ đọng' ELSE n.trang_thai_thanh_toan END AS tt_hien_thi,
			        CASE WHEN n.no_dong THEN CAST(:homNay AS date) - n.han_thanh_toan END AS so_ngay_qua_han
			 FROM (SELECT x.*, (x.trang_thai_phat_hanh <> 'Bản nháp' AND x.du_no_con_lai > 0
			                    AND x.han_thanh_toan < CAST(:homNay AS date)) AS no_dong
			       FROM thong_bao_phi x) n) t
			""";

	private static final String LOC = """
			WHERE t.ma_can_ho = ANY(:ma)
			  AND (NOT :chiDaPhatHanh OR t.trang_thai_phat_hanh <> 'Bản nháp')
			  AND (CAST(:ky AS varchar) IS NULL OR t.ky_tinh_phi = :ky)
			  AND (CAST(:q AS varchar) IS NULL OR position(:q in t.ma_can_ho) > 0)
			  AND (cardinality(:phatHanh) = 0 OR t.trang_thai_phat_hanh = ANY(:phatHanh))
			  AND (cardinality(:thanhToan) = 0 OR t.tt_hien_thi = ANY(:thanhToan))
			""";

	/** Một dòng chi tiết. */
	public record DongKhoan(int thuTu, String khoanPhi, Integer bac, String tenKhoanMuc, BigDecimal soLuong,
			BigDecimal donGia, BigDecimal thanhTien, String ghiChu) {
	}

	/** Một đoạn đã tính. */
	public record DoanDong(String maDongHo, String nguon, String maBanGhi, BigDecimal luong) {
	}

	private static final String CHON = """
			SELECT t.ma_thong_bao_phi, t.ma_can_ho, t.ky_tinh_phi, t.tong_tien_phai_thu, t.so_tien_da_thu,
			       t.du_no_con_lai, t.ngay_phat_hanh, t.han_thanh_toan, t.trang_thai_phat_hanh,
			       t.tt_hien_thi, t.so_ngay_qua_han, t.tinh_luc, t.ma_ke_toan,
			       t.phat_hanh_luc, t.ma_ke_toan_phat_hanh,
			       EXISTS (SELECT 1 FROM chi_tiet_khoan_phi c
			               WHERE c.ma_thong_bao_phi = t.ma_thong_bao_phi AND c.ghi_chu IS NOT NULL) AS co_ghi_chu
			FROM""" + " " + BANG;

	private static final String CONG_NO = """
			SELECT t.ma_thong_bao_phi, t.ma_can_ho, t.ky_tinh_phi, t.trang_thai_phat_hanh, t.han_thanh_toan,
			       t.tong_tien_phai_thu, t.so_tien_da_thu, t.du_no_con_lai, t.trang_thai_thanh_toan, t.tt_hien_thi
			FROM""" + " " + BANG;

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

	/** Số tổng và ba tổng tiền trên cùng điều kiện với {@link #danhSach}, một câu SQL. */
	public Tong tong(DieuKien dk) {
		return rap(this.jdbc.sql("""
				SELECT count(*), COALESCE(SUM(t.tong_tien_phai_thu), 0), COALESCE(SUM(t.so_tien_da_thu), 0),
				       COALESCE(SUM(t.du_no_con_lai), 0)
				FROM""" + " " + BANG + LOC), dk)
			.query((rs, n) -> new Tong(rs.getLong(1), rs.getBigDecimal(2), rs.getBigDecimal(3), rs.getBigDecimal(4)))
			.single();
	}

	/**
	 * Một trang theo khóa sắp xếp của API rồi {@code ky_tinh_phi DESC, ma_can_ho ASC}
	 * (cặp duy nhất nên phân trang ổn định).
	 */
	public List<Dong> danhSach(DieuKien dk, TrangYeuCau trang) {
		return rap(this.jdbc.sql(CHON + LOC + thuTu(trang) + "LIMIT :size OFFSET :offset"), dk)
			.param("size", trang.size())
			.param("offset", trang.offset())
			.query(ThongBaoPhiQuery::dong)
			.list();
	}

	/** Công nợ của các thông báo theo mã, không khóa (spec 0027). */
	public List<CongNoDong> congNoTheoMa(String[] ma, LocalDate homNay) {
		return this.jdbc.sql(CONG_NO + "WHERE t.ma_thong_bao_phi = ANY(:ma) ORDER BY t.ma_thong_bao_phi")
			.param("ma", ma)
			.param("homNay", homNay)
			.query(ThongBaoPhiQuery::congNo)
			.list();
	}

	/**
	 * Thông báo thu được còn nợ của một căn, kỳ cũ trước (spec 0027, AC-15): đã phát hành
	 * rộng, tổng lớn hơn 0 và dư nợ lớn hơn 0.
	 */
	public List<CongNoDong> congNoCuaCan(String maCanHo, LocalDate homNay) {
		return this.jdbc.sql(CONG_NO + """
				WHERE t.ma_can_ho = :canHo AND t.trang_thai_phat_hanh <> 'Bản nháp' AND t.tong_tien_phai_thu > 0
				  AND t.du_no_con_lai > 0
				ORDER BY t.ky_tinh_phi ASC, t.ma_thong_bao_phi ASC""")
			.param("canHo", maCanHo)
			.param("homNay", homNay)
			.query(ThongBaoPhiQuery::congNo)
			.list();
	}

	public Optional<Dong> cua(String maThongBaoPhi, LocalDate homNay) {
		return this.jdbc.sql(CHON + "WHERE t.ma_thong_bao_phi = :ma")
			.param("ma", maThongBaoPhi)
			.param("homNay", homNay)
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

	private static JdbcClient.StatementSpec rap(JdbcClient.StatementSpec sql, DieuKien dk) {
		return sql.param("ma", dk.maCanHo())
			.param("chiDaPhatHanh", dk.chiDaPhatHanh())
			.param("ky", dk.ky())
			.param("q", dk.q())
			.param("phatHanh", dk.trangThaiPhatHanh())
			.param("thanhToan", dk.trangThaiThanhToan())
			.param("homNay", dk.homNay());
	}

	/**
	 * {@code ORDER BY} từ bảng cố định {@link #COT_SAP}; bỏ khóa phụ trùng khóa đã chọn.
	 */
	private static String thuTu(TrangYeuCau trang) {
		String cot = COT_SAP.get(trang.sortField());
		List<String> khoa = new ArrayList<>();
		khoa.add(cot + (trang.dir() == Sort.Direction.ASC ? " ASC" : " DESC"));
		if (!cot.equals("t.ky_tinh_phi")) {
			khoa.add("t.ky_tinh_phi DESC");
		}
		if (!cot.equals("t.ma_can_ho")) {
			khoa.add("t.ma_can_ho ASC");
		}
		return "ORDER BY " + String.join(", ", khoa) + " ";
	}

	private static CongNoDong congNo(ResultSet rs, int n) throws SQLException {
		return new CongNoDong(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
				rs.getObject(5, LocalDate.class), rs.getBigDecimal(6), rs.getBigDecimal(7), rs.getBigDecimal(8),
				rs.getString(9), rs.getString(10));
	}

	private static Dong dong(ResultSet rs, int n) throws SQLException {
		return new Dong(rs.getString("ma_thong_bao_phi"), rs.getString("ma_can_ho"), rs.getString("ky_tinh_phi"),
				rs.getBigDecimal("tong_tien_phai_thu"), rs.getBigDecimal("so_tien_da_thu"),
				rs.getBigDecimal("du_no_con_lai"), rs.getObject("ngay_phat_hanh", LocalDate.class),
				rs.getObject("han_thanh_toan", LocalDate.class), rs.getString("trang_thai_phat_hanh"),
				rs.getString("tt_hien_thi"), (Integer) rs.getObject("so_ngay_qua_han"), rs.getBoolean("co_ghi_chu"),
				rs.getTimestamp("tinh_luc").toInstant(), rs.getString("ma_ke_toan"),
				(rs.getTimestamp("phat_hanh_luc") == null) ? null : rs.getTimestamp("phat_hanh_luc").toInstant(),
				rs.getString("ma_ke_toan_phat_hanh"));
	}

}
