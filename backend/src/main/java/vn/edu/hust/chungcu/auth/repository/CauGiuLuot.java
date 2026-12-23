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
 * lượt): tăng bộ đếm hiệu lực, tự đặt khóa ở lượt thứ {@code n}; không ghi gì khi đang
 * khóa. Tự commit, chạy trước bcrypt. Mọi mốc giờ lấy từ {@code Clock} của nơi gọi, không
 * dùng {@code now()} của PostgreSQL. Câu còn trả số đếm mới, và với bảng có cột dấu cảnh
 * báo thì mở đợt đếm mới sẽ xóa dấu (spec 0035).
 * <p>
 * Giữ lượt là đúng một {@code UPDATE}. Không khóa dòng bằng {@code SELECT ... FOR} rồi
 * mới {@code UPDATE}: câu khóa cùng dòng hai lần, nên deadlock khi xen với khóa
 * {@code KEY SHARE} của khóa ngoại (ví dụ ghi nhật ký).
 */
final class CauGiuLuot {

	private CauGiuLuot() {
	}

	/** Câu giữ lượt và câu đọc mốc khóa khi {@code giu} không cập nhật dòng nào. */
	record Cau(String giu, String docKhoa) {
	}

	/**
	 * Câu SQL cho bảng {@code bang}, khóa chính {@code cotKhoa}, bộ đếm {@code cotDem},
	 * cột mốc giờ lượt cuối {@code cotMoc}.
	 */
	static Cau sql(String bang, String cotKhoa, String cotDem, String cotMoc) {
		return dung(bang, cotKhoa, cotDem, cotMoc, "", "false");
	}

	/**
	 * Như trên cho bảng có cột dấu {@code cotCanhBao} (spec 0035, AC-3): bộ đếm hiệu lực
	 * cũ bằng 0 là đợt mới nên xóa dấu; câu trả thêm đợt này đã cảnh báo chưa.
	 */
	static Cau sql(String bang, String cotKhoa, String cotDem, String cotMoc, String cotCanhBao) {
		String datDau = ",\n    %1$s = CASE WHEN %2$s = 0 THEN NULL ELSE t.%1$s END".formatted(cotCanhBao,
				dem(cotDem, cotMoc));
		return dung(bang, cotKhoa, cotDem, cotMoc, datDau, "(new.%s IS NULL)".formatted(cotCanhBao));
	}

	/** Bộ đếm hiệu lực trước lượt này. */
	private static String dem(String cotDem, String cotMoc) {
		return "(CASE WHEN t.%2$s > CAST(:moc AS timestamptz) THEN t.%1$s ELSE 0 END)".formatted(cotDem, cotMoc);
	}

	private static Cau dung(String bang, String cotKhoa, String cotDem, String cotMoc, String datDau,
			String chuaCanhBao) {
		String giu = """
				UPDATE %1$s t
				SET %3$s = CASE WHEN %7$s + 1 >= :n THEN 0 ELSE %7$s + 1 END,
				    khoa_tam_den = CASE WHEN %7$s + 1 >= :n THEN CAST(:den AS timestamptz) END,
				    %4$s = CAST(:now AS timestamptz)%5$s
				WHERE t.%2$s = :khoa
				  AND (t.khoa_tam_den IS NULL OR t.khoa_tam_den <= CAST(:now AS timestamptz))
				RETURNING old.khoa_tam_den AS khoa_cu, (new.khoa_tam_den IS NOT NULL) AS vua_khoa,
				          old.%4$s AS lan_sai_cu, new.%3$s AS dem_moi, %6$s AS chua_canh_bao""".formatted(bang, cotKhoa,
				cotDem, cotMoc, datDau, chuaCanhBao, dem(cotDem, cotMoc));
		String docKhoa = "SELECT khoa_tam_den, %3$s AS lan_sai_cu FROM %1$s WHERE %2$s = :khoa".formatted(bang, cotKhoa,
				cotMoc);
		return new Cau(giu, docKhoa);
	}

	/** Chạy câu đã dựng với giá trị khóa {@code khoa}; không có dòng thì rỗng. */
	static Optional<KetQuaGiuLuot> chay(JdbcClient jdbc, Cau cau, String khoa, Instant now, int n, Duration thoiGian) {
		while (true) {
			Optional<KetQuaGiuLuot> giu = jdbc.sql(cau.giu())
				.param("khoa", khoa)
				.param("now", utc(now))
				.param("moc", utc(now.minus(thoiGian)))
				.param("den", utc(now.plus(thoiGian)))
				.param("n", n)
				.query((rs, rowNum) -> new KetQuaGiuLuot(moc(rs, "khoa_cu"), rs.getBoolean("vua_khoa"),
						moc(rs, "lan_sai_cu"), rs.getInt("dem_moi"), rs.getBoolean("chua_canh_bao")))
				.optional();
			if (giu.isPresent()) {
				return giu;
			}
			Optional<KetQuaGiuLuot> dangKhoa = jdbc.sql(cau.docKhoa())
				.param("khoa", khoa)
				.query((rs, rowNum) -> new KetQuaGiuLuot(moc(rs, "khoa_tam_den"), null, moc(rs, "lan_sai_cu"), null,
						null))
				.optional();
			if (dangKhoa.isEmpty() || dangKhoa.get().khoaCuSau(now)) {
				return dangKhoa;
			}
			// Vừa được mở khóa giữa hai câu: giữ lượt lại, không cho qua mà không đếm
		}
	}

	static OffsetDateTime utc(Instant value) {
		return OffsetDateTime.ofInstant(value, ZoneOffset.UTC);
	}

	private static Instant moc(ResultSet rs, String cot) throws SQLException {
		OffsetDateTime giaTri = rs.getObject(cot, OffsetDateTime.class);
		return (giaTri != null) ? giaTri.toInstant() : null;
	}

}
