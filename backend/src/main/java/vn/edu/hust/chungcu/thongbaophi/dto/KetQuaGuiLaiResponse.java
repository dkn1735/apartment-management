package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Kết quả gửi lại theo lô (spec 0026, AC-15). */
public record KetQuaGuiLaiResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-10") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soGuiLai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soKhongNguoiNhan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soThuChoGui) {
}
