package vn.edu.hust.chungcu.chiso.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;

/** Người ghi, sửa chỉ số, kỳ hiện tại và giờ của thao tác (spec 0018, AC-11). */
@Component
class NguoiGhiChiSo {

	/**
	 * {@code maNvKyThuat} (chỉ có ở phiên ghi mới) cho cột người ghi, {@code maNguoiDung}
	 * cho nhật ký.
	 */
	record Phien(String maNguoiDung, String maNvKyThuat, String ky, Instant bayGio) {
	}

	/** {@code maNvbql} cho cột người xác minh. */
	record PhienXacMinh(String maNguoiDung, String maNvbql, Instant bayGio) {
	}

	private final CuTruDinhDanhService dinhDanh;

	private final Clock clock;

	NguoiGhiChiSo(CuTruDinhDanhService dinhDanh, Clock clock) {
		this.dinhDanh = dinhDanh;
		this.clock = clock;
	}

	/** Ném 403 khi người gọi không còn dòng {@code nhan_vien_ky_thuat}. */
	Phien ghiMoi(PhamViTruyCap phamVi) {
		String maNv = this.dinhDanh.maNvKyThuatCua(phamVi.maNguoiDung()).orElseThrow(DongHoLoi::khongCoQuyen);
		return phien(phamVi, maNv);
	}

	/** Ném 403 khi người gọi không còn là kỹ thuật viên hay nhân viên BQL. */
	Phien sua(PhamViTruyCap phamVi) {
		String ma = phamVi.maNguoiDung();
		if (this.dinhDanh.maNvKyThuatCua(ma).isEmpty() && this.dinhDanh.maNvbqlCua(ma).isEmpty()) {
			throw DongHoLoi.khongCoQuyen();
		}
		return phien(phamVi, null);
	}

	/** Ném 403 khi người gọi không còn dòng {@code nhan_vien_bql} (spec 0019, AC-19). */
	PhienXacMinh xacMinh(PhamViTruyCap phamVi) {
		String maNv = this.dinhDanh.maNvbqlCua(phamVi.maNguoiDung()).orElseThrow(DongHoLoi::khongCoQuyen);
		return new PhienXacMinh(phamVi.maNguoiDung(), maNv, bayGio());
	}

	/** Ném 403 khi người gọi không còn dòng {@code nhan_vien_bql}. */
	void yeuCauBql(PhamViTruyCap phamVi) {
		if (this.dinhDanh.maNvbqlCua(phamVi.maNguoiDung()).isEmpty()) {
			throw DongHoLoi.khongCoQuyen();
		}
	}

	private Phien phien(PhamViTruyCap phamVi, String maNvKyThuat) {
		return new Phien(phamVi.maNguoiDung(), maNvKyThuat, kyHienTai(), bayGio());
	}

	private Instant bayGio() {
		return Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS);
	}

	String kyHienTai() {
		return YearMonth.from(LocalDate.now(this.clock)).toString();
	}

}
