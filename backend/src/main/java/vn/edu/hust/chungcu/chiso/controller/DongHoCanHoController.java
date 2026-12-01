package vn.edu.hust.chungcu.chiso.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_TRI;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.chiso.dto.DongHoCanHoResponse;
import vn.edu.hust.chungcu.chiso.service.TraCuuDongHoService;
import vn.edu.hust.chungcu.common.api.ApiResponse;

@Tag(name = "Đồng hồ điện nước")
@RestController
@RequestMapping("/api/v1/apartments")
public class DongHoCanHoController {

	private final TraCuuDongHoService traCuu;

	private final PhamViTruyCapService phamViTruyCap;

	public DongHoCanHoController(TraCuuDongHoService traCuu, PhamViTruyCapService phamViTruyCap) {
		this.traCuu = traCuu;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Đồng hồ điện nước của căn hộ",
			description = "BQL, BQT và kế toán của tòa thấy đủ trường và đồng hồ đã ngừng. Cư dân đang ở căn chỉ thấy "
					+ "đồng hồ đang dùng với thông tin rút gọn. Ngoài phạm vi trả 404.")
	@ChoPhep({ BAN_QUAN_LY, BAN_QUAN_TRI, KE_TOAN, CU_DAN })
	@GetMapping("/{apartmentId}/meters")
	public ResponseEntity<ApiResponse<DongHoCanHoResponse>> xem(@PathVariable String apartmentId) {
		return ApiResponse.ok(this.traCuu.cuaCanHo(apartmentId, this.phamViTruyCap.cuaNguoiDangGoi()),
				"Lấy đồng hồ của căn hộ thành công");
	}

}
