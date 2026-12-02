package vn.edu.hust.chungcu.bieuphi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Một phiên bản giá của một khoản (spec 0023, AC-3). Các trường người thực hiện và lý do
 * hủy chỉ có giá trị ở góc nhìn nhân viên tài chính (kế toán, BQL).
 */
public record PhienBanBieuPhiResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maBieuPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) KhoanBieuPhi khoan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tenBieuPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String donViTinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-12") String thangHieuLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate ngayHieuLuc,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				description = "Đơn giá đồng; null với điện và nước") Long donGia,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Rỗng với khoản kiểu đơn giá") List<BacGiaResponse> bacGia,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String canCu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Đang áp dụng", "Sắp áp dụng", "Hết hiệu lực", "Đã hủy" }) String trangThai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant banHanhLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean coTheHuy,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maKeToanBanHanh,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenNguoiBanHanh,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String lyDoHuy,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Instant huyLuc,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenNguoiHuy){
}
