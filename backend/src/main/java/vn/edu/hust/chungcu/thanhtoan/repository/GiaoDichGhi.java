package vn.edu.hust.chungcu.thanhtoan.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Ghi và đọc có khóa của {@code giao_dich_thanh_toan} (spec 0027). Chỉ phân hệ
 * {@code thanhtoan} dùng; mọi mảng truyền vào là {@code String[]}.
 */
@Repository
public class GiaoDichGhi {

	/** Một giao dịch dạng rút gọn, đủ cho kiểm tra nghiệp vụ. */
	public record DongGiaoDich(String maGiaoDich, String thamChieu, String maThongBaoPhi, String maCuDan,
			String phuongThuc, BigDecimal soTien, String trangThai, String ketQua) {
	}

	/** Một dòng của phiếu đã có theo khóa yêu cầu. */
	public record DongCuaKhoa(String maGiaoDich, String soPhieu, String maThongBaoPhi, BigDecimal soTien,
			String trangThai, String maCuDan, String maCanHo) {
	}

	/** Một dòng cần chèn cho phiếu mới. */
	public record DongMoi(String maThongBaoPhi, BigDecimal soTien) {
	}

	private final JdbcClient jdbc;

	public GiaoDichGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Advisory lock theo khóa yêu cầu, tới hết transaction (mẫu của phiên đăng nhập). */
	public void khoaYeuCau(UUID khoa) {
		this.jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(CAST(:k AS text), 0))")
			.param("k", khoa.toString())
			.query(Object.class)
			.list();
	}

	public List<DongCuaKhoa> theoKhoaYeuCau(UUID khoa) {
		return this.jdbc.sql("""
				SELECT g.ma_giao_dich, g.ma_tham_chieu_hoa_don, g.ma_thong_bao_phi, g.so_tien_giao_dich,
				       g.trang_thai_giao_dich, g.ma_cu_dan, t.ma_can_ho
				FROM giao_dich_thanh_toan g JOIN thong_bao_phi t ON t.ma_thong_bao_phi = g.ma_thong_bao_phi
				WHERE g.ma_yeu_cau_thu = :k ORDER BY g.ma_thong_bao_phi""")
			.param("k", khoa)
			.query((rs, n) -> new DongCuaKhoa(rs.getString(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4),
					rs.getString(5), rs.getString(6), rs.getString(7)))
			.list();
	}

	/** Số phiếu kế tiếp, chỉ gọi sau khi qua mọi kiểm tra. */
	public String soPhieuMoi() {
		return this.jdbc.sql("SELECT 'PT' || lpad(nextval('seq_phieu_thu')::text, 8, '0')")
			.query(String.class)
			.single();
	}

	public void chen(String soPhieu, String maCuDan, String maKeToan, UUID khoa, Instant bayGio, List<DongMoi> dong) {
		this.jdbc.sql("""
				INSERT INTO giao_dich_thanh_toan (ma_thong_bao_phi, ma_cu_dan, ma_tham_chieu_hoa_don,
				    phuong_thuc_thanh_toan, so_tien_giao_dich, thoi_gian_giao_dich, trang_thai_giao_dich,
				    ket_qua_doi_soat, ma_ke_toan_thu, ma_yeu_cau_thu)
				SELECT v.tbp, :cuDan, :soPhieu, 'Tiền mặt', v.so_tien, :luc, 'Đang xác minh', 'Chờ đối soát',
				       :keToan, :khoa
				FROM unnest(CAST(:tbp AS text[]), CAST(:tien AS numeric[])) AS v (tbp, so_tien)""")
			.param("cuDan", maCuDan)
			.param("soPhieu", soPhieu)
			.param("luc", bayGio.atOffset(ZoneOffset.UTC))
			.param("keToan", maKeToan)
			.param("khoa", khoa)
			.param("tbp", dong.stream().map(DongMoi::maThongBaoPhi).toArray(String[]::new))
			.param("tien", dong.stream().map(d -> d.soTien().toPlainString()).toArray(String[]::new))
			.update();
	}

	/**
	 * Số giao dịch chờ theo thông báo (spec 0028, thuật ngữ); thông báo không có giao
	 * dịch chờ vắng trong bản đồ.
	 */
	public Map<String, BigDecimal> tongGiaoDichCho(String[] maThongBaoPhi) {
		Map<String, BigDecimal> ketQua = new HashMap<>();
		this.jdbc.sql("""
				SELECT ma_thong_bao_phi, SUM(so_tien_giao_dich) FROM giao_dich_thanh_toan
				WHERE ma_thong_bao_phi = ANY(:ma) AND trang_thai_giao_dich = 'Đang xác minh'
				GROUP BY ma_thong_bao_phi""").param("ma", maThongBaoPhi).query(rs -> {
			ketQua.put(rs.getString(1), rs.getBigDecimal(2));
		});
		return ketQua;
	}

	/**
	 * Số đang chờ (spec 0028, thuật ngữ): giao dịch chờ cộng yêu cầu cổng còn mở theo
	 * {@code bayGio}, dùng để giữ chỗ khi lập phiếu tiền mặt (AC-4).
	 */
	public Map<String, BigDecimal> tongDangCho(String[] maThongBaoPhi, Instant bayGio) {
		Map<String, BigDecimal> ketQua = new HashMap<>();
		this.jdbc.sql("""
				SELECT ma, SUM(tien) FROM (
				    SELECT ma_thong_bao_phi AS ma, so_tien_giao_dich AS tien FROM giao_dich_thanh_toan
				    WHERE ma_thong_bao_phi = ANY(:ma) AND trang_thai_giao_dich = 'Đang xác minh'
				    UNION ALL
				    SELECT ma_thong_bao_phi, so_tien FROM yeu_cau_thanh_toan_cong
				    WHERE ma_thong_bao_phi = ANY(:ma) AND trang_thai = 'Chờ thanh toán' AND het_han_luc > :luc
				) x GROUP BY ma""")
			.param("ma", maThongBaoPhi)
			.param("luc", bayGio.atOffset(ZoneOffset.UTC))
			.query(rs -> {
				ketQua.put(rs.getString(1), rs.getBigDecimal(2));
			});
		return ketQua;
	}

	/**
	 * Chèn một giao dịch cổng chờ đối soát (spec 0028, AC-8), trả mã giao dịch. UNIQUE
	 * một phần trên tham chiếu là lớp chặn cuối của IPN lặp.
	 */
	public String chenCong(String maThongBaoPhi, String maCuDan, String maYeuCau, BigDecimal soTien, Instant bayGio) {
		return this.jdbc.sql("""
				INSERT INTO giao_dich_thanh_toan (ma_thong_bao_phi, ma_cu_dan, ma_tham_chieu_hoa_don,
				    phuong_thuc_thanh_toan, so_tien_giao_dich, thoi_gian_giao_dich, trang_thai_giao_dich,
				    ket_qua_doi_soat)
				VALUES (:tbp, :cuDan, :tt, 'Trực tuyến (Cổng thanh toán)', :tien, :luc, 'Đang xác minh', 'Chờ đối soát')
				RETURNING ma_giao_dich""")
			.param("tbp", maThongBaoPhi)
			.param("cuDan", maCuDan)
			.param("tt", maYeuCau)
			.param("tien", soTien)
			.param("luc", bayGio.atOffset(ZoneOffset.UTC))
			.query(String.class)
			.single();
	}

	/** Số đã thu đúng: tổng giao dịch {@code 'Thành công'} (0 nếu không có). */
	public BigDecimal daThuDung(String maThongBaoPhi) {
		return this.jdbc.sql("""
				SELECT COALESCE(SUM(so_tien_giao_dich), 0) FROM giao_dich_thanh_toan
				WHERE ma_thong_bao_phi = :ma AND trang_thai_giao_dich = 'Thành công'""")
			.param("ma", maThongBaoPhi)
			.query(BigDecimal.class)
			.single();
	}

	public Optional<DongGiaoDich> doc(String maGiaoDich) {
		return docVoi(maGiaoDich, "");
	}

	/** Đọc lại dưới khóa {@code FOR NO KEY UPDATE}. */
	public Optional<DongGiaoDich> docVaKhoa(String maGiaoDich) {
		return docVoi(maGiaoDich, " FOR NO KEY UPDATE");
	}

	private Optional<DongGiaoDich> docVoi(String maGiaoDich, String khoa) {
		return this.jdbc.sql("""
				SELECT ma_giao_dich, ma_tham_chieu_hoa_don, ma_thong_bao_phi, ma_cu_dan, phuong_thuc_thanh_toan,
				       so_tien_giao_dich, trang_thai_giao_dich, ket_qua_doi_soat
				FROM giao_dich_thanh_toan WHERE ma_giao_dich = :ma""" + khoa)
			.param("ma", maGiaoDich)
			.query((rs, n) -> new DongGiaoDich(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
					rs.getString(5), rs.getBigDecimal(6), rs.getString(7), rs.getString(8)))
			.optional();
	}

	/**
	 * Ghi phân loại cho các giao dịch còn {@code 'Đang xác minh'}; trả số giao dịch được
	 * ghi theo từng kết quả (dòng vừa đổi trạng thái thì bỏ qua).
	 */
	public Map<String, Integer> ghiPhanLoai(String[] maGiaoDich, String[] ketQua, Instant bayGio) {
		Map<String, Integer> dem = new HashMap<>();
		if (maGiaoDich.length == 0) {
			return dem;
		}
		this.jdbc.sql("""
				UPDATE giao_dich_thanh_toan g SET ket_qua_doi_soat = v.kq, phan_loai_luc = :luc
				FROM unnest(CAST(:ma AS text[]), CAST(:kq AS text[])) AS v (ma, kq)
				WHERE g.ma_giao_dich = v.ma AND g.trang_thai_giao_dich = 'Đang xác minh'
				RETURNING v.kq""")
			.param("luc", bayGio.atOffset(ZoneOffset.UTC))
			.param("ma", maGiaoDich)
			.param("kq", ketQua)
			.query(rs -> {
				dem.merge(rs.getString(1), 1, Integer::sum);
			});
		return dem;
	}

	/**
	 * Xác nhận có điều kiện trạng thái; trả {@code false} khi không còn đang xác minh.
	 */
	public boolean xacNhan(String maGiaoDich, String ketQua, String maKeToan, Instant bayGio, String ghiChu) {
		return this.jdbc.sql("""
				UPDATE giao_dich_thanh_toan SET trang_thai_giao_dich = 'Thành công', ket_qua_doi_soat = :kq,
				       ma_ke_toan_doi_soat = :keToan, thoi_gian_doi_soat = :luc, ghi_chu_doi_soat = :ghiChu
				WHERE ma_giao_dich = :ma AND trang_thai_giao_dich = 'Đang xác minh'""")
			.param("kq", ketQua)
			.param("keToan", maKeToan)
			.param("luc", bayGio.atOffset(ZoneOffset.UTC))
			.param("ghiChu", ghiChu)
			.param("ma", maGiaoDich)
			.update() == 1;
	}

	/** Hủy có điều kiện trạng thái trước đó; trả {@code false} khi trạng thái đã đổi. */
	public boolean huy(String maGiaoDich, String[] trangThaiTruoc, String lyDo, String maKeToan, Instant bayGio) {
		return this.jdbc.sql("""
				UPDATE giao_dich_thanh_toan SET trang_thai_giao_dich = 'Đã hủy', ly_do_huy = :lyDo,
				       ma_ke_toan_huy = :keToan, huy_luc = :luc
				WHERE ma_giao_dich = :ma AND trang_thai_giao_dich = ANY(:tt)""")
			.param("lyDo", lyDo)
			.param("keToan", maKeToan)
			.param("luc", bayGio.atOffset(ZoneOffset.UTC))
			.param("ma", maGiaoDich)
			.param("tt", trangThaiTruoc)
			.update() == 1;
	}

}
