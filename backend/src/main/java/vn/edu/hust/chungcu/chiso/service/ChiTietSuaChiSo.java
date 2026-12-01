package vn.edu.hust.chungcu.chiso.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.Objects;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoGhi;
import vn.edu.hust.chungcu.chiso.service.ChiTietSuaDongHo.Doi;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/**
 * Chi tiết nhật ký khi sửa chỉ số: lý do và các trường đổi dạng cũ, mới (spec 0018,
 * AC-12).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ChiTietSuaChiSo(String maDongHo, String kyGhiChiSo, String lyDo, Doi<BigDecimal> chiSoHienTai,
		Doi<BigDecimal> luongTieuThu, Doi<String> trangThaiGhi, Doi<Boolean> tangBatThuong, Doi<String> ghiChu,
		Doi<String> loaiSuCo, Doi<String> ketQuaXacMinh, Doi<String> anhMinhChung) implements ChiTietNhatKy {

	static ChiTietSuaChiSo giua(BanGhiChiSoDong cu, BanGhiChiSoGhi.GiaTri moi, String lyDo) {
		return new ChiTietSuaChiSo(cu.maDongHo(), cu.kyGhiChiSo(), lyDo, doiSo(cu.chiSoHienTai(), moi.chiSoHienTai()),
				doiSo(cu.luongTieuThu(), moi.luongTieuThu()), doi(cu.trangThaiGhi(), moi.trangThaiGhi()),
				doi(cu.tangBatThuong(), moi.tangBatThuong()), doi(cu.ghiChu(), moi.ghiChu()),
				doi(cu.loaiSuCo(), GiaTriNgoaiLe.DUT_NIEM_PHONG.equals(cu.loaiSuCo()) ? cu.loaiSuCo() : null),
				doi(cu.ketQuaXacMinh(), null), doi(cu.maTepAnh(), moi.maTepAnh()));
	}

	/** So theo giá trị, không theo số chữ số thập phân. */
	static boolean cungSo(BigDecimal cu, BigDecimal moi) {
		return (cu == null || moi == null) ? cu == moi : cu.compareTo(moi) == 0;
	}

	private static Doi<BigDecimal> doiSo(BigDecimal cu, BigDecimal moi) {
		return cungSo(cu, moi) ? null : new Doi<>(cu, moi);
	}

	private static <T> Doi<T> doi(T cu, T moi) {
		return Objects.equals(cu, moi) ? null : new Doi<>(cu, moi);
	}

}
