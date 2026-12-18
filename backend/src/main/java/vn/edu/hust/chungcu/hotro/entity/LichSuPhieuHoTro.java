package vn.edu.hust.chungcu.hotro.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/**
 * Một bước của dòng thời gian phiếu (bảng {@code lich_su_phieu_ho_tro}, spec 0038). Chỉ
 * thêm, không sửa; ghi qua SQL thuần.
 */
@Entity
@Immutable
@Table(name = "lich_su_phieu_ho_tro")
public class LichSuPhieuHoTro {

	@Id
	private String maLichSu;

	private String maTicket;

	private String trangThai;

	private Instant thoiDiem;

	private String maNguoiThucHien;

	private String ghiChu;

	protected LichSuPhieuHoTro() {
	}

	public String getMaLichSu() {
		return this.maLichSu;
	}

}
