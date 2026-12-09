package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Câu xóa một dòng đang đếm và câu đọc lại khi không xóa được (spec 0034, AC-1, AC-3).
 * Điều kiện "đang đếm" nằm trong chính câu {@code DELETE}, cùng phép so sánh với
 * {@link CauGiuLuot}, nên không đọc rồi mới xóa.
 */
final class CauXoaDem {

	private CauXoaDem() {
	}

	/** Câu xóa cho bảng {@code bang}, bộ đếm {@code cotDem}, cột mốc {@code cotMoc}. */
	static String sql(String bang, String cotDem, String cotMoc) {
		return """
				DELETE FROM %1$s
				WHERE khoa_ip = :khoa
				  AND %2$s > 0
				  AND %3$s > CAST(:moc AS timestamptz)
				  AND (khoa_tam_den IS NULL OR khoa_tam_den <= CAST(:now AS timestamptz))
				RETURNING %2$s AS so_lan, %3$s AS lan_cuoi""".formatted(bang, cotDem, cotMoc);
	}

	static Optional<DemDaXoa> xoa(JdbcClient jdbc, String sql, String khoaIp, Instant now, Instant moc) {
		return jdbc.sql(sql)
			.param("khoa", khoaIp)
			.param("now", CauGiuLuot.utc(now))
			.param("moc", CauGiuLuot.utc(moc))
			.query((rs, rowNum) -> new DemDaXoa(rs.getInt("so_lan"),
					rs.getObject("lan_cuoi", OffsetDateTime.class).toInstant()))
			.optional();
	}

	static boolean dangChan(JdbcClient jdbc, String bang, String khoaIp, Instant now) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM %s
				               WHERE khoa_ip = :khoa AND khoa_tam_den > CAST(:now AS timestamptz))""".formatted(bang))
			.param("khoa", khoaIp)
			.param("now", CauGiuLuot.utc(now))
			.query(Boolean.class)
			.single();
	}

}
