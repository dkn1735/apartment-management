package vn.edu.hust.chungcu.hotro.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/**
 * Phiếu yêu cầu hỗ trợ (bảng {@code phieu_yeu_cau_ho_tro}, spec 0038). Chỉ ánh xạ cột đã
 * dùng để Hibernate {@code validate} bắt lệch schema; ghi và đọc đều qua SQL thuần.
 */
@Entity
@Immutable
@Table(name = "phieu_yeu_cau_ho_tro")
public class PhieuYeuCauHoTro {

	@Id
	private String maTicket;

	private String maCuDan;

	private String maCanHo;

	private String phanLoaiSuCo;

	private String tieuDe;

	private String moTaChiTiet;

	private String viTri;

	private String mucDoUuTien;

	private String trangThaiTicket;

	protected PhieuYeuCauHoTro() {
	}

	public String getMaTicket() {
		return this.maTicket;
	}

}
