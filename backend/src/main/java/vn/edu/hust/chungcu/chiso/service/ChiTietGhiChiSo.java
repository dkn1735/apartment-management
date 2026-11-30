package vn.edu.hust.chungcu.chiso.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký khi ghi chỉ số (spec 0018, AC-12). */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ChiTietGhiChiSo(String maDongHo, String kyGhiChiSo, BigDecimal chiSoKyTruoc, BigDecimal chiSoHienTai,
		BigDecimal luongTieuThu, String trangThaiGhi, boolean tangBatThuong, String ghiChu,
		String anhMinhChung) implements ChiTietNhatKy {
}
