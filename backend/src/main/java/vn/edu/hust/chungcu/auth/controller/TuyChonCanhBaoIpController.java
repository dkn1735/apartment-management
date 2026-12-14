package vn.edu.hust.chungcu.auth.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.QUAN_TRI_VIEN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.dto.DoiTuyChonCanhBaoIpRequest;
import vn.edu.hust.chungcu.auth.dto.TuyChonCanhBaoIpResponse;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.TuyChonCanhBaoIpService;
import vn.edu.hust.chungcu.common.api.ApiResponse;

/**
 * Tùy chọn nhận cảnh báo IP của chính Quản trị viên đang đăng nhập (spec 0036). Không
 * endpoint nào nhận mã người dùng.
 */
@Tag(name = "IP bị chặn")
@RestController
@RequestMapping("/api/v1/auth/profile/ip-alerts")
public class TuyChonCanhBaoIpController {

	private final TuyChonCanhBaoIpService service;

	public TuyChonCanhBaoIpController(TuyChonCanhBaoIpService service) {
		this.service = service;
	}

	@Operation(operationId = "tuyChonCanhBaoIp", summary = "Tùy chọn nhận cảnh báo IP của tôi")
	@ChoPhep({ QUAN_TRI_VIEN })
	@GetMapping
	public ResponseEntity<ApiResponse<TuyChonCanhBaoIpResponse>> xem(Authentication authentication) {
		return TaiKhoanController
			.khongLuu(ApiResponse.ok(this.service.xem(authentication.getName()), "Lấy tùy chọn cảnh báo thành công"));
	}

	@Operation(operationId = "doiTuyChonCanhBaoIp", summary = "Đổi tùy chọn nhận cảnh báo IP của tôi")
	@ChoPhep({ QUAN_TRI_VIEN })
	@PutMapping
	public ResponseEntity<ApiResponse<TuyChonCanhBaoIpResponse>> doi(Authentication authentication,
			@Valid @RequestBody DoiTuyChonCanhBaoIpRequest request) {
		return ApiResponse.ok(this.service.doi(authentication.getName(), request), "Đã lưu tùy chọn cảnh báo");
	}

}
