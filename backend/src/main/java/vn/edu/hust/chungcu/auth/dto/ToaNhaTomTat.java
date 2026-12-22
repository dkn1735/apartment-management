package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Mã và tên một tòa: tòa nơi cư dân có hồ sơ cư trú được tính (spec 0042, AC-8), hoặc một
 * lựa chọn của ô lọc Tòa (spec 0043, AC-1).
 */
public record ToaNhaTomTat(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tenToaNha) {
}
