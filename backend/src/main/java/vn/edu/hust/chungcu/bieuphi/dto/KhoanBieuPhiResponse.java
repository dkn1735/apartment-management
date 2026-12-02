package vn.edu.hust.chungcu.bieuphi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Một khoản phí trong danh mục: giá đang áp dụng và các giá sắp áp dụng (spec 0023,
 * AC-3).
 */
public record KhoanBieuPhiResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) KhoanBieuPhi khoan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String loaiDichVu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String loaiPhuongTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tenKhoan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String donViTinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"DON_GIA", "BAC_GIA" }) String kieuGia,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				description = "Null khi khoản chưa cấu hình") PhienBanBieuPhiResponse dangApDung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Sắp theo ngày hiệu lực tăng dần, không bao giờ null") List<PhienBanBieuPhiResponse> sapApDung){
}
