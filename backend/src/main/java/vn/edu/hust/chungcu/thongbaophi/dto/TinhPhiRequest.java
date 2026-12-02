package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/**
 * Body của chạy tính phí (spec 0024, AC-1). Chỉ dùng để sinh OpenAPI: service đọc body
 * thô để giữ thứ tự 403 trước 400.
 */
public record TinhPhiRequest(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11",
				pattern = "^[0-9]{4}-(0[1-9]|1[0-2])$") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Sau hôm nay, không quá 90 ngày") LocalDate hanThanhToan) {
}
