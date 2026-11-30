package vn.edu.hust.chungcu.chiso.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Ghi bản ghi chỉ số bằng SQL thuần (spec 0018). Gọi trong transaction của service. */
@Repository
public class BanGhiChiSoGhi {

	/** Số đọc, phần tính theo phân loại và mã tệp ảnh ({@code null} là không có). */
	public record GiaTri(BigDecimal chiSoHienTai, BigDecimal luongTieuThu, String trangThaiGhi, boolean tangBatThuong,
			String ghiChu, String maTepAnh) {
	}

	/**
	 * Một dòng báo sự cố (spec 0019, AC-2); {@code chiSoHienTai} chỉ có khi đứt niêm
	 * phong.
	 */
	public record SuCo(String maDongHo, String ky, String maNvKyThuat, BigDecimal chiSoKyTruoc, String loaiSuCo,
			BigDecimal chiSoHienTai, String trangThaiGhi, String ghiChu, String maTepAnh) {
	}

	/** Quyết định duyệt: lượng và các đầu vào của loại ngoại lệ (spec 0019, AC-8). */
	public record Duyet(String loaiNgoaiLe, BigDecimal luongTieuThu, BigDecimal giaTriQuayVong, BigDecimal chiSoCuoiCu,
			BigDecimal chiSoDauMoi) {
	}

	/** Người, giờ và ghi chú của lần xác minh. */
	public record XacMinh(String maNvbql, String ghiChu, Instant luc) {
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
				    thoi_gian_ghi, anh_minh_chung)
				VALUES (:dongHo, :maNv, :ky, :kyTruoc, :chiSo, CAST(:luong AS numeric), :trangThai, :tang,
				    CAST(:ghiChu AS text), :luc, CAST(:anh AS varchar))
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
			.param("anh", giaTri.maTepAnh())
			.query(String.class)
			.single();
	}

	/** Trả mã PostgreSQL sinh ra. */
	public String baoSuCo(SuCo suCo, Instant luc) {
		return this.jdbc.sql("""
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, trang_thai_ghi, ghi_chu_bat_thuong, loai_su_co, thoi_gian_ghi, anh_minh_chung)
				VALUES (:dongHo, :maNv, :ky, :kyTruoc, CAST(:chiSo AS numeric), :trangThai, :ghiChu, :loai, :luc,
				    CAST(:anh AS varchar))
				RETURNING ma_ban_ghi""")
			.param("dongHo", suCo.maDongHo())
			.param("maNv", suCo.maNvKyThuat())
			.param("ky", suCo.ky())
			.param("kyTruoc", suCo.chiSoKyTruoc())
			.param("chiSo", suCo.chiSoHienTai())
			.param("trangThai", suCo.trangThaiGhi())
			.param("ghiChu", suCo.ghiChu())
			.param("loai", suCo.loaiSuCo())
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("anh", suCo.maTepAnh())
			.query(String.class)
			.single();
	}

	public void duyet(String maBanGhi, Duyet duyet, XacMinh xacMinh) {
		this.jdbc.sql("""
				UPDATE bang_ghi_chi_so SET trang_thai_ghi = 'Đã ghi nhận', luong_tieu_thu = :luong,
				       tang_bat_thuong = false, loai_ngoai_le = :loai,
				       gia_tri_quay_vong = CAST(:quayVong AS numeric), chi_so_cuoi_cu = CAST(:cuoiCu AS numeric),
				       chi_so_dau_moi = CAST(:dauMoi AS numeric), ket_qua_xac_minh = 'Đã duyệt',
				       ma_nvbql_xac_minh = :nv, xac_minh_luc = :luc, ghi_chu_xac_minh = :ghiChu
				WHERE ma_ban_ghi = :ma""")
			.param("luong", duyet.luongTieuThu())
			.param("loai", duyet.loaiNgoaiLe())
			.param("quayVong", duyet.giaTriQuayVong())
			.param("cuoiCu", duyet.chiSoCuoiCu())
			.param("dauMoi", duyet.chiSoDauMoi())
			.param("nv", xacMinh.maNvbql())
			.param("luc", xacMinh.luc().atOffset(ZoneOffset.UTC))
			.param("ghiChu", xacMinh.ghiChu())
			.param("ma", maBanGhi)
			.update();
	}

	/** Giữ số đọc bị từ chối; bản ghi thành đồng hồ lỗi. */
	public void tuChoi(String maBanGhi, XacMinh xacMinh) {
		this.jdbc.sql("""
				UPDATE bang_ghi_chi_so SET trang_thai_ghi = 'Chưa ghi nhận/Đồng hồ lỗi', luong_tieu_thu = NULL,
				       ket_qua_xac_minh = 'Từ chối', ma_nvbql_xac_minh = :nv, xac_minh_luc = :luc,
				       ghi_chu_xac_minh = :ghiChu
				WHERE ma_ban_ghi = :ma""")
			.param("nv", xacMinh.maNvbql())
			.param("luc", xacMinh.luc().atOffset(ZoneOffset.UTC))
			.param("ghiChu", xacMinh.ghiChu())
			.param("ma", maBanGhi)
			.update();
	}

	/**
	 * Đổi mốc kỳ trước của một bản ghi trong dây chuyền (spec 0019, AC-9).
	 * @param luongTieuThu {@code null} là giữ nguyên lượng đang lưu
	 */
	public void doiMoc(String maBanGhi, BigDecimal chiSoKyTruoc, BigDecimal luongTieuThu) {
		this.jdbc.sql("""
				UPDATE bang_ghi_chi_so SET chi_so_ky_truoc = :kyTruoc,
				       luong_tieu_thu = COALESCE(CAST(:luong AS numeric), luong_tieu_thu)
				WHERE ma_ban_ghi = :ma""")
			.param("kyTruoc", chiSoKyTruoc)
			.param("luong", luongTieuThu)
			.param("ma", maBanGhi)
			.update();
	}

	/**
	 * Không đổi người ghi, giờ ghi, kỳ và chỉ số kỳ trước. Ghi lại bản ghi lỗi xóa thông
	 * tin xác minh và loại sự cố, riêng đứt niêm phong được giữ (spec 0019, AC-10).
	 */
	public void sua(String maBanGhi, GiaTri giaTri, String lyDo, String maNguoiSua, Instant luc) {
		this.jdbc.sql("""
				UPDATE bang_ghi_chi_so SET chi_so_hien_tai = :chiSo, luong_tieu_thu = CAST(:luong AS numeric),
				       trang_thai_ghi = :trangThai, tang_bat_thuong = :tang,
				       ghi_chu_bat_thuong = CAST(:ghiChu AS text), ly_do_chinh_sua = :lyDo,
				       anh_minh_chung = CAST(:anh AS varchar), ma_nguoi_sua = :nguoiSua, sua_luc = :luc,
				       loai_su_co = CASE WHEN loai_su_co = 'Đứt niêm phong' THEN loai_su_co END,
				       ket_qua_xac_minh = NULL, ma_nvbql_xac_minh = NULL, xac_minh_luc = NULL,
				       ghi_chu_xac_minh = NULL
				WHERE ma_ban_ghi = :ma""")
			.param("chiSo", giaTri.chiSoHienTai())
			.param("luong", giaTri.luongTieuThu())
			.param("trangThai", giaTri.trangThaiGhi())
			.param("tang", giaTri.tangBatThuong())
			.param("ghiChu", giaTri.ghiChu())
			.param("lyDo", lyDo)
			.param("anh", giaTri.maTepAnh())
			.param("nguoiSua", maNguoiSua)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("ma", maBanGhi)
			.update();
	}

}
