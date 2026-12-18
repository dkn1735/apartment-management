package vn.edu.hust.chungcu.hotro.repository;

import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Ghi phiếu yêu cầu hỗ trợ bằng SQL thuần (spec 0038). Mọi lệnh chạy trong transaction
 * của service. Mọi đổi trạng thái của phiếu, lát này và UC07, đi qua {@link #ghiBuoc} để
 * dòng lịch sử mới nhất luôn khớp {@code trang_thai_ticket}.
 */
@Repository
public class PhieuHoTroGhi {

	/** Giá trị của một phiếu mới; cột do UC07 điền để null. */
	public record Moi(String maCuDan, String maCanHo, String phanLoaiSuCo, String tieuDe, String moTaChiTiet,
			String viTri, String trangThai, String mucDoUuTien) {
	}

	private final JdbcClient jdbc;

	public PhieuHoTroGhi(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Thêm phiếu rồi ghi bước đầu; trả mã {@code TK...} do PostgreSQL sinh. */
	public String them(Moi moi, Instant luc, String maNguoiDung) {
		String ma = this.jdbc.sql("""
				INSERT INTO phieu_yeu_cau_ho_tro (ma_cu_dan, ma_can_ho, phan_loai_su_co, tieu_de, mo_ta_chi_tiet,
				    vi_tri, thoi_gian_gui, trang_thai_ticket, muc_do_uu_tien)
				VALUES (:cuDan, :canHo, :phanLoai, :tieuDe, :moTa, CAST(:viTri AS varchar), :luc, :trangThai, :mucDo)
				RETURNING ma_ticket""")
			.param("cuDan", moi.maCuDan())
			.param("canHo", moi.maCanHo())
			.param("phanLoai", moi.phanLoaiSuCo())
			.param("tieuDe", moi.tieuDe())
			.param("moTa", moi.moTaChiTiet())
			.param("viTri", moi.viTri())
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("trangThai", moi.trangThai())
			.param("mucDo", moi.mucDoUuTien())
			.query(String.class)
			.single();
		ghiBuoc(ma, moi.trangThai(), luc, maNguoiDung, null);
		return ma;
	}

	/** Thêm một dòng lịch sử; chỉ thêm, không bao giờ sửa hay xóa. */
	public void ghiBuoc(String maTicket, String trangThai, Instant luc, String maNguoiDung, String ghiChu) {
		this.jdbc.sql("""
				INSERT INTO lich_su_phieu_ho_tro (ma_ticket, trang_thai, thoi_diem, ma_nguoi_thuc_hien, ghi_chu)
				VALUES (:ticket, :trangThai, :luc, :nguoi, CAST(:ghiChu AS text))""")
			.param("ticket", maTicket)
			.param("trangThai", trangThai)
			.param("luc", luc.atOffset(ZoneOffset.UTC))
			.param("nguoi", maNguoiDung)
			.param("ghiChu", ghiChu)
			.update();
	}

	/** Nối một tệp của kho vào phiếu; gọi sau khi đã gắn tệp (spec 0039, AC-8). */
	public void themTepDinhKem(String maTicket, String maTepLuuTru, String vaiTro) {
		this.jdbc.sql("""
				INSERT INTO tep_dinh_kem (ma_ticket, vai_tro_tep, ma_tep_luu_tru)
				VALUES (:ticket, :vaiTro, :tep)""")
			.param("ticket", maTicket)
			.param("vaiTro", vaiTro)
			.param("tep", maTepLuuTru)
			.update();
	}

}
