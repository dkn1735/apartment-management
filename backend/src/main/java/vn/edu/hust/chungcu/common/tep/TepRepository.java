package vn.edu.hust.chungcu.common.tep;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Bảng {@code tep_luu_tru} bằng SQL thuần (spec 0021). */
@Repository
class TepRepository {

	/** Một dòng chèn mới, chưa gắn. */
	record TepMoi(String mucDich, String tenGoc, String loaiNoiDung, long dungLuongByte, String sha256,
			String khoaLuuTru, String maNguoiTai, Instant taiLuc) {
	}

	/** Phần cần để đọc nội dung. */
	record TepDong(String loaiNoiDung, long dungLuongByte, String khoaLuuTru) {
	}

	private final JdbcClient jdbc;

	TepRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Trả mã PostgreSQL sinh ra. */
	String them(TepMoi tep) {
		return this.jdbc.sql("""
				INSERT INTO tep_luu_tru (muc_dich, ten_goc, loai_noi_dung, dung_luong_byte, sha256, khoa_luu_tru,
				    ma_nguoi_tai, tai_luc)
				VALUES (:mucDich, CAST(:tenGoc AS varchar), :loai, :dungLuong, :sha256, :khoa, :nguoiTai, :taiLuc)
				RETURNING ma_tep""")
			.param("mucDich", tep.mucDich())
			.param("tenGoc", tep.tenGoc())
			.param("loai", tep.loaiNoiDung())
			.param("dungLuong", tep.dungLuongByte())
			.param("sha256", tep.sha256())
			.param("khoa", tep.khoaLuuTru())
			.param("nguoiTai", tep.maNguoiTai())
			.param("taiLuc", tep.taiLuc().atOffset(ZoneOffset.UTC))
			.query(String.class)
			.single();
	}

	/** Số dòng được gắn; dòng bị khóa tới hết transaction của người gọi. */
	int gan(String maTep, String mucDich, String maNguoiTai, Instant luc) {
		return this.jdbc.sql("""
				UPDATE tep_luu_tru SET gan_luc = :luc
				WHERE ma_tep = :ma AND muc_dich = :mucDich AND ma_nguoi_tai = :nguoiTai AND gan_luc IS NULL""")
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("ma", maTep)
			.param("mucDich", mucDich)
			.param("nguoiTai", maNguoiTai)
			.update();
	}

	Optional<TepDong> theoMa(String maTep) {
		return this.jdbc.sql("SELECT loai_noi_dung, dung_luong_byte, khoa_luu_tru FROM tep_luu_tru WHERE ma_tep = :ma")
			.param("ma", maTep)
			.query((rs, rowNum) -> new TepDong(rs.getString("loai_noi_dung"), rs.getLong("dung_luong_byte"),
					rs.getString("khoa_luu_tru")))
			.optional();
	}

	/** Số tệp chưa gắn của một người theo mục đích (kể cả dòng quá hạn chưa dọn). */
	int demChuaGan(String maNguoiTai, String mucDich) {
		return this.jdbc.sql(
				"SELECT count(*) FROM tep_luu_tru WHERE ma_nguoi_tai = :nguoi AND muc_dich = :mucDich AND gan_luc IS NULL")
			.param("nguoi", maNguoiTai)
			.param("mucDich", mucDich)
			.query(Integer.class)
			.single();
	}

	List<ThongTinTep> thongTin(Collection<String> maTep) {
		return this.jdbc.sql("""
				SELECT ma_tep, ten_goc, loai_noi_dung, dung_luong_byte FROM tep_luu_tru WHERE ma_tep IN (:ma)""")
			.param("ma", maTep)
			.query((rs, rowNum) -> new ThongTinTep(rs.getString("ma_tep"), rs.getString("ten_goc"),
					rs.getString("loai_noi_dung"), rs.getLong("dung_luong_byte")))
			.list();
	}

	/**
	 * Xóa tệp chưa gắn của chính người tải, đúng mục đích; trả khóa lưu trữ của dòng đã
	 * xóa.
	 */
	Optional<String> xoaChuaGanCua(String maTep, String mucDich, String maNguoiTai) {
		return this.jdbc.sql("""
				DELETE FROM tep_luu_tru
				WHERE ma_tep = :ma AND muc_dich = :mucDich AND ma_nguoi_tai = :nguoi AND gan_luc IS NULL
				RETURNING khoa_luu_tru""")
			.param("ma", maTep)
			.param("mucDich", mucDich)
			.param("nguoi", maNguoiTai)
			.query(String.class)
			.optional();
	}

	List<String> chuaGanTaiTruoc(Instant moc, int toiDa) {
		return this.jdbc.sql("""
				SELECT ma_tep FROM tep_luu_tru WHERE gan_luc IS NULL AND tai_luc <= :moc
				ORDER BY tai_luc LIMIT :toiDa""")
			.param("moc", moc.atOffset(ZoneOffset.UTC))
			.param("toiDa", toiDa)
			.query(String.class)
			.list();
	}

	/** Trả khóa lưu trữ của dòng đã xóa; rỗng khi tệp vừa được gắn hoặc đã mất. */
	Optional<String> xoaNeuChuaGan(String maTep) {
		return this.jdbc.sql("DELETE FROM tep_luu_tru WHERE ma_tep = :ma AND gan_luc IS NULL RETURNING khoa_luu_tru")
			.param("ma", maTep)
			.query(String.class)
			.optional();
	}

}
