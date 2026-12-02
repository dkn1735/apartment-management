package vn.edu.hust.chungcu.bieuphi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/**
 * Danh mục biểu phí: luôn đủ bảy khoản theo thứ tự {@link KhoanBieuPhi} (spec 0023,
 * AC-3).
 */
public record DanhMucBieuPhiResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate ngayTraCuu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-12") String thangHienTai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<KhoanBieuPhiResponse> khoan) {
}
