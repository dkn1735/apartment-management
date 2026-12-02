package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Một thông báo còn nợ thu được của căn (spec 0027, AC-15). */
public record ThongBaoCanThu(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) java.time.LocalDate hanThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal duNoConLai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soDangCho,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal coTheThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThaiThanhToan) {
}
