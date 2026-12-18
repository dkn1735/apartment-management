package vn.edu.hust.chungcu.hotro.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KY_THUAT;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.hotro.dto.ChiTietPhieuHoTro;
import vn.edu.hust.chungcu.hotro.dto.GuiPhieuHoTroRequest;
import vn.edu.hust.chungcu.hotro.service.GuiPhieuHoTroService;
import vn.edu.hust.chungcu.hotro.service.TraCuuPhieuHoTroService;

/** Gửi phiếu và xem chi tiết phiếu yêu cầu hỗ trợ (spec 0038, API surface). */
@Tag(name = "Phiếu hỗ trợ")
@RestController
@RequestMapping("/api/v1/support-tickets")
public class PhieuHoTroController {

	private final GuiPhieuHoTroService gui;

	private final TraCuuPhieuHoTroService traCuu;

	private final PhamViTruyCapService phamViTruyCap;

	public PhieuHoTroController(GuiPhieuHoTroService gui, TraCuuPhieuHoTroService traCuu,
			PhamViTruyCapService phamViTruyCap) {
		this.gui = gui;
		this.traCuu = traCuu;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Gửi phiếu yêu cầu hỗ trợ (API-UC06-01)",
			description = "Cư dân gửi phiếu cho căn mình đang cư trú. Phiếu vào trạng thái Chờ tiếp nhận, mức ưu tiên "
					+ "Trung bình; trường lạ trong body (ví dụ mucDoUuTien) bị bỏ qua. Căn ngoài phạm vi trả 404. "
					+ "BQL của tòa nhận email báo sau khi lưu.")
	@ChoPhep(CU_DAN)
	@PostMapping
	public ResponseEntity<ApiResponse<ChiTietPhieuHoTro>> guiPhieu(@RequestBody GuiPhieuHoTroRequest request) {
		return ApiResponse.created(this.gui.gui(this.phamViTruyCap.cuaNguoiDangGoi(), request),
				"Gửi phiếu yêu cầu hỗ trợ thành công");
	}

	@Operation(summary = "Chi tiết phiếu yêu cầu hỗ trợ (API-UC06-04)",
			description = "Cư dân xem phiếu của căn đang cư trú; BQL và kỹ thuật xem phiếu của tòa được gán. Phiếu ngoài "
					+ "phạm vi, không tồn tại hoặc mã sai dạng đều trả 404.")
	@ChoPhep({ CU_DAN, BAN_QUAN_LY, KY_THUAT })
	@GetMapping("/{maTicket}")
	public ResponseEntity<ApiResponse<ChiTietPhieuHoTro>> chiTietPhieu(@PathVariable String maTicket) {
		return ApiResponse.ok(this.traCuu.chiTiet(this.phamViTruyCap.cuaNguoiDangGoi(), maTicket),
				"Chi tiết phiếu yêu cầu hỗ trợ thành công");
	}

}
