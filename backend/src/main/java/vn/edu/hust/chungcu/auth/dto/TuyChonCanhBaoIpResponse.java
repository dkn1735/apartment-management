package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Tùy chọn cảnh báo IP của chính người gọi và số người nhận mỗi mức (spec 0036 AC-2, spec
 * 0040 AC-4).
 */
public record TuyChonCanhBaoIpResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean nhanSapChan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean nhanDaChan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean nhanTomTat,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean toiLaNguoiNhanSapChan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean toiLaNguoiNhanDaChan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean toiLaNguoiNhanTomTat,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soNguoiKhacNhanSapChan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soNguoiKhacNhanDaChan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soNguoiKhacNhanTomTat) {
}
