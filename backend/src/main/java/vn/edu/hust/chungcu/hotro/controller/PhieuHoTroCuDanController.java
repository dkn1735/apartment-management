package vn.edu.hust.chungcu.hotro.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;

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
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.hotro.dto.TomTatPhieuHoTro;
import vn.edu.hust.chungcu.hotro.service.TraCuuPhieuHoTroService;

/** Phiếu hỗ trợ của các căn cư dân đang cư trú (spec 0038, API surface). */
@Tag(name = "Phiếu hỗ trợ")
@RestController
@RequestMapping("/api/v1/resident/support-tickets")
public class PhieuHoTroCuDanController {

	private final TraCuuPhieuHoTroService traCuu;

	private final PhamViTruyCapService phamViTruyCap;

	public PhieuHoTroCuDanController(TraCuuPhieuHoTroService traCuu, PhamViTruyCapService phamViTruyCap) {
		this.traCuu = traCuu;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Danh sách phiếu của căn (API-UC06-03)",
			description = "Mọi phiếu của các căn người gọi đang cư trú, kể cả phiếu người nhà đã gửi; mới nhất trước, "
					+ "sắp xếp cố định. Bỏ trống trangThai là Tất cả. maCanHo ngoài phạm vi trả 404.")
	@ChoPhep(CU_DAN)
	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<TomTatPhieuHoTro>>> danhSachPhieuCuaCan(
			@RequestParam(required = false) String maCanHo, @RequestParam(required = false) String trangThai,
			@RequestParam(required = false) String page, @RequestParam(required = false) String size) {
		return ApiResponse.ok(
				this.traCuu.danhSach(this.phamViTruyCap.cuaNguoiDangGoi(), maCanHo, trangThai, page, size),
				"Danh sách phiếu yêu cầu hỗ trợ thành công");
	}

	@Operation(summary = "Căn của tôi để gửi phiếu",
			description = "Các căn người gọi đang cư trú hôm nay, mã tăng dần; rỗng khi không còn cư trú.")
	@ChoPhep(CU_DAN)
	@GetMapping("/apartments")
	public ResponseEntity<ApiResponse<List<String>>> canCuaToi() {
		return ApiResponse.ok(this.traCuu.canCuaToi(this.phamViTruyCap.cuaNguoiDangGoi()),
				"Danh sách căn hộ của bạn thành công");
	}

}
