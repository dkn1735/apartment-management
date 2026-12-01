package vn.edu.hust.chungcu.chiso.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KY_THUAT;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.dto.GhiChiSoRequest;
import vn.edu.hust.chungcu.chiso.dto.SuaChiSoRequest;
import vn.edu.hust.chungcu.chiso.dto.ThongTinGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.service.GhiChiSoService;
import vn.edu.hust.chungcu.chiso.service.SuaChiSoService;
import vn.edu.hust.chungcu.chiso.service.ThongTinGhiChiSoService;
import vn.edu.hust.chungcu.common.api.ApiResponse;

/** Ghi và sửa chỉ số hằng tháng (spec 0018, API surface). */
@Tag(name = "Chỉ số điện nước")
@RestController
@RequestMapping("/api/v1")
public class BanGhiChiSoController {

	private final ThongTinGhiChiSoService thongTinService;

	private final GhiChiSoService ghiService;

	private final SuaChiSoService suaService;

	private final PhamViTruyCapService phamViTruyCap;

	public BanGhiChiSoController(ThongTinGhiChiSoService thongTinService, GhiChiSoService ghiService,
			SuaChiSoService suaService, PhamViTruyCapService phamViTruyCap) {
		this.thongTinService = thongTinService;
		this.ghiService = ghiService;
		this.suaService = suaService;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Thông tin để ghi chỉ số (API-UC03-02)",
			description = "Chỉ số kỳ trước, mức so sánh và bản ghi của kỳ hiện tại nếu đã có.")
	@ChoPhep({ KY_THUAT, BAN_QUAN_LY })
	@GetMapping("/meters/{meterId}/readings/previous")
	public ResponseEntity<ApiResponse<ThongTinGhiChiSoResponse>> thongTin(@PathVariable String meterId) {
		return ApiResponse.ok(this.thongTinService.xem(this.phamViTruyCap.cuaNguoiDangGoi(), meterId),
				"Lấy thông tin ghi chỉ số thành công");
	}

	@Operation(summary = "Ghi chỉ số kỳ hiện tại (API-UC03-03)",
			description = "Chỉ số giảm hoặc tiêu thụ tăng vọt phải gửi xacNhanBatThuong kèm ghi chú.")
	@ChoPhep(KY_THUAT)
	@PostMapping("/meter-readings")
	public ResponseEntity<ApiResponse<BanGhiChiSoResponse>> ghi(@RequestBody GhiChiSoRequest request) {
		return ApiResponse.created(this.ghiService.ghi(this.phamViTruyCap.cuaNguoiDangGoi(), request),
				"Ghi nhận chỉ số thành công");
	}

	@Operation(summary = "Sửa chỉ số kỳ hiện tại",
			description = "Thay toàn bộ, bắt buộc lý do. Không đổi gì thì không ghi và lý do bị bỏ.")
	@ChoPhep({ KY_THUAT, BAN_QUAN_LY })
	@PutMapping("/meter-readings/{readingId}")
	public ResponseEntity<ApiResponse<BanGhiChiSoResponse>> sua(@PathVariable String readingId,
			@RequestBody SuaChiSoRequest request) {
		return ApiResponse.ok(this.suaService.sua(this.phamViTruyCap.cuaNguoiDangGoi(), readingId, request),
				"Cập nhật chỉ số thành công");
	}

}
