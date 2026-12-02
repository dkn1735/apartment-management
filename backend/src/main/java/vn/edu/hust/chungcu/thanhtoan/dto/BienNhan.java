package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Biên nhận điện tử đọc lại từ nội dung đã lưu (spec 0028, AC-13). */
public record BienNhan(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maBienNhan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant ngayCap,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) NoiDungBienNhan noiDung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maKiemTra,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean hopLe,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThaiGiaoDich) {
}
