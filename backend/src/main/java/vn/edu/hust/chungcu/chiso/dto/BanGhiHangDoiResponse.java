package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Một dòng của hàng đợi: bản ghi kèm đồng hồ của nó (spec 0019, AC-5). */
public record BanGhiHangDoiResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BanGhiChiSoResponse banGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) DongHoResponse dongHo) {
}
