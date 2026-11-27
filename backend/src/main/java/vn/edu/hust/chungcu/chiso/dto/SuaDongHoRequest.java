package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/**
 * Body của {@code PUT /api/v1/meters/{meterId}} (spec 0017, AC-10): thay cả bốn trường.
 */
public record SuaDongHoRequest(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", maxLength = 150) JsonNode viTriLapDat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				maxLength = 50) JsonNode soSeri,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "number") JsonNode chiSoBanDau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date") JsonNode ngayLapDat) {
}
