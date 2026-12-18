package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Giá trị mới của cả ba công tắc (spec 0036 AC-3, spec 0040 AC-5). */
public record DoiTuyChonCanhBaoIpRequest(
		@NotNull @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Boolean nhanSapChan,
		@NotNull @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Boolean nhanDaChan,
		@NotNull @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Boolean nhanTomTat) {
}
