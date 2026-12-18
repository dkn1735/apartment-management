package vn.edu.hust.chungcu.hotro.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Chỉ để OpenAPI khai body multipart của {@code upload-attachment}: handler tự đọc phần
 * {@code tep} sau khi kiểm giới hạn (spec 0039, AC-5), nên không có tham số kiểu này.
 */
public record TaiTepPhieuHoTroBody(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string",
		format = "binary", description = "Ảnh JPEG, PNG, WebP hoặc video MP4, MOV tới 20MB") String tep) {
}
