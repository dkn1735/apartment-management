package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Kết quả mô phỏng của cổng giả lập (spec 0028, AC-10). */
public record KetQuaGiaLap(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String rspCode,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String urlQuayVe) {
}
