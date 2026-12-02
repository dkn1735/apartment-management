package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Một dòng của phiếu thu (spec 0027, AC-14). */
public record DongPhieu(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThaiGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String ketQuaDoiSoat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String lyDoHuy) {
}
