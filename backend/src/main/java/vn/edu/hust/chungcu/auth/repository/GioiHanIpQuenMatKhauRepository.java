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

	private static final CauGiuLuot.Cau GIU_LUOT = CauGiuLuot.sql("yeu_cau_dat_lai_ip", "khoa_ip", "so_yeu_cau",
			"lan_cuoi_luc", "canh_bao_luc");

	private static final String XOA_DEM = CauXoaDem.sql("yeu_cau_dat_lai_ip", "so_yeu_cau", "lan_cuoi_luc");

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

	/**
	 * Gỡ chặn (spec 0032, AC-4): xóa đúng dòng đang chặn, điều kiện nằm trong chính câu
	 * {@code DELETE}. Trả mốc hết chặn vừa xóa; rỗng khi không có dòng đang chặn.
	 */
	public Optional<Instant> goChan(String khoaIp, Instant now) {
		return this.jdbc.sql("""
				DELETE FROM yeu_cau_dat_lai_ip
				WHERE khoa_ip = :khoa AND khoa_tam_den > CAST(:now AS timestamptz)
				RETURNING khoa_tam_den""")
			.param("khoa", khoaIp)
			.param("now", CauGiuLuot.utc(now))
			.query((rs, rowNum) -> rs.getObject("khoa_tam_den", java.time.OffsetDateTime.class).toInstant())
			.optional();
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

	/**
	 * Xóa bộ đếm của dòng đang đếm (spec 0034, AC-1); rỗng khi không có dòng đang đếm.
	 */
	public Optional<DemDaXoa> xoaDem(String khoaIp, Instant now, Instant moc) {
		return CauXoaDem.xoa(this.jdbc, XOA_DEM, khoaIp, now, moc);
	}

	public boolean dangChan(String khoaIp, Instant now) {
		return CauXoaDem.dangChan(this.jdbc, "yeu_cau_dat_lai_ip", khoaIp, now);
	}

}
