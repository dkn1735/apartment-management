package vn.edu.hust.chungcu.auth.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Câu giữ lượt dùng chung cho tài khoản thật và định danh ảo (spec 0009, mục Câu giữ
 * lượt): khóa dòng, tăng bộ đếm hiệu lực, tự đặt khóa ở lượt thứ {@code n}; không làm gì
 * khi đang khóa. Một câu, tự commit, chạy trước bcrypt. Mọi mốc giờ lấy từ {@code Clock}
 * của nơi gọi, không dùng {@code now()} của PostgreSQL. Câu còn trả số đếm mới, và với
 * bảng có cột dấu cảnh báo thì mở đợt đếm mới sẽ xóa dấu (spec 0035).
 */
final class CauGiuLuot {

	private CauGiuLuot() {
	}

	/**
	 * Câu SQL cho bảng {@code bang}, khóa chính {@code cotKhoa}, bộ đếm {@code cotDem},
	 * cột mốc giờ lượt cuối {@code cotMoc}.
	 */
	static String sql(String bang, String cotKhoa, String cotDem, String cotMoc) {
		return dung(bang, cotKhoa, cotDem, cotMoc, "", "false AS chua_canh_bao");
	}

	/**
	 * Như trên cho bảng có cột dấu {@code cotCanhBao} (spec 0035, AC-3): bộ đếm hiệu lực
	 * cũ bằng 0 là đợt mới nên xóa dấu; câu trả thêm đợt này đã cảnh báo chưa.
	 */
	static String sql(String bang, String cotKhoa, String cotDem, String cotMoc, String cotCanhBao) {
		String datDau = ",\n        %1$s = CASE WHEN cu.dem = 0 THEN NULL ELSE t.%1$s END".formatted(cotCanhBao);
		return dung(bang, cotKhoa, cotDem, cotMoc, datDau, "(t.%s IS NULL) AS chua_canh_bao".formatted(cotCanhBao));
	}

	private static String dung(String bang, String cotKhoa, String cotDem, String cotMoc, String datDau,
			String chuaCanhBao) {
		return """
				WITH cu AS (
				    SELECT %2$s, khoa_tam_den, %4$s,
				           CASE WHEN %4$s > CAST(:moc AS timestamptz) THEN %3$s ELSE 0 END AS dem
				    FROM %1$s
				    WHERE %2$s = :khoa
				    FOR NO KEY UPDATE
				), giu AS (
				    UPDATE %1$s t
				    SET %3$s = CASE WHEN cu.dem + 1 >= :n THEN 0 ELSE cu.dem + 1 END,
				        khoa_tam_den = CASE WHEN cu.dem + 1 >= :n THEN CAST(:den AS timestamptz) END,
				        %4$s = CAST(:now AS timestamptz)%5$s
				    FROM cu
				    WHERE t.%2$s = cu.%2$s
				      AND (cu.khoa_tam_den IS NULL OR cu.khoa_tam_den <= CAST(:now AS timestamptz))
				    RETURNING (t.khoa_tam_den IS NOT NULL) AS vua_khoa, t.%3$s AS dem_moi, %6$s
				)
				SELECT cu.khoa_tam_den AS khoa_cu, giu.vua_khoa, cu.%4$s AS lan_sai_cu, giu.dem_moi,
				       giu.chua_canh_bao
				FROM cu LEFT JOIN giu ON true""".formatted(bang, cotKhoa, cotDem, cotMoc, datDau, chuaCanhBao);
	}

	/** Chạy câu đã dựng với giá trị khóa {@code khoa}; không có dòng thì rỗng. */
	static Optional<KetQuaGiuLuot> chay(JdbcClient jdbc, String sql, String khoa, Instant now, int n,
			Duration thoiGian) {
		return jdbc.sql(sql)
			.param("khoa", khoa)
			.param("now", utc(now))
			.param("moc", utc(now.minus(thoiGian)))
			.param("den", utc(now.plus(thoiGian)))
			.param("n", n)
			.query((rs, rowNum) -> ketQua(rs))
			.optional();
	}

	static OffsetDateTime utc(Instant value) {
		return OffsetDateTime.ofInstant(value, ZoneOffset.UTC);
	}

	private static KetQuaGiuLuot ketQua(ResultSet rs) throws SQLException {
		OffsetDateTime khoaCu = rs.getObject("khoa_cu", OffsetDateTime.class);
		Object vuaKhoa = rs.getObject("vua_khoa");
		OffsetDateTime lanSaiCu = rs.getObject("lan_sai_cu", OffsetDateTime.class);
		// getObject, không getInt: đang khóa thì không UPDATE, hai cột này là NULL
		return new KetQuaGiuLuot((khoaCu != null) ? khoaCu.toInstant() : null, (Boolean) vuaKhoa,
				(lanSaiCu != null) ? lanSaiCu.toInstant() : null, rs.getObject("dem_moi", Integer.class),
				rs.getObject("chua_canh_bao", Boolean.class));
	}

}
