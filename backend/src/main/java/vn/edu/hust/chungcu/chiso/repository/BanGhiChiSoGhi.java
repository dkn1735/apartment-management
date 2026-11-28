package vn.edu.hust.chungcu.chiso.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Ghi bản ghi chỉ số bằng SQL thuần (spec 0018). Gọi trong transaction của service. */
@Repository
public class BanGhiChiSoGhi {

	/** Số đọc và phần tính theo phân loại. */
	public record GiaTri(BigDecimal chiSoHienTai, BigDecimal luongTieuThu, String trangThaiGhi, boolean tangBatThuong,
			String ghiChu) {
	}

	private final JdbcClient jdbc;

	public BanGhiChiSoGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Trả mã PostgreSQL sinh ra. */
	public String them(String maDongHo, String ky, String maNvKyThuat, BigDecimal chiSoKyTruoc, GiaTri giaTri,
			Instant luc) {
		return this.jdbc.sql("""
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, luong_tieu_thu, trang_thai_ghi, tang_bat_thuong, ghi_chu_bat_thuong,
				    thoi_gian_ghi)
				VALUES (:dongHo, :maNv, :ky, :kyTruoc, :chiSo, CAST(:luong AS numeric), :trangThai, :tang,
				    CAST(:ghiChu AS text), :luc)
				RETURNING ma_ban_ghi""")
			.param("dongHo", maDongHo)
			.param("maNv", maNvKyThuat)
			.param("ky", ky)
			.param("kyTruoc", chiSoKyTruoc)
			.param("chiSo", giaTri.chiSoHienTai())
			.param("luong", giaTri.luongTieuThu())
			.param("trangThai", giaTri.trangThaiGhi())
			.param("tang", giaTri.tangBatThuong())
			.param("ghiChu", giaTri.ghiChu())
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.query(String.class)
			.single();
	}

	/** Không đổi người ghi, giờ ghi, kỳ và chỉ số kỳ trước. */
	public void sua(String maBanGhi, GiaTri giaTri, String lyDo, String maNguoiSua, Instant luc) {
		this.jdbc.sql("""
				UPDATE bang_ghi_chi_so SET chi_so_hien_tai = :chiSo, luong_tieu_thu = CAST(:luong AS numeric),
				       trang_thai_ghi = :trangThai, tang_bat_thuong = :tang,
				       ghi_chu_bat_thuong = CAST(:ghiChu AS text), ly_do_chinh_sua = :lyDo,
				       ma_nguoi_sua = :nguoiSua, sua_luc = :luc
				WHERE ma_ban_ghi = :ma""")
			.param("chiSo", giaTri.chiSoHienTai())
			.param("luong", giaTri.luongTieuThu())
			.param("trangThai", giaTri.trangThaiGhi())
			.param("tang", giaTri.tangBatThuong())
			.param("ghiChu", giaTri.ghiChu())
			.param("lyDo", lyDo)
			.param("nguoiSua", maNguoiSua)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("ma", maBanGhi)
			.update();
	}

}
