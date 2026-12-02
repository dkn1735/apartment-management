package vn.edu.hust.chungcu.thanhtoan.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Ghi và đọc {@code bien_nhan_dien_tu} (spec 0028, AC-12, AC-13). Nội dung không bao giờ
 * bị sửa sau khi chèn.
 */
@Repository
public class BienNhanGhi {

	/** Một biên nhận đã lưu. */
	public record DongBienNhan(String maBienNhan, String maGiaoDich, Instant ngayCap, BigDecimal soTien, String noiDung,
			String maKiemTra) {
	}

	private final JdbcClient jdbc;

	public BienNhanGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public String maMoi() {
		return this.jdbc.sql("SELECT 'BN' || lpad(nextval('seq_bien_nhan_dien_tu')::text, 8, '0')")
			.query(String.class)
			.single();
	}

	/** Ghi {@code ngay_cap} tường minh, không dùng {@code DEFAULT now()}. */
	public void chen(DongBienNhan d) {
		this.jdbc.sql("""
				INSERT INTO bien_nhan_dien_tu (ma_bien_nhan, ma_giao_dich, ngay_cap, so_tien_xac_nhan,
				    noi_dung_bien_nhan, ma_kiem_tra)
				VALUES (:ma, :gd, :ngay, :tien, :noiDung, :kiemTra)""")
			.param("ma", d.maBienNhan())
			.param("gd", d.maGiaoDich())
			.param("ngay", d.ngayCap().atOffset(ZoneOffset.UTC))
			.param("tien", d.soTien())
			.param("noiDung", d.noiDung())
			.param("kiemTra", d.maKiemTra())
			.update();
	}

	public Optional<DongBienNhan> theoGiaoDich(String maGiaoDich) {
		return this.jdbc.sql("""
				SELECT ma_bien_nhan, ma_giao_dich, ngay_cap, so_tien_xac_nhan, noi_dung_bien_nhan, ma_kiem_tra
				FROM bien_nhan_dien_tu WHERE ma_giao_dich = :gd""")
			.param("gd", maGiaoDich)
			.query((rs, n) -> new DongBienNhan(rs.getString(1), rs.getString(2), rs.getTimestamp(3).toInstant(),
					rs.getBigDecimal(4), rs.getString(5), rs.getString(6)))
			.optional();
	}

	/** Các giao dịch trong danh sách đã có biên nhận. */
	public Set<String> coBienNhan(List<String> maGiaoDich) {
		if (maGiaoDich.isEmpty()) {
			return Set.of();
		}
		return new HashSet<>(this.jdbc.sql("SELECT ma_giao_dich FROM bien_nhan_dien_tu WHERE ma_giao_dich = ANY(:gd)")
			.param("gd", maGiaoDich.toArray(String[]::new))
			.query(String.class)
			.list());
	}

}
