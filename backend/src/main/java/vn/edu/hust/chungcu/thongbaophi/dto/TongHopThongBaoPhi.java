package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Số tổng của các thông báo phí khớp bộ lọc (spec 0025, AC-5). */
public record TongHopThongBaoPhi(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soThongBao,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongPhaiThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongDaThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongDuNo) {
}
