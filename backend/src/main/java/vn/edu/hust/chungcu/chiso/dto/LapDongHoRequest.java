package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/** Body của {@code POST /api/v1/meters} (spec 0017, AC-7, AC-8). */
public record LapDongHoRequest(
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				description = "Đúng một trong maCanHo, maKhuVuc") JsonNode maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true) JsonNode maKhuVuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", allowableValues = {
				"Điện", "Nước" }) JsonNode loaiDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", maxLength = 150) JsonNode viTriLapDat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				maxLength = 50) JsonNode soSeri,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "number") JsonNode chiSoBanDau,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date", nullable = true,
				description = "Vắng thì lấy hôm nay") JsonNode ngayLapDat){
}
