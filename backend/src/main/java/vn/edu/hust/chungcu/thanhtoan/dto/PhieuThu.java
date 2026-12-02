package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Phiếu thu tiền mặt (spec 0027, AC-14): nhóm giao dịch cùng số {@code PT}. */
public record PhieuThu(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String soPhieu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCuDan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenNguoiNop,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maKeToanThu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenKeToanThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant thuLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DongPhieu> dong) {
}
