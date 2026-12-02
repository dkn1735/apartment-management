package vn.edu.hust.chungcu.thongbaophi.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.GuiLaiRequest;
import vn.edu.hust.chungcu.thongbaophi.dto.KetQuaGuiLaiMotResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.KetQuaGuiLaiResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.KetQuaPhatHanhResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.KiemTraPhatHanhResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.PhatHanhRequest;
import vn.edu.hust.chungcu.thongbaophi.service.GuiLaiService;
import vn.edu.hust.chungcu.thongbaophi.service.KiemTraPhatHanhService;
import vn.edu.hust.chungcu.thongbaophi.service.PhatHanhService;

/**
 * Phát hành hàng loạt, kiểm tra trước phát hành và gửi lại (spec 0026, AC-1, AC-10,
 * AC-15, AC-16). Body của {@code POST} theo lô nhận thô để mọi body sai đều ra 400
 * {@code VALIDATION_FAILED} và để thứ tự 403 trước 400 do service giữ.
 */
@Tag(name = "Thông báo phí")
@RestController
@RequestMapping("/api/v1/billing-notices")
public class PhatHanhController {

	private final PhatHanhService phatHanh;

	private final KiemTraPhatHanhService kiemTra;

	private final GuiLaiService guiLai;

	private final PhamViTruyCapService phamViTruyCap;

	public PhatHanhController(PhatHanhService phatHanh, KiemTraPhatHanhService kiemTra, GuiLaiService guiLai,
			PhamViTruyCapService phamViTruyCap) {
		this.phatHanh = phatHanh;
		this.kiemTra = kiemTra;
		this.guiLai = guiLai;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Phát hành thông báo phí hàng loạt (API-UC04-06)",
			description = "Phát hành mọi bản nháp của kỳ (lọc thêm theo tòa nếu có). Email được xếp vào hàng đợi và "
					+ "gửi ở nền. Gọi lại khi không còn bản nháp trả 200 với mọi số đếm 0.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = PhatHanhRequest.class))))
	@ChoPhep(KE_TOAN)
	@PostMapping("/publish")
	public ResponseEntity<ApiResponse<KetQuaPhatHanhResponse>> phatHanh(@RequestBody(required = false) byte[] body) {
		return ApiResponse.ok(this.phatHanh.phatHanh(this.phamViTruyCap.cuaNguoiDangGoi(), body),
				"Phát hành thông báo phí hàng loạt thành công");
	}

	@Operation(summary = "Kiểm tra trước khi phát hành và tiến độ gửi",
			description = "Không giữ khóa, không ghi. Trả số bản nháp, tổng tiền, số căn không có người nhận, số "
					+ "hạn đã qua và tiến độ gửi thư của kỳ.")
	@ChoPhep(KE_TOAN)
	@GetMapping("/publish/check")
	public ResponseEntity<ApiResponse<KiemTraPhatHanhResponse>> kiemTra(
			@RequestParam(required = false) String kyTinhPhi, @RequestParam(required = false) String maToaNha) {
		return ApiResponse.ok(this.kiemTra.kiemTra(this.phamViTruyCap.cuaNguoiDangGoi(), kyTinhPhi, maToaNha),
				"Kiểm tra phát hành thông báo phí thành công");
	}

	@Operation(summary = "Gửi lại thông báo phí thất bại theo lô",
			description = "Gửi lại các thông báo ở trạng thái Gửi thông báo thất bại và không đang gửi, mà căn có "
					+ "người nhận.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = GuiLaiRequest.class))))
	@ChoPhep(KE_TOAN)
	@PostMapping("/resend")
	public ResponseEntity<ApiResponse<KetQuaGuiLaiResponse>> guiLaiTheoLo(@RequestBody(required = false) byte[] body) {
		return ApiResponse.ok(this.guiLai.guiLaiTheoLo(this.phamViTruyCap.cuaNguoiDangGoi(), body),
				"Gửi lại thông báo phí thành công");
	}

	@Operation(summary = "Gửi lại một thông báo phí",
			description = "Áp dụng cho thông báo đã phát hành hoặc gửi thất bại, không đang gửi, mà căn có người nhận.")
	@ChoPhep(KE_TOAN)
	@PostMapping("/{billingNoticeId}/resend")
	public ResponseEntity<ApiResponse<KetQuaGuiLaiMotResponse>> guiLaiMot(@PathVariable String billingNoticeId) {
		return ApiResponse.ok(this.guiLai.guiLaiMot(this.phamViTruyCap.cuaNguoiDangGoi(), billingNoticeId),
				"Gửi lại thông báo phí thành công");
	}

}
