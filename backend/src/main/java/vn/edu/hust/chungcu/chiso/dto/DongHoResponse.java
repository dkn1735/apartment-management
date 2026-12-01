package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Một đồng hồ điện hoặc nước (spec 0017, AC-4). Góc nhìn cư dân đặt {@code null} cho mọi
 * trường ngoài danh sách của AC-6.
 */
public record DongHoResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "DH00000001") String maDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Điện", "Nước" }) String loaiDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true, example = "A-0101") String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String maKhuVuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String tenKhuVuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A") String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String viTriLapDat,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String soSeri,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				allowableValues = { "Đang hoạt động", "Ngừng sử dụng" }) String trangThaiDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal chiSoBanDau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate ngayLapDat,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal chiSoCuoi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) LocalDate ngayNgung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String lyDoNgung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String maDongHoThayCho,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String maDongHoThayThe,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal chiSoGanNhat,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true, example = "2026-11") String kyHienTai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
				allowableValues = { "Chưa ghi", "Đã ghi", "Chờ xác minh", "Không ghi được" }) String tinhTrangKy,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String hoTenNguoiCapNhat,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) Instant capNhatLuc){
}
