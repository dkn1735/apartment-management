package vn.edu.hust.chungcu.chiso.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký khi báo sự cố đồng hồ (spec 0019, AC-12). */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ChiTietBaoSuCo(String maDongHo, String kyGhiChiSo, String loaiSuCo, BigDecimal chiSoKyTruoc,
		BigDecimal chiSoHienTai, String trangThaiGhi, String ghiChu, String anhMinhChung) implements ChiTietNhatKy {
}
