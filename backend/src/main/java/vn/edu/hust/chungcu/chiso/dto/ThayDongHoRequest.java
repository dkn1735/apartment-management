package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/** Body của {@code POST /api/v1/meters/{meterId}/replace} (spec 0017, AC-12). */
public record ThayDongHoRequest(
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date", nullable = true,
				description = "Vắng thì lấy hôm nay") JsonNode ngayThay,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "number", nullable = true,
				description = "Chỉ số cuối của đồng hồ cũ, bắt buộc trừ khi khongDocDuoc") JsonNode chiSoCuoi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "boolean",
				nullable = true) JsonNode khongDocDuoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", maxLength = 500) JsonNode lyDo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "number",
				description = "Của đồng hồ mới") JsonNode chiSoBanDau,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				maxLength = 50) JsonNode soSeri,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true, maxLength = 150,
				description = "Vắng thì lấy của đồng hồ cũ") JsonNode viTriLapDat) {
}
