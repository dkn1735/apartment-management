package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Một dòng IP đang đếm (spec 0033, AC-1). {@code hetDemLuc} là lúc bộ đếm tự về 0 nếu IP
 * không thử thêm; {@code conLaiGiay} làm tròn lên, nhỏ nhất 1.
 */
public record DemIpResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LoaiChanIp loai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String khoaIp,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soLan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nguong,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant lanCuoi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant hetDemLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long conLaiGiay,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean sapBiChan) {
}
