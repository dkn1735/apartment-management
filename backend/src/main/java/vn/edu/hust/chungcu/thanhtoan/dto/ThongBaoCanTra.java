package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Một kỳ còn nợ cư dân có thể trả trực tuyến (spec 0028, AC-1). */
public record ThongBaoCanTra(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate hanThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongTienPhaiThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTienDaThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal duNoConLai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soGiaoDichCho,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal coTheTra,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThaiThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) YeuCauDangMo yeuCauDangMo) {
}
