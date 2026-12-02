package vn.edu.hust.chungcu.bieuphi.repository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;

/**
 * Ghi biểu phí bằng SQL thuần (spec 0023). Mọi lệnh chạy trong transaction của service;
 * lỗi ràng buộc để nguyên cho service đổi nghĩa. Không có lệnh xóa hay sửa giá.
 */
@Repository
public class BieuPhiGhi {

	/** Phiên bản mới; {@code donGia} null với điện và nước. */
	public record Moi(KhoanBieuPhi khoan, LocalDate ngayHieuLuc, Long donGia, String canCu, String maKeToan) {
	}

	private final JdbcClient jdbc;

	public BieuPhiGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Chèn một phiên bản, trả mã PostgreSQL sinh ra. */
	public String them(Moi moi, Instant luc) {
		return this.jdbc.sql("""
				INSERT INTO bieu_phi_dich_vu (ma_ke_toan_cau_hinh, ten_bieu_phi, loai_dich_vu, loai_phuong_tien,
				    don_gia_dinh_muc, don_vi_tinh, ngay_hieu_luc, trang_thai_hieu_luc, can_cu, ban_hanh_luc)
				VALUES (:maKeToan, :ten, :loai, CAST(:phuongTien AS varchar), CAST(:donGia AS numeric), :donVi, :ngay,
				    'Đã ban hành', CAST(:canCu AS varchar), :luc)
				RETURNING ma_bieu_phi""")
			.param("maKeToan", moi.maKeToan())
			.param("ten", moi.khoan().tenKhoan())
			.param("loai", moi.khoan().loaiDichVu())
			.param("phuongTien", moi.khoan().loaiPhuongTien())
			.param("donGia", moi.donGia())
			.param("donVi", moi.khoan().donViTinh())
			.param("ngay", moi.ngayHieuLuc())
			.param("canCu", moi.canCu())
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.query(String.class)
			.single();
	}

	/** Chèn một bậc; {@code denMuc} null ở bậc cuối. */
	public void themBac(String maBieuPhi, int thuTu, Integer denMuc, long donGia) {
		this.jdbc.sql("""
				INSERT INTO bac_gia_bieu_phi (ma_bieu_phi, thu_tu, den_muc, don_gia)
				VALUES (:ma, :thuTu, CAST(:denMuc AS integer), :donGia)""")
			.param("ma", maBieuPhi)
			.param("thuTu", thuTu)
			.param("denMuc", denMuc)
			.param("donGia", donGia)
			.update();
	}

	/** Hủy một phiên bản; gọi sau khi đã khóa dòng. Dòng bậc giữ nguyên. */
	public void huy(String maBieuPhi, String lyDo, String maKeToan, Instant luc) {
		this.jdbc.sql("""
				UPDATE bieu_phi_dich_vu SET trang_thai_hieu_luc = 'Đã hủy', ly_do_huy = :lyDo, huy_luc = :luc,
				       ma_ke_toan_huy = :maKeToan
				WHERE ma_bieu_phi = :ma""")
			.param("lyDo", lyDo)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("maKeToan", maKeToan)
			.param("ma", maBieuPhi)
			.update();
	}

}
