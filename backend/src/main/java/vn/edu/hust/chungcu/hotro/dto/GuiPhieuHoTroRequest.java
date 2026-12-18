package vn.edu.hust.chungcu.hotro.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import tools.jackson.databind.JsonNode;

/**
 * Body của {@code POST /api/v1/support-tickets} (spec 0038, AC-1, AC-2). Mọi trường đọc
 * thành {@link JsonNode} để giá trị sai kiểu ra lỗi trường. Trường lạ (ví dụ
 * {@code mucDoUuTien}) bị bỏ qua, không lưu. {@code maTepDinhKem} là mã {@code TLT} đã
 * tải trước qua {@code upload-attachment} (spec 0039, AC-7).
 */
public record GuiPhieuHoTroRequest(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "A-0101") JsonNode maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", allowableValues = {
				"Kỹ thuật", "An ninh", "Vệ sinh", "Dịch vụ" }) JsonNode phanLoaiSuCo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", minLength = 5,
				maxLength = 200) JsonNode tieuDe,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", minLength = 10,
				maxLength = 4000) JsonNode moTaChiTiet,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", nullable = true,
				maxLength = 200) JsonNode viTri,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "array",
				implementation = String.class) JsonNode maTepDinhKem){
}
