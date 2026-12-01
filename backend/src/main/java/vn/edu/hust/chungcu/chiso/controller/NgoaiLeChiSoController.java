package vn.edu.hust.chungcu.chiso.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KY_THUAT;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.dto.BanGhiHangDoiResponse;
import vn.edu.hust.chungcu.chiso.dto.BaoSuCoRequest;
import vn.edu.hust.chungcu.chiso.dto.XacMinhNgoaiLeRequest;
import vn.edu.hust.chungcu.chiso.service.BaoSuCoService;
import vn.edu.hust.chungcu.chiso.service.BoLocHangDoiYeuCau;
import vn.edu.hust.chungcu.chiso.service.HangDoiBanGhiService;
import vn.edu.hust.chungcu.chiso.service.XacMinhNgoaiLeService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;

/** Đồng hồ lỗi và xác minh ngoại lệ (spec 0019, API surface). */
@Tag(name = "Chỉ số điện nước")
@RestController
@RequestMapping("/api/v1/meter-readings")
public class NgoaiLeChiSoController {

	private final BaoSuCoService baoSuCoService;

	private final XacMinhNgoaiLeService xacMinhService;

	private final HangDoiBanGhiService hangDoiService;

	private final PhamViTruyCapService phamViTruyCap;

	public NgoaiLeChiSoController(BaoSuCoService baoSuCoService, XacMinhNgoaiLeService xacMinhService,
			HangDoiBanGhiService hangDoiService, PhamViTruyCapService phamViTruyCap) {
		this.baoSuCoService = baoSuCoService;
		this.xacMinhService = xacMinhService;
		this.hangDoiService = hangDoiService;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Báo sự cố đồng hồ (API-UC03-04)",
			description = "Đứt niêm phong kèm chỉ số và chờ BQL xác minh; hỏng hoặc không tiếp cận thành đồng hồ lỗi.")
	@ChoPhep(KY_THUAT)
	@PostMapping("/exception-report")
	public ResponseEntity<ApiResponse<BanGhiChiSoResponse>> baoSuCo(@RequestBody BaoSuCoRequest request) {
		return ApiResponse.created(this.baoSuCoService.bao(this.phamViTruyCap.cuaNguoiDangGoi(), request),
				"Báo sự cố đồng hồ thành công");
	}

	@Operation(summary = "Xác minh ngoại lệ (API-UC03-05)",
			description = "Duyệt với lượng tính ở server theo loại ngoại lệ, hoặc từ chối thành đồng hồ lỗi.")
	@ChoPhep(BAN_QUAN_LY)
	@PutMapping("/{readingId}/verify-exception")
	public ResponseEntity<ApiResponse<BanGhiChiSoResponse>> xacMinh(@PathVariable String readingId,
			@RequestBody XacMinhNgoaiLeRequest request) {
		BanGhiChiSoResponse banGhi = this.xacMinhService.xacMinh(this.phamViTruyCap.cuaNguoiDangGoi(), readingId,
				request);
		// Sau xác minh, chỉ bản ghi được duyệt là "Đã ghi nhận"
		String cau = "Đã ghi nhận".equals(banGhi.trangThaiGhi()) ? "Duyệt ngoại lệ thành công"
				: "Từ chối bản ghi thành công";
		return ApiResponse.ok(banGhi, cau);
	}

	@Operation(summary = "Hàng đợi chờ xác minh và đồng hồ lỗi",
			description = "Mọi kỳ, chỉ tòa trong phạm vi. Mặc định chỉ bản ghi chờ xác minh, kỳ cũ trước. "
					+ "trangThaiGhi lặp được; conLoi chỉ giữ đồng hồ còn lỗi.")
	@ChoPhep(BAN_QUAN_LY)
	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<BanGhiHangDoiResponse>>> hangDoi(
			@RequestParam(required = false) List<String> trangThaiGhi, @RequestParam(required = false) String maToaNha,
			@RequestParam(required = false) String loaiDongHo, @RequestParam(required = false) String kyGhiChiSo,
			@RequestParam(required = false) String conLoi, @RequestParam(required = false) String q,
			@RequestParam(required = false) String page, @RequestParam(required = false) String size,
			@RequestParam(required = false) String sort) {
		BoLocHangDoiYeuCau loc = new BoLocHangDoiYeuCau(trangThaiGhi, maToaNha, loaiDongHo, kyGhiChiSo, conLoi, q, page,
				size, sort);
		return ApiResponse.ok(this.hangDoiService.danhSach(this.phamViTruyCap.cuaNguoiDangGoi(), loc),
				"Lấy danh sách bản ghi thành công");
	}

}
