package vn.edu.hust.chungcu.auth.repository;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Bộ đếm yêu cầu đặt lại mật khẩu theo IP, bảng {@code yeu_cau_dat_lai_ip} (spec 0031).
 * Giữ lượt dùng đúng câu của spec 0009; mỗi câu tự commit. Không có hoàn lượt: mọi yêu
 * cầu hợp lệ tính đúng một lượt.
 */
@Repository
public class GioiHanIpQuenMatKhauRepository {

	private static final String GIU_LUOT = CauGiuLuot.sql("yeu_cau_dat_lai_ip", "khoa_ip", "so_yeu_cau",
			"lan_cuoi_luc");

	private final JdbcClient jdbc;

	public GioiHanIpQuenMatKhauRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<KetQuaGiuLuot> giuLuot(String khoaIp, Instant now, int n, Duration thoiGian) {
		this.jdbc.sql("INSERT INTO yeu_cau_dat_lai_ip (khoa_ip) VALUES (:khoa) ON CONFLICT (khoa_ip) DO NOTHING")
			.param("khoa", khoaIp)
			.update();
		return CauGiuLuot.chay(this.jdbc, GIU_LUOT, khoaIp, now, n, thoiGian);
	}

	/** Xóa dòng đã hết tác dụng (AC-12). */
	public int xoaHetTacDung(Instant moc, Instant now) {
		return this.jdbc.sql("""
				DELETE FROM yeu_cau_dat_lai_ip
				WHERE lan_cuoi_luc <= CAST(:moc AS timestamptz)
				  AND (khoa_tam_den IS NULL OR khoa_tam_den <= CAST(:now AS timestamptz))""")
			.param("moc", CauGiuLuot.utc(moc))
			.param("now", CauGiuLuot.utc(now))
			.update();
	}

}
