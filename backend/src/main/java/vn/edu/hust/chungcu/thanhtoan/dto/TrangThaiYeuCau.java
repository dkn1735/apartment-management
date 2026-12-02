package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Trạng thái một yêu cầu cổng (spec 0028, AC-11); không có kết quả đối soát hay tham số
 * thô.
 */
public record TrangThaiYeuCau(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maYeuCau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant taoLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant hetHanLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThai,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String trangThaiGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean coBienNhan) {
}
