package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/**
 * Một dòng tổng hợp: một căn và một loại đồng hồ trong một kỳ (spec 0020, AC-4). Dùng cho
 * cả API lẫn UC04.
 */
public record DongTongHop(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A-0101") String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A") String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Điện", "Nước" }) String loaiDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				allowableValues = { "Chưa ghi", "Chờ xác minh", "Không ghi được", "Đủ số" }) String tinhTrang,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal luongTieuThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean coTheTinhLai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DoanTieuThu> doan){
}
