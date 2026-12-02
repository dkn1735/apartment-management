package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Body của phát hành hàng loạt (spec 0026, AC-1). Chỉ để mô tả OpenAPI; controller nhận
 * body thô để giữ thứ tự 403 trước 400.
 */
public record PhatHanhRequest(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-10",
				description = "Kỳ dạng YYYY-MM") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED,
				description = "Vắng là mọi tòa trong phạm vi") String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, example = "2026-11-30",
				description = "Vắng là giữ hạn đã đặt lúc tính phí") String hanThanhToan) {
}
