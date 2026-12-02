package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Kết quả một lần chạy đối soát (spec 0027, AC-6). */
public record KetQuaChayDoiSoat(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int khop,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int chenhLech,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int khongTimThay,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant chayLuc) {
}
