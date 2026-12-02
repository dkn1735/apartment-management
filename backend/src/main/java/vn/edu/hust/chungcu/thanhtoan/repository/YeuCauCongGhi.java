package vn.edu.hust.chungcu.thanhtoan.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Ghi và đọc {@code yeu_cau_thanh_toan_cong} (spec 0028). Chỉ phân hệ {@code thanhtoan}
 * dùng; mọi thao tác ghi chạy dưới khóa thông báo của nơi gọi.
 */
@Repository
public class YeuCauCongGhi {

	/** Một yêu cầu cổng; {@code trangThai} là giá trị cột. */
	public record DongYeuCau(String maYeuCau, String maThongBaoPhi, String maCuDan, BigDecimal soTien, Instant taoLuc,
			Instant hetHanLuc, String trangThai, String urlThanhToan, String maGiaoDich, Instant phanHoiLuc) {
	}

	/** Kết quả IPN cần ghi lên yêu cầu (AC-8). */
	public record PhanHoi(String maPhanHoiCong, String maGiaoDichCong, String nganHang, Instant luc,
			String thamSoJson) {
	}

	private static final String CHON = """
			SELECT ma_yeu_cau, ma_thong_bao_phi, ma_cu_dan, so_tien, tao_luc, het_han_luc, trang_thai,
			       url_thanh_toan, ma_giao_dich, phan_hoi_luc
			FROM yeu_cau_thanh_toan_cong
			""";

	private final JdbcClient jdbc;

	public YeuCauCongGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Mã kế tiếp, lấy trước để dựng URL rồi chèn tường minh (AC-3). */
	public String maMoi() {
		return this.jdbc.sql("SELECT 'TT' || lpad(nextval('seq_yeu_cau_thanh_toan_cong')::text, 8, '0')")
			.query(String.class)
			.single();
	}

	/** Đổi yêu cầu chờ đã quá hạn của thông báo thành {@code 'Hết hạn'} (AC-3 bước 3). */
	public int danhDauHetHan(String maThongBaoPhi, Instant bayGio) {
		return this.jdbc.sql("""
				UPDATE yeu_cau_thanh_toan_cong SET trang_thai = 'Hết hạn'
				WHERE ma_thong_bao_phi = :tbp AND trang_thai = 'Chờ thanh toán' AND het_han_luc <= :luc""")
			.param("tbp", maThongBaoPhi)
			.param("luc", utc(bayGio))
			.update();
	}

	/** Yêu cầu mở của thông báo theo {@code bayGio}. */
	public Optional<DongYeuCau> dangMo(String maThongBaoPhi, Instant bayGio) {
		return this.jdbc.sql(CHON + """
				WHERE ma_thong_bao_phi = :tbp AND trang_thai = 'Chờ thanh toán' AND het_han_luc > :luc""")
			.param("tbp", maThongBaoPhi)
			.param("luc", utc(bayGio))
			.query(YeuCauCongGhi::dong)
			.optional();
	}

	/** Yêu cầu mở theo lô thông báo, khóa là mã thông báo. */
	public Map<String, DongYeuCau> dangMoTheo(String[] maThongBaoPhi, Instant bayGio) {
		Map<String, DongYeuCau> ketQua = new HashMap<>();
		this.jdbc.sql(CHON + """
				WHERE ma_thong_bao_phi = ANY(:tbp) AND trang_thai = 'Chờ thanh toán' AND het_han_luc > :luc""")
			.param("tbp", maThongBaoPhi)
			.param("luc", utc(bayGio))
			.query(YeuCauCongGhi::dong)
			.list()
			.forEach(d -> ketQua.put(d.maThongBaoPhi(), d));
		return ketQua;
	}

	public void chen(DongYeuCau d) {
		this.jdbc.sql("""
				INSERT INTO yeu_cau_thanh_toan_cong (ma_yeu_cau, ma_thong_bao_phi, ma_cu_dan, so_tien, tao_luc,
				    het_han_luc, trang_thai, url_thanh_toan)
				VALUES (:ma, :tbp, :cuDan, :tien, :tao, :han, 'Chờ thanh toán', :url)""")
			.param("ma", d.maYeuCau())
			.param("tbp", d.maThongBaoPhi())
			.param("cuDan", d.maCuDan())
			.param("tien", d.soTien())
			.param("tao", utc(d.taoLuc()))
			.param("han", utc(d.hetHanLuc()))
			.param("url", d.urlThanhToan())
			.update();
	}

	public Optional<DongYeuCau> doc(String maYeuCau) {
		return this.jdbc.sql(CHON + "WHERE ma_yeu_cau = :ma")
			.param("ma", maYeuCau)
			.query(YeuCauCongGhi::dong)
			.optional();
	}

	/** Đọc lại dưới khóa {@code FOR UPDATE}, sau khi đã khóa thông báo (AC-7 bước 3). */
	public Optional<DongYeuCau> docVaKhoa(String maYeuCau) {
		return this.jdbc.sql(CHON + "WHERE ma_yeu_cau = :ma FOR UPDATE")
			.param("ma", maYeuCau)
			.query(YeuCauCongGhi::dong)
			.optional();
	}

	/**
	 * Ghi kết quả IPN và trạng thái mới; {@code maGiaoDich} chỉ có khi IPN thành công
	 * (AC-8).
	 */
	public void ghiKetQua(String maYeuCau, String trangThai, String maGiaoDich, PhanHoi p) {
		this.jdbc.sql("""
				UPDATE yeu_cau_thanh_toan_cong SET trang_thai = :tt, ma_giao_dich = :gd, ma_phan_hoi_cong = :rsp,
				       ma_giao_dich_cong = :gdCong, ngan_hang = :nh, phan_hoi_luc = :luc,
				       tham_so_phan_hoi = CAST(:ts AS jsonb)
				WHERE ma_yeu_cau = :ma""")
			.param("tt", trangThai)
			.param("gd", maGiaoDich)
			.param("rsp", p.maPhanHoiCong())
			.param("gdCong", p.maGiaoDichCong())
			.param("nh", p.nganHang())
			.param("luc", utc(p.luc()))
			.param("ts", p.thamSoJson())
			.param("ma", maYeuCau)
			.update();
	}

	/**
	 * Lưu tham số thô của IPN sai số tiền, chỉ lần đầu ({@code phan_hoi_luc} còn null);
	 * trạng thái không đổi (AC-7 bước 5).
	 */
	public void ghiSaiSoTien(String maYeuCau, PhanHoi p) {
		this.jdbc.sql("""
				UPDATE yeu_cau_thanh_toan_cong SET ma_phan_hoi_cong = :rsp, ma_giao_dich_cong = :gdCong,
				       ngan_hang = :nh, phan_hoi_luc = :luc, tham_so_phan_hoi = CAST(:ts AS jsonb)
				WHERE ma_yeu_cau = :ma AND phan_hoi_luc IS NULL""")
			.param("rsp", p.maPhanHoiCong())
			.param("gdCong", p.maGiaoDichCong())
			.param("nh", p.nganHang())
			.param("luc", utc(p.luc()))
			.param("ts", p.thamSoJson())
			.param("ma", maYeuCau)
			.update();
	}

	private static Object utc(Instant i) {
		return (i == null) ? null : i.atOffset(ZoneOffset.UTC);
	}

	private static Instant gio(ResultSet rs, String cot) throws SQLException {
		var ts = rs.getTimestamp(cot);
		return (ts == null) ? null : ts.toInstant();
	}

	private static DongYeuCau dong(ResultSet rs, int n) throws SQLException {
		return new DongYeuCau(rs.getString("ma_yeu_cau"), rs.getString("ma_thong_bao_phi"), rs.getString("ma_cu_dan"),
				rs.getBigDecimal("so_tien"), gio(rs, "tao_luc"), gio(rs, "het_han_luc"), rs.getString("trang_thai"),
				rs.getString("url_thanh_toan"), rs.getString("ma_giao_dich"), gio(rs, "phan_hoi_luc"));
	}

}
