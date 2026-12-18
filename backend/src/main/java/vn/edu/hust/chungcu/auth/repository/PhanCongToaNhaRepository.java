package vn.edu.hust.chungcu.auth.repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.edu.hust.chungcu.auth.dto.VaiTro;

/**
 * Bảng {@code phan_cong_toa_nha}: mỗi dòng là một người dùng phụ trách một tòa (spec
 * 0022). Không có entity; lỗi khóa ngoại để nguyên cho service đổi nghĩa.
 */
@Repository
public class PhanCongToaNhaRepository {

	private final JdbcClient jdbc;

	public PhanCongToaNhaRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Một dòng phân công. */
	public record DongPhanCong(String maToaNha, Instant ganLuc) {
	}

	/** Một nhân viên phụ trách tòa (spec 0022, AC-12). */
	public record NhanVienPhuTrach(String maNguoiDung, String hoTen, List<VaiTro> vaiTro, String trangThaiTaiKhoan,
			Instant ganLuc) {
	}

	/** Mã tòa của người dùng, tăng dần. */
	public List<String> maToaNhaCua(String maNguoiDung) {
		return this.jdbc.sql("SELECT ma_toa_nha FROM phan_cong_toa_nha WHERE ma_nguoi_dung = :ma ORDER BY ma_toa_nha")
			.param("ma", maNguoiDung)
			.query(String.class)
			.list();
	}

	/** Mã tòa và thời điểm gán của người dùng, tăng dần theo mã tòa. */
	public List<DongPhanCong> dongCua(String maNguoiDung) {
		return this.jdbc
			.sql("SELECT ma_toa_nha, gan_luc FROM phan_cong_toa_nha WHERE ma_nguoi_dung = :ma ORDER BY ma_toa_nha")
			.param("ma", maNguoiDung)
			.query((rs, rowNum) -> new DongPhanCong(rs.getString("ma_toa_nha"),
					rs.getObject("gan_luc", OffsetDateTime.class).toInstant()))
			.list();
	}

	/** Thêm các dòng chưa có; dòng đã có giữ nguyên {@code gan_luc}. */
	public void them(String maNguoiDung, List<String> maToaNha, Instant ganLuc) {
		for (String ma : maToaNha) {
			this.jdbc.sql("""
					INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha, gan_luc)
					VALUES (:nguoi, :toa, :luc)
					ON CONFLICT DO NOTHING""")
				.param("nguoi", maNguoiDung)
				.param("toa", ma)
				.param("luc", OffsetDateTime.ofInstant(ganLuc, ZoneOffset.UTC))
				.update();
		}
	}

	public void xoa(String maNguoiDung, List<String> maToaNha) {
		for (String ma : maToaNha) {
			this.jdbc.sql("DELETE FROM phan_cong_toa_nha WHERE ma_nguoi_dung = :nguoi AND ma_toa_nha = :toa")
				.param("nguoi", maNguoiDung)
				.param("toa", ma)
				.update();
		}
	}

	/** Xóa mọi dòng của người dùng, trả mã các tòa đã xóa, tăng dần. */
	public List<String> xoaHet(String maNguoiDung) {
		List<String> da = this.jdbc.sql("DELETE FROM phan_cong_toa_nha WHERE ma_nguoi_dung = :ma RETURNING ma_toa_nha")
			.param("ma", maNguoiDung)
			.query(String.class)
			.list();
		return da.stream().sorted().toList();
	}

	/**
	 * Email của nhân viên BQL đang hoạt động được gán tòa, tăng dần, không trùng (spec
	 * 0038, AC-4). Bỏ tài khoản không có email.
	 */
	public List<String> emailBqlHoatDongCuaToa(String maToaNha) {
		return this.jdbc.sql("""
				SELECT DISTINCT n.email
				FROM phan_cong_toa_nha p
				JOIN nhan_vien_bql b ON b.ma_nguoi_dung = p.ma_nguoi_dung
				JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = p.ma_nguoi_dung
				WHERE p.ma_toa_nha = :toa AND n.trang_thai_tai_khoan = 'Hoạt động' AND n.email IS NOT NULL
				ORDER BY n.email""").param("toa", maToaNha).query(String.class).list();
	}

	/**
	 * Nhân viên của tòa: có dòng phân công và đang có ít nhất một vai trò theo tòa, theo
	 * họ tên rồi mã (AC-12). Nối trong với ba bảng vai trò nên dòng mồ côi không hiện.
	 */
	public List<NhanVienPhuTrach> nhanVienCuaToa(String maToaNha) {
		return this.jdbc.sql("""
				SELECT p.ma_nguoi_dung, n.ho_ten, n.trang_thai_tai_khoan, p.gan_luc,
				    (b.ma_nguoi_dung IS NOT NULL) AS la_bql, (k.ma_nguoi_dung IS NOT NULL) AS la_ky_thuat,
				    (v.ma_nguoi_dung IS NOT NULL) AS la_bao_ve
				FROM phan_cong_toa_nha p
				JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = p.ma_nguoi_dung
				LEFT JOIN nhan_vien_bql b ON b.ma_nguoi_dung = p.ma_nguoi_dung
				LEFT JOIN nhan_vien_ky_thuat k ON k.ma_nguoi_dung = p.ma_nguoi_dung
				LEFT JOIN nhan_vien_bao_ve v ON v.ma_nguoi_dung = p.ma_nguoi_dung
				WHERE p.ma_toa_nha = :toa
				    AND (b.ma_nguoi_dung IS NOT NULL OR k.ma_nguoi_dung IS NOT NULL OR v.ma_nguoi_dung IS NOT NULL)
				ORDER BY n.ho_ten COLLATE "vi-VN-x-icu", p.ma_nguoi_dung""")
			.param("toa", maToaNha)
			.query((rs, rowNum) -> {
				List<VaiTro> vaiTro = new java.util.ArrayList<>();
				if (rs.getBoolean("la_bql")) {
					vaiTro.add(VaiTro.BAN_QUAN_LY);
				}
				if (rs.getBoolean("la_ky_thuat")) {
					vaiTro.add(VaiTro.KY_THUAT);
				}
				if (rs.getBoolean("la_bao_ve")) {
					vaiTro.add(VaiTro.BAO_VE);
				}
				return new NhanVienPhuTrach(rs.getString("ma_nguoi_dung"), rs.getString("ho_ten"), vaiTro,
						rs.getString("trang_thai_tai_khoan"),
						rs.getObject("gan_luc", OffsetDateTime.class).toInstant());
			})
			.list();
	}

}
