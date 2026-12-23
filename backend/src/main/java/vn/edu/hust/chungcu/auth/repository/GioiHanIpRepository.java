package vn.edu.hust.chungcu.auth.repository;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Bộ đếm đăng nhập sai theo IP, bảng {@code dang_nhap_sai_ip} (spec 0030). Giữ lượt dùng
 * đúng câu của spec 0009; mỗi câu tự commit.
 */
@Repository
public class GioiHanIpRepository {

	private static final CauGiuLuot.Cau GIU_LUOT = CauGiuLuot.sql("dang_nhap_sai_ip", "khoa_ip", "so_lan_sai",
			"lan_sai_cuoi_luc", "canh_bao_luc");

	private static final String XOA_DEM = CauXoaDem.sql("dang_nhap_sai_ip", "so_lan_sai", "lan_sai_cuoi_luc");

	private final JdbcClient jdbc;

	public GioiHanIpRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public Optional<KetQuaGiuLuot> giuLuot(String khoaIp, Instant now, int n, Duration thoiGian) {
		this.jdbc.sql("INSERT INTO dang_nhap_sai_ip (khoa_ip) VALUES (:khoa) ON CONFLICT (khoa_ip) DO NOTHING")
			.param("khoa", khoaIp)
			.update();
		return CauGiuLuot.chay(this.jdbc, GIU_LUOT, khoaIp, now, n, thoiGian);
	}

	/**
	 * Hoàn lượt vừa là lượt đặt chặn tới {@code den} (AC-3): trả lại 19 lượt và mốc cũ.
	 * Chỉ chạy khi dòng vẫn bị chặn đúng mốc đó.
	 */
	public int hoanLuotDatChan(String khoaIp, int n, Instant lanSaiCu, Instant den) {
		return this.jdbc.sql("""
				UPDATE dang_nhap_sai_ip
				SET khoa_tam_den = NULL, so_lan_sai = :n - 1, lan_sai_cuoi_luc = CAST(:cu AS timestamptz)
				WHERE khoa_ip = :khoa AND khoa_tam_den = CAST(:den AS timestamptz)""")
			.param("khoa", khoaIp)
			.param("n", n)
			.param("cu", (lanSaiCu != null) ? CauGiuLuot.utc(lanSaiCu) : null, java.sql.Types.TIMESTAMP_WITH_TIMEZONE)
			.param("den", CauGiuLuot.utc(den))
			.update();
	}

	/**
	 * Hoàn lượt thường (AC-3). Có lượt khác chen vào sau thì giữ mốc của lượt đó.
	 */
	public int hoanLuotThuong(String khoaIp, Instant lanSaiCu, Instant now) {
		return this.jdbc.sql("""
				UPDATE dang_nhap_sai_ip
				SET so_lan_sai = so_lan_sai - 1,
				    lan_sai_cuoi_luc = CASE WHEN lan_sai_cuoi_luc = CAST(:now AS timestamptz)
				                            THEN CAST(:cu AS timestamptz) ELSE lan_sai_cuoi_luc END
				WHERE khoa_ip = :khoa AND so_lan_sai > 0
				  AND (khoa_tam_den IS NULL OR khoa_tam_den <= CAST(:now AS timestamptz))""")
			.param("khoa", khoaIp)
			.param("now", CauGiuLuot.utc(now))
			.param("cu", (lanSaiCu != null) ? CauGiuLuot.utc(lanSaiCu) : null, java.sql.Types.TIMESTAMP_WITH_TIMEZONE)
			.update();
	}

	/**
	 * Gỡ chặn (spec 0032, AC-4): xóa đúng dòng đang chặn, điều kiện nằm trong chính câu
	 * {@code DELETE}. Trả mốc hết chặn vừa xóa; rỗng khi không có dòng đang chặn.
	 */
	public Optional<Instant> goChan(String khoaIp, Instant now) {
		return this.jdbc.sql("""
				DELETE FROM dang_nhap_sai_ip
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
				DELETE FROM dang_nhap_sai_ip
				WHERE lan_sai_cuoi_luc <= CAST(:moc AS timestamptz)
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
		return CauXoaDem.dangChan(this.jdbc, "dang_nhap_sai_ip", khoaIp, now);
	}

}
