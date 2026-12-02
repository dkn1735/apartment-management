package vn.edu.hust.chungcu.bieuphi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một bậc giá của điện hoặc nước (spec 0023, AC-3). Bậc phủ phần lượng lớn hơn
 * {@code tuMuc} và không vượt {@code denMuc}; bậc cuối có {@code denMuc} null.
 */
public record BacGiaResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int thuTu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long tuMuc,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Integer denMuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long donGia) {
}
