package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Hàng chờ cảnh báo IP bị bỏ vì vượt trần và lịch sử thư tóm tắt (spec 0037). Mọi thao
 * tác ghi, rút và gom chạy dưới khóa trần của {@link CanhBaoIpRepository#khoaTran()}.
 */
@Repository
public class HangChoCanhBaoIpRepository {

	private final JdbcClient jdbc;

	public HangChoCanhBaoIpRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Một dòng chờ vừa được gán vào thư tóm tắt. */
	public record DongCho(MucCanhBaoIp muc, LoaiChanIp loai, String khoaIp, int soLanBo, Instant boDauLuc,
			Instant boCuoiLuc) {
	}

	/**
	 * Ghi một lần bỏ: chèn dòng chờ mới hoặc cộng thêm một lần vào dòng chờ có sẵn
	 * (AC-1).
	 */
	public void ghiBiBo(MucCanhBaoIp muc, LoaiChanIp loai, String khoaIp, Instant now) {
		this.jdbc.sql("""
				INSERT INTO canh_bao_ip_bi_bo (muc, loai, khoa_ip, so_lan_bo, bo_dau_luc, bo_cuoi_luc)
				VALUES (:muc, :loai, :khoa, 1, CAST(:now AS timestamptz), CAST(:now AS timestamptz))
				ON CONFLICT (muc, loai, khoa_ip) WHERE ma_tom_tat IS NULL
				DO UPDATE SET so_lan_bo = canh_bao_ip_bi_bo.so_lan_bo + 1,
				              bo_cuoi_luc = GREATEST(canh_bao_ip_bi_bo.bo_cuoi_luc, EXCLUDED.bo_cuoi_luc)""")
			.param("muc", muc.name())
			.param("loai", loai.name())
			.param("khoa", khoaIp)
			.param("now", CauGiuLuot.utc(now))
			.update();
	}

	/**
	 * Rút dòng chờ của IP vừa được báo riêng; dòng đã gán vào thư không bị đụng (AC-3).
	 */
	public void rutKhoi(MucCanhBaoIp muc, LoaiChanIp loai, String khoaIp) {
		this.jdbc.sql("""
				DELETE FROM canh_bao_ip_bi_bo
				WHERE muc = :muc AND loai = :loai AND khoa_ip = :khoa AND ma_tom_tat IS NULL""")
			.param("muc", muc.name())
			.param("loai", loai.name())
			.param("khoa", khoaIp)
			.update();
	}

	/** Đã có thư tóm tắt nào xếp sau {@code moc} (không tính chính mốc) chưa (AC-4). */
	public boolean coTomTatSau(Instant moc) {
		return this.jdbc
			.sql("SELECT EXISTS (SELECT 1 FROM tom_tat_canh_bao_ip WHERE gui_luc > CAST(:moc AS timestamptz))")
			.param("moc", CauGiuLuot.utc(moc))
			.query(Boolean.class)
			.single();
	}

	public boolean coDongCho() {
		return this.jdbc.sql("SELECT EXISTS (SELECT 1 FROM canh_bao_ip_bi_bo WHERE ma_tom_tat IS NULL)")
			.query(Boolean.class)
			.single();
	}

	/** Chèn dòng thư tóm tắt với ba số tạm bằng 0 và trả mã (AC-5). */
	public String taoTomTat(Instant now) {
		return this.jdbc.sql("""
				INSERT INTO tom_tat_canh_bao_ip (gui_luc, so_ip_sap_chan, so_ip_da_chan, so_nguoi_nhan)
				VALUES (CAST(:now AS timestamptz), 0, 0, 0)
				RETURNING ma""").param("now", CauGiuLuot.utc(now)).query(String.class).single();
	}

	/** Gán mọi dòng chờ vào thư và đọc đúng các dòng đó trong một câu (AC-5). */
	public List<DongCho> ganCho(String maTomTat) {
		return this.jdbc.sql("""
				UPDATE canh_bao_ip_bi_bo SET ma_tom_tat = :ma
				WHERE ma_tom_tat IS NULL
				RETURNING muc, loai, khoa_ip, so_lan_bo, bo_dau_luc, bo_cuoi_luc""")
			.param("ma", maTomTat)
			.query((rs, rowNum) -> new DongCho(MucCanhBaoIp.valueOf(rs.getString("muc")),
					LoaiChanIp.valueOf(rs.getString("loai")), rs.getString("khoa_ip"), rs.getInt("so_lan_bo"),
					rs.getObject("bo_dau_luc", OffsetDateTime.class).toInstant(),
					rs.getObject("bo_cuoi_luc", OffsetDateTime.class).toInstant()))
			.list();
	}

	public void capNhatTomTat(String ma, int soIpSapChan, int soIpDaChan, int soNguoiNhan) {
		this.jdbc.sql("""
				UPDATE tom_tat_canh_bao_ip
				SET so_ip_sap_chan = :sapChan, so_ip_da_chan = :daChan, so_nguoi_nhan = :nguoiNhan
				WHERE ma = :ma""")
			.param("ma", ma)
			.param("sapChan", soIpSapChan)
			.param("daChan", soIpDaChan)
			.param("nguoiNhan", soNguoiNhan)
			.update();
	}

	/** Xóa thư tóm tắt cũ hơn {@code moc}; dòng đã gán bị xóa theo CASCADE (AC-11). */
	public int xoaTomTatTruoc(Instant moc) {
		return this.jdbc.sql("DELETE FROM tom_tat_canh_bao_ip WHERE gui_luc < CAST(:moc AS timestamptz)")
			.param("moc", CauGiuLuot.utc(moc))
			.update();
	}

	/** Xóa dòng chờ cũ hơn {@code moc}, phòng khi job tóm tắt bị tắt (AC-11). */
	public int xoaChoTruoc(Instant moc) {
		return this.jdbc
			.sql("DELETE FROM canh_bao_ip_bi_bo WHERE ma_tom_tat IS NULL AND bo_cuoi_luc < CAST(:moc AS timestamptz)")
			.param("moc", CauGiuLuot.utc(moc))
			.update();
	}

}
