package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** Giá trị mới của cả hai công tắc (spec 0036, AC-3). */
public record DoiTuyChonCanhBaoIpRequest(
		@NotNull @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Boolean nhanSapChan,
		@NotNull @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Boolean nhanDaChan) {
}
