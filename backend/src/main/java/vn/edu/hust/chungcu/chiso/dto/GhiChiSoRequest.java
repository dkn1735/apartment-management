package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/** Body của {@code POST /api/v1/meter-readings} (spec 0018, AC-3, AC-4). */
public record GhiChiSoRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string") JsonNode maDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "2026-11") JsonNode kyGhiChiSo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "number") JsonNode chiSoHienTai,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true, maxLength = 500,
				description = "Bắt buộc khi xacNhanBatThuong là true") JsonNode ghiChu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "boolean") JsonNode xacNhanBatThuong,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				example = "TLT00000001",
				description = "Mã ảnh đã tải lên; bắt buộc khi bản ghi chờ xác minh") JsonNode maTepAnh) {
}
