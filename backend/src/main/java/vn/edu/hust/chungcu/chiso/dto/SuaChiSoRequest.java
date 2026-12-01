package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/** Body của {@code PUT /api/v1/meter-readings/{readingId}} (spec 0018, AC-7): thay cả. */
public record SuaChiSoRequest(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "number") JsonNode chiSoHienTai,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true, maxLength = 500,
				description = "Vắng là xóa ghi chú") JsonNode ghiChu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", maxLength = 500) JsonNode lyDo,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "boolean") JsonNode xacNhanBatThuong,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				example = "TLT00000001",
				description = "Vắng là bỏ ảnh; bắt buộc khi bản ghi chờ xác minh") JsonNode maTepAnh) {
}
