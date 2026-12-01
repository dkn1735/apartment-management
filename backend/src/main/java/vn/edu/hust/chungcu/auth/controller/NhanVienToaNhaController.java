package vn.edu.hust.chungcu.auth.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_TRI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Locale;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.dto.NhanVienToaNhaResponse;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.NhanVienToaNhaService;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;

/** Nhân viên phụ trách một tòa (spec 0022, AC-12). */
@Tag(name = "Tài khoản")
@RestController
@RequestMapping("/api/v1/buildings/{buildingId}/staff")
public class NhanVienToaNhaController {

	private final NhanVienToaNhaService service;

	private final PhamViTruyCapService phamViTruyCap;

	public NhanVienToaNhaController(NhanVienToaNhaService service, PhamViTruyCapService phamViTruyCap) {
		this.service = service;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(operationId = "nhanVienPhuTrachToaNha", summary = "Nhân viên phụ trách một tòa",
			description = "Ngoài danh mục 81 API (spec 0022). Tòa ngoài phạm vi hoặc không tồn tại trả 404. Không phân trang, sắp xếp theo họ tên.")
	@ChoPhep({ BAN_QUAN_LY, BAN_QUAN_TRI })
	@GetMapping
	public ResponseEntity<ApiResponse<List<NhanVienToaNhaResponse>>> danhSach(@PathVariable String buildingId) {
		String ma = buildingId.toUpperCase(Locale.ROOT);
		this.phamViTruyCap.cuaNguoiDangGoi().yeuCauToaNha(ma);
		return ApiResponse.ok(this.service.cuaToa(ma), "Lấy danh sách nhân viên phụ trách thành công");
	}

}
