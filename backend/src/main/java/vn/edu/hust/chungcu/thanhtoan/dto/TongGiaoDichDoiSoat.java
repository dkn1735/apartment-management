package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Số tổng của bộ lọc đối soát (spec 0027, AC-13). */
public record TongGiaoDichDoiSoat(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongTien) {
}
