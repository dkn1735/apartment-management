package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * Một dòng của danh sách tài khoản (spec 0008, AC-5). Không có số CCCD, hash hay mã bảng
 * con.
 */
public record TaiKhoanTomTat(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maNguoiDung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String hoTen,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String soDienThoai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String email,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Hoạt động", "Tạm khóa", "Ngừng hoạt động" }) String trangThaiTaiKhoan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean phaiDoiMatKhau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<VaiTro> vaiTro, Instant dangNhapCuoiLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant taoLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Tòa cư trú, theo tên tòa (spec 0045)") List<ToaNhaTomTat> toaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Có vai trò theo tòa mà chưa được gán tòa nào (spec 0044)") boolean chuaGanToa,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Tòa đang được phân công, theo tên tòa (spec 0044)") List<ToaNhaTomTat> toaNhaPhuTrach){

	@Override
	public String toString() {
		return "TaiKhoanTomTat[maNguoiDung=" + this.maNguoiDung + ", ***]";
	}

}
