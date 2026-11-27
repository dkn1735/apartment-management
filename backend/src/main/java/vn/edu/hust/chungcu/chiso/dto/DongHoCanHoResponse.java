package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Đồng hồ của một căn hộ (spec 0017, AC-5). Không bao giờ {@code null}. */
public record DongHoCanHoResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DongHoResponse> dangDung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DongHoResponse> daNgung) {
}
