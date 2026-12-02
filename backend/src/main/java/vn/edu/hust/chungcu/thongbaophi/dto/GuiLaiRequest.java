package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Body của gửi lại theo lô (spec 0026, AC-15). Chỉ để mô tả OpenAPI; controller nhận body
 * thô để giữ thứ tự 403 trước 400.
 */
public record GuiLaiRequest(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-10",
				description = "Kỳ dạng YYYY-MM") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				description = "Vắng là mọi tòa trong phạm vi") String maToaNha) {
}
