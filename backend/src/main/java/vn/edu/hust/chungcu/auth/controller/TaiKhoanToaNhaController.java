package vn.edu.hust.chungcu.auth.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.QUAN_TRI_VIEN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.dto.CapNhatToaNhaRequest;
import vn.edu.hust.chungcu.auth.dto.TaiKhoanToaNhaResponse;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.NguoiQuanLy;
import vn.edu.hust.chungcu.auth.service.TaiKhoanToaNhaService;
import vn.edu.hust.chungcu.common.api.ApiResponse;

/** Tòa phụ trách của một tài khoản, chỉ Admin (spec 0022, AC-4, AC-5). */
@Tag(name = "Tài khoản")
@RestController
@RequestMapping("/api/v1/accounts/{maNguoiDung}/buildings")
public class TaiKhoanToaNhaController {

	private final TaiKhoanToaNhaService service;

	public TaiKhoanToaNhaController(TaiKhoanToaNhaService service) {
		this.service = service;
	}

	@Operation(operationId = "xemToaPhuTrachTaiKhoan", summary = "Tòa phụ trách của tài khoản",
			description = "Mọi tòa trong hệ thống, kèm tòa nào đang được gán. apDung là false khi tài khoản không có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ.")
	@ChoPhep(QUAN_TRI_VIEN)
	@GetMapping
	public ResponseEntity<ApiResponse<TaiKhoanToaNhaResponse>> xem(@PathVariable String maNguoiDung) {
		return ApiResponse.ok(this.service.xem(maNguoiDung), "Lấy danh sách tòa phụ trách thành công");
	}

	@Operation(operationId = "capNhatToaPhuTrachTaiKhoan", summary = "Gán tòa phụ trách cho tài khoản",
			description = "Danh sách gửi lên thay toàn bộ tòa đang gán. Danh sách rỗng gỡ hết. Chỉ tài khoản có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ mới gán được tòa.")
	@ChoPhep(QUAN_TRI_VIEN)
	@PutMapping
	public ResponseEntity<ApiResponse<TaiKhoanToaNhaResponse>> capNhat(Authentication authentication,
			@PathVariable String maNguoiDung, @RequestBody CapNhatToaNhaRequest request) {
		return ApiResponse.ok(this.service.capNhat(NguoiQuanLy.tu(authentication), maNguoiDung, request),
				"Cập nhật tòa phụ trách thành công");
	}

}
