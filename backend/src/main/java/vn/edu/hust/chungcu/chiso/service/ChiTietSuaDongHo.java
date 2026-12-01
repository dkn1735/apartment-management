package vn.edu.hust.chungcu.chiso.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/**
 * Chi tiết nhật ký khi sửa đồng hồ: chỉ trường đổi, dạng cũ và mới (spec 0017, AC-15).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ChiTietSuaDongHo(Doi<String> viTriLapDat, Doi<String> soSeri, Doi<BigDecimal> chiSoBanDau,
		Doi<LocalDate> ngayLapDat) implements ChiTietNhatKy {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	record Doi<T>(T cu, T moi) {
	}

	static ChiTietSuaDongHo giua(DongHoDong cu, NhapLieuDongHo.Sua moi) {
		Doi<BigDecimal> chiSo = (cu.chiSoBanDau().compareTo(moi.chiSoBanDau()) == 0) ? null
				: new Doi<>(cu.chiSoBanDau(), moi.chiSoBanDau());
		return new ChiTietSuaDongHo(doi(cu.viTriLapDat(), moi.viTriLapDat()), doi(cu.soSeri(), moi.soSeri()), chiSo,
				doi(cu.ngayLapDat(), moi.ngayLapDat()));
	}

	boolean khongDoi() {
		return this.viTriLapDat == null && this.soSeri == null && this.chiSoBanDau == null && this.ngayLapDat == null;
	}

	private static <T> Doi<T> doi(T cu, T moi) {
		return Objects.equals(cu, moi) ? null : new Doi<>(cu, moi);
	}

}
