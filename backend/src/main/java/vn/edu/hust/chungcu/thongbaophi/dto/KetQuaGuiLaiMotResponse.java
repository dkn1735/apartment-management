package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Kết quả gửi lại một thông báo (spec 0026, AC-16). */
public record KetQuaGuiLaiMotResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "TBP00000001") String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int lanGui,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soThuChoGui) {
}
