package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Một thư đã hoặc đang được gửi cho cư dân về một thông báo (spec 0026, AC-17). Không có
 * email.
 */
public record ThuDaGui(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int lanGui,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCuDan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenCuDan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Chờ gửi", "Đã gửi", "Thất bại", "Bỏ qua" }) String trangThai,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Instant xuLyLuc){
}
