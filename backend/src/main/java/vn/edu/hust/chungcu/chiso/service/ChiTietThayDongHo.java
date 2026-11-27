package vn.edu.hust.chungcu.chiso.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký khi thay đồng hồ, gắn trên đồng hồ cũ (spec 0017, AC-15). */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ChiTietThayDongHo(LocalDate ngayNgung, BigDecimal chiSoCuoi, boolean khongDocDuoc, String lyDo,
		String maDongHoMoi, String soSeriMoi, BigDecimal chiSoBanDauMoi) implements ChiTietNhatKy {
}
