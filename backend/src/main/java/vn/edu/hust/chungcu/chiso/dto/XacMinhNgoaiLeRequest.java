package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/**
 * Body của {@code PUT /api/v1/meter-readings/{readingId}/verify-exception} (spec 0019,
 * AC-6).
 */
public record XacMinhNgoaiLeRequest(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", allowableValues = {
				"DUYET", "TU_CHOI" }) JsonNode ketQua,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				allowableValues = { "Chấp nhận số đọc", "Quay vòng số", "Thay đồng hồ", "Điều chỉnh" },
				description = "Bắt buộc khi duyệt") JsonNode loaiNgoaiLe,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "number", nullable = true,
				description = "Chỉ cho Quay vòng số") JsonNode giaTriQuayVong,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "number", nullable = true,
				description = "Chỉ cho Thay đồng hồ") JsonNode chiSoCuoiCu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "number", nullable = true,
				description = "Chỉ cho Thay đồng hồ") JsonNode chiSoDauMoi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "number", nullable = true,
				description = "Chỉ cho Điều chỉnh") JsonNode luongTieuThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", maxLength = 500) JsonNode ghiChuXacMinh){
}
