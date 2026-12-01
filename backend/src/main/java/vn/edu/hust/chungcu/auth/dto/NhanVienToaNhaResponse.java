package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * Một nhân viên phụ trách tòa (spec 0022, AC-12). Không có số điện thoại, email hay CCCD.
 *
 * @param vaiTro vai trò theo tòa của người đó, theo thứ tự enum, không bao giờ rỗng
 * @param trangThaiTaiKhoan nguyên chữ tiếng Việt trong DB
 */
public record NhanVienToaNhaResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maNguoiDung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String hoTen,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<VaiTro> vaiTro,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Hoạt động", "Tạm khóa", "Ngừng hoạt động" }) String trangThaiTaiKhoan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant ganLuc){
}
