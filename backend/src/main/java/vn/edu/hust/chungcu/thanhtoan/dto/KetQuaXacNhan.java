package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/** Kết quả xác nhận hoặc hủy một giao dịch (spec 0027, AC-10, AC-12). */
public record KetQuaXacNhan(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) GiaoDichDoiSoat giaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTienDaThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal duNoConLai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThaiThanhToan) {
}
