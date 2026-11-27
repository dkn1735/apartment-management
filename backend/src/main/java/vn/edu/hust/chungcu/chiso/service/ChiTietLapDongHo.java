package vn.edu.hust.chungcu.chiso.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/** Chi tiết nhật ký khi lắp đồng hồ (spec 0017, AC-15). */
@JsonInclude(JsonInclude.Include.NON_NULL)
record ChiTietLapDongHo(String maCanHo, String maKhuVuc, String loaiDongHo, String soSeri, BigDecimal chiSoBanDau,
		LocalDate ngayLapDat) implements ChiTietNhatKy {
}
