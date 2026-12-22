package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một tòa nơi cư dân có hồ sơ cư trú được tính (spec 0042, AC-8).
 */
public record ToaNhaTomTat(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tenToaNha) {
}
