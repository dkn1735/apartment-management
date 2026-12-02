package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/** Yêu cầu cổng còn mở của một kỳ (spec 0028, AC-1). */
public record YeuCauDangMo(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maYeuCau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant hetHanLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String urlThanhToan) {
}
