package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Đợt gộp thư cảnh báo IP và thành viên của đợt (spec 0041). Mọi thao tác ghi chạy dưới
 * khóa trần của {@link CanhBaoIpRepository#khoaTran()}. Chỉ trả dữ liệu thô.
 */
@Repository
public class DotGopCanhBaoIpRepository {

	private final JdbcClient jdbc;

	public DotGopCanhBaoIpRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Đợt đang mở của mức: chưa đóng và chưa tới {@code het_luc} (AC-4, AC-6). */
	public Optional<DotMo> timDotMo(MucCanhBaoIp muc, Instant now) {
		return this.jdbc.sql("""
				SELECT d.ma,
				       (SELECT count(*) FROM canh_bao_ip_da_gui g WHERE g.ma_dot = d.ma) AS so_thanh_vien
				FROM dot_gop_canh_bao_ip d
				WHERE d.muc = :muc AND d.dong_luc IS NULL AND d.het_luc > CAST(:now AS timestamptz)""")
			.param("muc", muc.name())
			.param("now", CauGiuLuot.utc(now))
			.query((rs, rowNum) -> new DotMo(rs.getString("ma"), rs.getInt("so_thanh_vien")))
			.optional();
	}

	/**
	 * Mở đợt mới; không làm gì khi mức đã có đợt chưa đóng, kể cả đợt quá hạn (AC-6).
	 */
	public void moDot(MucCanhBaoIp muc, Instant now, Instant het) {
		this.jdbc.sql("""
				INSERT INTO dot_gop_canh_bao_ip (muc, mo_luc, het_luc)
				VALUES (:muc, CAST(:now AS timestamptz), CAST(:het AS timestamptz))
				ON CONFLICT (muc) WHERE dong_luc IS NULL DO NOTHING""")
			.param("muc", muc.name())
			.param("now", CauGiuLuot.utc(now))
			.param("het", CauGiuLuot.utc(het))
			.update();
	}

	/**
	 * Ghi một thành viên; trả 0 khi bộ (loại, khóa IP) đã có trong đợt (AC-4, AC-5).
	 */
	public int ghiThanhVien(String maDot, MucCanhBaoIp muc, LoaiChanIp loai, String khoaIp, Integer soLan,
			Instant mocLuc, Instant now) {
		return this.jdbc.sql("""
				INSERT INTO canh_bao_ip_da_gui (muc, loai, khoa_ip, gui_luc, ma_dot, so_lan, moc_luc)
				VALUES (:muc, :loai, :khoa, CAST(:now AS timestamptz), :maDot, CAST(:soLan AS integer),
				        CAST(:moc AS timestamptz))
				ON CONFLICT (ma_dot, loai, khoa_ip) WHERE ma_dot IS NOT NULL DO NOTHING""")
			.param("muc", muc.name())
			.param("loai", loai.name())
			.param("khoa", khoaIp)
			.param("now", CauGiuLuot.utc(now))
			.param("maDot", maDot)
			.param("soLan", soLan)
			.param("moc", CauGiuLuot.utc(mocLuc))
			.update();
	}

	/** Đợt chưa đóng đã tới {@code het_luc}, xếp theo mức (AC-7 bước 2). */
	public List<DotDenHan> dotDenHan(Instant now) {
		return this.jdbc.sql("""
				SELECT ma, muc, mo_luc, het_luc FROM dot_gop_canh_bao_ip
				WHERE dong_luc IS NULL AND het_luc <= CAST(:now AS timestamptz)
				ORDER BY muc, mo_luc""")
			.param("now", CauGiuLuot.utc(now))
			.query((rs, rowNum) -> new DotDenHan(rs.getString("ma"), MucCanhBaoIp.valueOf(rs.getString("muc")),
					rs.getObject("mo_luc", OffsetDateTime.class).toInstant(),
					rs.getObject("het_luc", OffsetDateTime.class).toInstant()))
			.list();
	}

	/** Thành viên theo lúc vào đợt rồi theo mã (AC-7 bước 3). */
	public List<IpTrongDot> thanhVien(String maDot) {
		return this.jdbc.sql("""
				SELECT loai, khoa_ip, so_lan, moc_luc FROM canh_bao_ip_da_gui
				WHERE ma_dot = :ma ORDER BY gui_luc, ma""")
			.param("ma", maDot)
			.query((rs, rowNum) -> new IpTrongDot(LoaiChanIp.valueOf(rs.getString("loai")), rs.getString("khoa_ip"),
					rs.getObject("so_lan", Integer.class), rs.getObject("moc_luc", OffsetDateTime.class).toInstant()))
			.list();
	}

	public void dong(String maDot, Instant now, int soIp, int soNguoiNhan) {
		this.jdbc.sql("""
				UPDATE dot_gop_canh_bao_ip
				SET dong_luc = CAST(:now AS timestamptz), so_ip = :soIp, so_nguoi_nhan = :soNguoiNhan
				WHERE ma = :ma""")
			.param("ma", maDot)
			.param("now", CauGiuLuot.utc(now))
			.param("soIp", soIp)
			.param("soNguoiNhan", soNguoiNhan)
			.update();
	}

	/** Xóa đợt có {@code mo_luc} cũ hơn {@code moc}, kể cả đợt chưa đóng (AC-12). */
	public int xoaTruoc(Instant moc) {
		return this.jdbc.sql("DELETE FROM dot_gop_canh_bao_ip WHERE mo_luc < CAST(:moc AS timestamptz)")
			.param("moc", CauGiuLuot.utc(moc))
			.update();
	}

}
