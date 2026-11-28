package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/** Một bản ghi chỉ số (spec 0018, AC-6). */
public record BanGhiChiSoResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "BG00000001") String maBanGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "DH00000001") String maDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11") String kyGhiChiSo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal chiSoKyTruoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal chiSoHienTai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal luongTieuThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Đã ghi nhận", "Chờ xác minh ngoại lệ", "Chưa ghi nhận/Đồng hồ lỗi" }) String trangThaiGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean tangBatThuong,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String ghiChu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String lyDoChinhSua,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String hoTenNguoiGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant thoiGianGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String hoTenNguoiSua,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) Instant suaLuc){
}
