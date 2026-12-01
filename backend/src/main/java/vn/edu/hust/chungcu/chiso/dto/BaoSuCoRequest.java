package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/** Body của {@code POST /api/v1/meter-readings/exception-report} (spec 0019, AC-2). */
public record BaoSuCoRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string") JsonNode maDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "2026-11") JsonNode kyGhiChiSo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", allowableValues = {
				"Đồng hồ hỏng", "Đứt niêm phong", "Không tiếp cận được" }) JsonNode loaiSuCo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", maxLength = 500) JsonNode ghiChu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "number", nullable = true,
				description = "Bắt buộc khi đứt niêm phong, cấm gửi với loại khác") JsonNode chiSoHienTai,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				example = "TLT00000001",
				description = "Mã ảnh đã tải lên; bắt buộc khi đứt niêm phong") JsonNode maTepAnh){
}
