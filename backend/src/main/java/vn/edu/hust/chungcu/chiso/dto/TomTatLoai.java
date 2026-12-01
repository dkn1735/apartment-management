package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Tóm tắt một loại đồng hồ trong kỳ (spec 0020, AC-6). */
public record TomTatLoai(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
		"Điện", "Nước" }) String loaiDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongLuongTieuThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongLuongDuSo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soDong,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) SoDongTheoTinhTrang soDongTheoTinhTrang,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soDongCoTheTinhLai){
}
