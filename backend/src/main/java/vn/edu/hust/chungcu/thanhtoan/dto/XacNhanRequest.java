package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Body xác nhận đối soát (spec 0027, AC-8). */
public record XacNhanRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
		"Khớp", "Chênh lệch" }) String ketQuaDaXem,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String ghiChu){
}
