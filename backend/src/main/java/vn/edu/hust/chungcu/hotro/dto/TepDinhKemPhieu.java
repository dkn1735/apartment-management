package vn.edu.hust.chungcu.hotro.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Một tệp đính kèm trong chi tiết phiếu (spec 0039, AC-10). {@code maTep} là mã
 * {@code TEP} của bảng nối, dùng để tải nội dung.
 */
public record TepDinhKemPhieu(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "TEP00000001") String maTep,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String tenGoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"image/jpeg", "image/png", "image/webp", "video/mp4", "video/quicktime" }) String loaiNoiDung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long dungLuongByte){
}
