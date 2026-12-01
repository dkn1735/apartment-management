package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Số dòng theo từng tình trạng (spec 0020, AC-6). */
public record SoDongTheoTinhTrang(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long chuaGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long choXacMinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long khongGhiDuoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long duSo) {
}
