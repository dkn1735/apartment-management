package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Một dòng IP đang bị chặn (spec 0032, AC-1). {@code khoaIp} là khóa lưu gốc (IPv6 gộp
 * {@code /64}); {@code conLaiGiay} làm tròn lên, nhỏ nhất 1.
 */
public record ChanIpResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LoaiChanIp loai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String khoaIp,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant chanTu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant chanDen,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long conLaiGiay) {
}
