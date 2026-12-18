package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Dấu cảnh báo trên hai bảng đếm và lịch sử {@code canh_bao_ip_da_gui} (spec 0035). Tên
 * bảng và cột cố định theo loại, không bao giờ lấy từ chuỗi của người gọi.
 */
@Repository
public class CanhBaoIpRepository {

	/** Khóa {@code pg_advisory_xact_lock} của trần cảnh báo; một hằng cố định. */
	static final long KHOA_CANH_BAO_IP = 800_835L;

	private static final String DANH_DAU_DANG_NHAP = danhDau("dang_nhap_sai_ip", "so_lan_sai", "lan_sai_cuoi_luc");

	private static final String DANH_DAU_QUEN_MAT_KHAU = danhDau("yeu_cau_dat_lai_ip", "so_yeu_cau", "lan_cuoi_luc");

	private final JdbcClient jdbc;

	public CanhBaoIpRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Số đếm và mốc lượt cuối của dòng vừa đánh dấu. */
	public record DongDanhDau(int soLan, Instant lanCuoi) {
	}

	/** Tuần tự hóa phần đếm trần và chèn lịch sử; nhả khi transaction kết thúc. */
	public void khoaTran() {
		this.jdbc.sql("SELECT pg_advisory_xact_lock(:khoa)").param("khoa", KHOA_CANH_BAO_IP).query(Object.class).list();
	}

	/**
	 * Số thư của một mức đã xếp sau {@code tu}, mỗi mức có trần riêng (spec 0041, AC-2):
	 * thư riêng theo {@code gui_luc} cộng đợt gộp có ít nhất một thành viên, đếm theo lúc
	 * đóng (đợt chưa đóng luôn tính). Một đợt tính đúng một chỗ.
	 */
	public long demDaGuiTu(MucCanhBaoIp muc, Instant tu) {
		return this.jdbc.sql("""
				SELECT
				  (SELECT count(*) FROM canh_bao_ip_da_gui
				   WHERE muc = :muc AND ma_dot IS NULL AND gui_luc > CAST(:tu AS timestamptz))
				+ (SELECT count(*) FROM dot_gop_canh_bao_ip d
				   WHERE d.muc = :muc
				     AND (d.dong_luc IS NULL OR d.dong_luc > CAST(:tu AS timestamptz))
				     AND EXISTS (SELECT 1 FROM canh_bao_ip_da_gui g WHERE g.ma_dot = d.ma))""")
			.param("muc", muc.name())
			.param("tu", CauGiuLuot.utc(tu))
			.query(Long.class)
			.single();
	}

	/**
	 * Đánh dấu đợt đếm hiện tại là đã cảnh báo (AC-3, AC-4). Rỗng khi dòng đã được đánh
	 * dấu, không còn đạt mức, hết cửa sổ, đang bị chặn hoặc đã bị xóa.
	 */
	public Optional<DongDanhDau> danhDau(LoaiChanIp loai, String khoaIp, Instant now, GioiHanLoai gioiHan) {
		String sql = (loai == LoaiChanIp.DANG_NHAP) ? DANH_DAU_DANG_NHAP : DANH_DAU_QUEN_MAT_KHAU;
		return this.jdbc.sql(sql)
			.param("khoa", khoaIp)
			.param("now", CauGiuLuot.utc(now))
			.param("moc", CauGiuLuot.utc(now.minus(gioiHan.thoiGian())))
			.param("nguong", gioiHan.nguong())
			.query((rs, rowNum) -> new DongDanhDau(rs.getInt("so_lan"),
					rs.getObject("lan_cuoi", OffsetDateTime.class).toInstant()))
			.optional();
	}

	public void ghiDaGui(MucCanhBaoIp muc, LoaiChanIp loai, String khoaIp, Instant now) {
		this.jdbc.sql("""
				INSERT INTO canh_bao_ip_da_gui (muc, loai, khoa_ip, gui_luc)
				VALUES (:muc, :loai, :khoa, CAST(:now AS timestamptz))""")
			.param("muc", muc.name())
			.param("loai", loai.name())
			.param("khoa", khoaIp)
			.param("now", CauGiuLuot.utc(now))
			.update();
	}

	/** Xóa lịch sử cũ hơn {@code moc} (AC-12); trả số dòng đã xóa. */
	public int xoaTruoc(Instant moc) {
		return this.jdbc.sql("DELETE FROM canh_bao_ip_da_gui WHERE gui_luc < CAST(:moc AS timestamptz)")
			.param("moc", CauGiuLuot.utc(moc))
			.update();
	}

	private static String danhDau(String bang, String cotDem, String cotMoc) {
		return """
				UPDATE %1$s
				SET canh_bao_luc = CAST(:now AS timestamptz)
				WHERE khoa_ip = :khoa
				  AND canh_bao_luc IS NULL
				  AND %2$s * 4 >= CAST(:nguong AS integer) * 3
				  AND %3$s > CAST(:moc AS timestamptz)
				  AND (khoa_tam_den IS NULL OR khoa_tam_den <= CAST(:now AS timestamptz))
				RETURNING %2$s AS so_lan, %3$s AS lan_cuoi""".formatted(bang, cotDem, cotMoc);
	}

}
