package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Thông tin để ghi chỉ số một đồng hồ (spec 0018, AC-2). */
public record ThongTinGhiChiSoResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) DongHoResponse dongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11") String kyHienTai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal chiSoKyTruoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
				description = "null khi chỉ số kỳ trước là chỉ số ban đầu") String kyTruoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal mucSoSanh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BanGhiChiSoResponse banGhiKyHienTai) {
}
