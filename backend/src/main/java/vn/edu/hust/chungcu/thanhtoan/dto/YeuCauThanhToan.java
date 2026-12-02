package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/** Yêu cầu thanh toán cổng vừa tạo hoặc đang mở (spec 0028, AC-3). */
public record YeuCauThanhToan(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maYeuCau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant taoLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant hetHanLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String urlThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThai) {
}
