package vn.edu.hust.chungcu.common.tep;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Kết quả tải một tệp lên (spec 0021, AC-2). */
public record TepDaTaiLen(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "TLT00000001") String maTep,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"image/jpeg", "image/png", "image/webp", "video/mp4", "video/quicktime" }) String loaiNoiDung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long dungLuongByte,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant taiLuc){
}
