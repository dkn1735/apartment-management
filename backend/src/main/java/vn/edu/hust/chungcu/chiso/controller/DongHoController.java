package vn.edu.hust.chungcu.chiso.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KY_THUAT;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.service.BoLocYeuCau;
import vn.edu.hust.chungcu.chiso.service.TraCuuDongHoService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;

@Tag(name = "Đồng hồ điện nước")
@RestController
@RequestMapping("/api/v1/meters")
public class DongHoController {

	private final TraCuuDongHoService traCuu;

	private final PhamViTruyCapService phamViTruyCap;

	public DongHoController(TraCuuDongHoService traCuu, PhamViTruyCapService phamViTruyCap) {
		this.traCuu = traCuu;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Danh sách đồng hồ (API-UC03-01)",
			description = "Chỉ đồng hồ thuộc tòa trong phạm vi. Mặc định chỉ đồng hồ đang hoạt động, sắp theo nơi lắp. "
					+ "tinhTrangKy tính theo kỳ là tháng hiện tại và lặp được.")
	@ChoPhep({ BAN_QUAN_LY, KY_THUAT })
	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<DongHoResponse>>> danhSach(
			@RequestParam(required = false) String maToaNha, @RequestParam(required = false) String loaiDongHo,
			@RequestParam(required = false) String noiLap, @RequestParam(required = false) List<String> trangThaiDongHo,
			@RequestParam(required = false) List<String> tinhTrangKy, @RequestParam(required = false) String q,
			@RequestParam(required = false) String page, @RequestParam(required = false) String size,
			@RequestParam(required = false) String sort) {
		BoLocYeuCau loc = new BoLocYeuCau(maToaNha, loaiDongHo, noiLap, trangThaiDongHo, tinhTrangKy, q, page, size,
				sort);
		return ApiResponse.ok(this.traCuu.danhSach(this.phamViTruyCap.cuaNguoiDangGoi(), loc),
				"Lấy danh sách đồng hồ thành công");
	}

}
