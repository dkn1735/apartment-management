package vn.edu.hust.chungcu.chiso.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.List;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;
import vn.edu.hust.chungcu.chiso.service.ChiTietSuaDongHo.Doi;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký khi BQL xác minh ngoại lệ (spec 0019, AC-12). */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
record ChiTietXacMinh(String maDongHo, String kyGhiChiSo, String ketQua, String loaiNgoaiLe, BigDecimal giaTriQuayVong,
		BigDecimal chiSoCuoiCu, BigDecimal chiSoDauMoi, BigDecimal chiSoKyTruoc, BigDecimal chiSoHienTai,
		BigDecimal luongTieuThu, String ghiChuXacMinh, List<TinhLai> banGhiTinhLai) implements ChiTietNhatKy {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	record TinhLai(String maBanGhi, String kyGhiChiSo, Doi<BigDecimal> chiSoKyTruoc, Doi<BigDecimal> luongTieuThu) {

		static TinhLai tu(DayChuyenKyTruoc.ThayDoi thayDoi) {
			return new TinhLai(thayDoi.maBanGhi(), thayDoi.kyGhiChiSo(),
					new Doi<>(thayDoi.chiSoKyTruocCu(), thayDoi.chiSoKyTruocMoi()),
					(thayDoi.luongMoi() != null) ? new Doi<>(thayDoi.luongCu(), thayDoi.luongMoi()) : null);
		}

	}

	/**
	 * @param luongTieuThu {@code null} khi từ chối
	 */
	static ChiTietXacMinh cua(BanGhiChiSoDong banGhi, NhapLieuNgoaiLe.XacMinh moi, BigDecimal luongTieuThu,
			List<DayChuyenKyTruoc.ThayDoi> thayDoi) {
		LuongNgoaiLe.DauVao dauVao = moi.dauVao();
		return new ChiTietXacMinh(banGhi.maDongHo(), banGhi.kyGhiChiSo(),
				moi.duyet() ? GiaTriNgoaiLe.DUYET : GiaTriNgoaiLe.TU_CHOI, moi.loaiNgoaiLe(), dauVao.giaTriQuayVong(),
				dauVao.chiSoCuoiCu(), dauVao.chiSoDauMoi(), banGhi.chiSoKyTruoc(), banGhi.chiSoHienTai(), luongTieuThu,
				moi.ghiChu(), thayDoi.stream().map(TinhLai::tu).toList());
	}

}
