package vn.edu.hust.chungcu.chiso.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.dto.LapDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.NgungDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.SuaDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.ThayDongHoRequest;
import vn.edu.hust.chungcu.chiso.service.LapDongHoService;
import vn.edu.hust.chungcu.chiso.service.NgungDongHoService;
import vn.edu.hust.chungcu.chiso.service.SuaDongHoService;
import vn.edu.hust.chungcu.chiso.service.ThayDongHoService;
import vn.edu.hust.chungcu.common.api.ApiResponse;

/** Lắp, sửa, ngừng và thay đồng hồ (spec 0017, API surface). */
@Tag(name = "Đồng hồ điện nước")
@RestController
@RequestMapping("/api/v1/meters")
public class QuanLyDongHoController {

	private final LapDongHoService lapService;

	private final SuaDongHoService suaService;

	private final NgungDongHoService ngungService;

	private final ThayDongHoService thayService;

	private final PhamViTruyCapService phamViTruyCap;

	public QuanLyDongHoController(LapDongHoService lapService, SuaDongHoService suaService,
			NgungDongHoService ngungService, ThayDongHoService thayService, PhamViTruyCapService phamViTruyCap) {
		this.lapService = lapService;
		this.suaService = suaService;
		this.ngungService = ngungService;
		this.thayService = thayService;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Lắp đồng hồ",
			description = "Đúng một nơi lắp: căn hộ hoặc khu vực dùng chung. Mỗi căn tối đa một đồng hồ đang hoạt động "
					+ "mỗi loại; số seri không trùng giữa các đồng hồ đang hoạt động.")
	@ChoPhep(BAN_QUAN_LY)
	@PostMapping
	public ResponseEntity<ApiResponse<DongHoResponse>> lap(@RequestBody LapDongHoRequest request) {
		return ApiResponse.created(this.lapService.lap(this.phamViTruyCap.cuaNguoiDangGoi(), request),
				"Lắp đồng hồ thành công");
	}

	@Operation(summary = "Sửa đồng hồ",
			description = "Không đổi được loại và nơi lắp. Chỉ số ban đầu và ngày lắp chỉ sửa được khi chưa có bản ghi.")
	@ChoPhep(BAN_QUAN_LY)
	@PutMapping("/{meterId}")
	public ResponseEntity<ApiResponse<DongHoResponse>> sua(@PathVariable String meterId,
			@RequestBody SuaDongHoRequest request) {
		return ApiResponse.ok(this.suaService.sua(this.phamViTruyCap.cuaNguoiDangGoi(), meterId, request),
				"Cập nhật đồng hồ thành công");
	}

	@Operation(summary = "Ngừng sử dụng đồng hồ", description = "Trạng thái cuối, không bật lại được.")
	@ChoPhep(BAN_QUAN_LY)
	@PostMapping("/{meterId}/stop")
	public ResponseEntity<ApiResponse<DongHoResponse>> ngung(@PathVariable String meterId,
			@RequestBody NgungDongHoRequest request) {
		return ApiResponse.ok(this.ngungService.ngung(this.phamViTruyCap.cuaNguoiDangGoi(), meterId, request),
				"Ngừng sử dụng đồng hồ thành công");
	}

	@Operation(summary = "Thay đồng hồ",
			description = "Ngừng đồng hồ cũ và thêm đồng hồ mới cùng loại, cùng nơi lắp trong một transaction.")
	@ChoPhep(BAN_QUAN_LY)
	@PostMapping("/{meterId}/replace")
	public ResponseEntity<ApiResponse<DongHoResponse>> thay(@PathVariable String meterId,
			@RequestBody ThayDongHoRequest request) {
		return ApiResponse.created(this.thayService.thay(this.phamViTruyCap.cuaNguoiDangGoi(), meterId, request),
				"Thay đồng hồ thành công");
	}

}
