package vn.edu.hust.chungcu.hotro.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Một bước trong dòng thời gian của phiếu (spec 0038, AC-8, AC-9). */
public record BuocDongThoiGian(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant thoiDiem,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Nhãn vai trò, không phải tên nhân viên") String nguoiThucHien,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String ghiChu) {
}
