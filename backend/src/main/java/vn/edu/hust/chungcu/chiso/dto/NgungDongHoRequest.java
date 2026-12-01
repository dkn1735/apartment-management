package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/** Body của {@code POST /api/v1/meters/{meterId}/stop} (spec 0017, AC-11). */
public record NgungDongHoRequest(
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date", nullable = true,
				description = "Vắng thì lấy hôm nay") JsonNode ngayNgung,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "number", nullable = true,
				description = "Bắt buộc trừ khi khongDocDuoc") JsonNode chiSoCuoi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "boolean",
				nullable = true) JsonNode khongDocDuoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", maxLength = 500) JsonNode lyDo) {
}
