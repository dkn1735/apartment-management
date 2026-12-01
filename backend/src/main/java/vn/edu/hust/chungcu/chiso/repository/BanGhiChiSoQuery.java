package vn.edu.hust.chungcu.chiso.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Đọc bản ghi chỉ số bằng SQL thuần (spec 0018). */
@Repository
public class BanGhiChiSoQuery {

	/** Số kỳ lấy trung bình của mức so sánh. */
	private static final int SO_KY_SO_SANH = 3;

	private static final String CHON = "SELECT * FROM bang_ghi_chi_so ";

	/** Chỉ số của bản ghi đã ghi nhận trước kỳ đang xét, kèm kỳ của nó. */
	public record KyTruoc(BigDecimal chiSo, String ky) {
	}

	private final JdbcClient jdbc;

	public BanGhiChiSoQuery(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<BanGhiChiSoDong> theoMa(String maBanGhi) {
		return this.jdbc.sql(CHON + "WHERE ma_ban_ghi = :ma")
			.param("ma", maBanGhi)
			.query(BanGhiChiSoDong::doc)
			.optional();
	}

	public Optional<BanGhiChiSoDong> cuaKy(String maDongHo, String ky) {
		return this.jdbc.sql(CHON + "WHERE ma_dong_ho = :ma AND ky_ghi_chi_so = :ky")
			.param("ma", maDongHo)
			.param("ky", ky)
			.query(BanGhiChiSoDong::doc)
			.optional();
	}

	/** Khóa dòng tới hết transaction; gọi sau khi đã khóa đồng hồ. */
	public boolean khoaDong(String maBanGhi) {
		return this.jdbc.sql("SELECT ma_ban_ghi FROM bang_ghi_chi_so WHERE ma_ban_ghi = :ma FOR UPDATE")
			.param("ma", maBanGhi)
			.query(String.class)
			.optional()
			.isPresent();
	}

	/**
	 * Khóa và đọc bản ghi của kỳ {@code ky} cùng mọi bản ghi kỳ sau, theo kỳ tăng dần
	 * (spec 0019, AC-7); gọi sau khi đã khóa đồng hồ.
	 */
	public List<BanGhiChiSoDong> khoaTuKy(String maDongHo, String ky) {
		return this.jdbc.sql(CHON + "WHERE ma_dong_ho = :ma AND ky_ghi_chi_so >= :ky ORDER BY ky_ghi_chi_so FOR UPDATE")
			.param("ma", maDongHo)
			.param("ky", ky)
			.query(BanGhiChiSoDong::doc)
			.list();
	}

	/** Kỳ của bản ghi chờ xác minh cũ nhất trước {@code ky} (spec 0019, AC-7). */
	public Optional<String> choCuNhat(String maDongHo, String ky) {
		return this.jdbc.sql("""
				SELECT ky_ghi_chi_so FROM bang_ghi_chi_so
				WHERE ma_dong_ho = :ma AND trang_thai_ghi = 'Chờ xác minh ngoại lệ' AND ky_ghi_chi_so < :ky
				ORDER BY ky_ghi_chi_so LIMIT 1""").param("ma", maDongHo).param("ky", ky).query(String.class).optional();
	}

	/** Rỗng khi chưa có kỳ nào được ghi nhận trước {@code ky}. */
	public Optional<KyTruoc> ghiNhanTruoc(String maDongHo, String ky) {
		return this.jdbc
			.sql(SqlBanGhi.ghiNhanGanNhat("b.chi_so_hien_tai, b.ky_ghi_chi_so", ":ma", " AND b.ky_ghi_chi_so < :ky"))
			.param("ma", maDongHo)
			.param("ky", ky)
			.query((rs, rowNum) -> new KyTruoc(rs.getBigDecimal("chi_so_hien_tai"), rs.getString("ky_ghi_chi_so")))
			.optional();
	}

	/**
	 * Trung bình tiêu thụ của tối đa ba kỳ đã ghi nhận gần nhất trước {@code ky},
	 * PostgreSQL làm tròn 2 chữ số; rỗng khi không có kỳ nào.
	 */
	public Optional<BigDecimal> mucSoSanh(String maDongHo, String ky) {
		return this.jdbc.sql("""
				SELECT ROUND(AVG(t.luong_tieu_thu), 2) FROM (
				    SELECT luong_tieu_thu FROM bang_ghi_chi_so
				    WHERE ma_dong_ho = :ma AND trang_thai_ghi = 'Đã ghi nhận' AND ky_ghi_chi_so < :ky
				    ORDER BY ky_ghi_chi_so DESC LIMIT :soKy) t""")
			.param("ma", maDongHo)
			.param("ky", ky)
			.param("soKy", SO_KY_SO_SANH)
			.query((rs, rowNum) -> Optional.ofNullable(rs.getBigDecimal(1)))
			.single();
	}

}
