package vn.edu.hust.chungcu.auth.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.QUAN_TRI_VIEN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.TaiKhoanToaNhaService;
import vn.edu.hust.chungcu.common.api.ApiResponse;

/**
 * Danh sách tòa cho ô lọc Tòa trên danh sách tài khoản, chỉ Admin (spec 0043, AC-1,
 * AC-2). Đường tĩnh nên được ưu tiên hơn {@code /api/v1/accounts/{maNguoiDung}}.
 */
@Tag(name = "Tài khoản")
@RestController
@RequestMapping("/api/v1/accounts/building-options")
public class LuaChonToaNhaController {

	private final TaiKhoanToaNhaService service;

	public LuaChonToaNhaController(TaiKhoanToaNhaService service) {
		this.service = service;
	}

	@Operation(operationId = "luaChonToaNhaTaiKhoan", summary = "Danh sách tòa cho ô lọc tài khoản",
			description = "Mọi tòa trong hệ thống (mã và tên), tăng dần theo tên. Không phân trang. Chỉ Quản trị viên.")
	@ChoPhep(QUAN_TRI_VIEN)
	@GetMapping
	public ResponseEntity<ApiResponse<List<ToaNhaTomTat>>> danhSach() {
		return ApiResponse.ok(this.service.luaChonToa(), "Lấy danh sách tòa thành công");
	}

}
