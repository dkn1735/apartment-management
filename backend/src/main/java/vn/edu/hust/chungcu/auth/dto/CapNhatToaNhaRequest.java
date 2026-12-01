package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/**
 * Body của {@code PUT /api/v1/accounts/{maNguoiDung}/buildings} (spec 0022, AC-5). Danh
 * sách thay toàn bộ tòa đang gán. Giữ {@link JsonNode} để service báo đúng câu lỗi khi
 * thiếu, không phải mảng hay có phần tử sai kiểu.
 */
public record CapNhatToaNhaRequest(@ArraySchema(arraySchema = @Schema(requiredMode = Schema.RequiredMode.REQUIRED),
		maxItems = 100, schema = @Schema(implementation = String.class, example = "A")) JsonNode maToaNha) {
}
