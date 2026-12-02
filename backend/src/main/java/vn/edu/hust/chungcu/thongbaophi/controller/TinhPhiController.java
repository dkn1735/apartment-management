package vn.edu.hust.chungcu.thongbaophi.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.KetQuaTinhPhiResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.KiemTraTinhPhiResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.TinhPhiRequest;
import vn.edu.hust.chungcu.thongbaophi.service.KiemTraTinhPhiService;
import vn.edu.hust.chungcu.thongbaophi.service.TinhPhiService;

/**
 * Chạy và kiểm tra tính phí kỳ (spec 0024, AC-1, AC-14). Body của {@code POST} nhận thô
 * để mọi body sai đều ra 400 {@code VALIDATION_FAILED} và để thứ tự 403 trước 400 do
 * service giữ.
 */
@Tag(name = "Thông báo phí")
@RestController
@RequestMapping("/api/v1/billing-notices/calculate")
public class TinhPhiController {

	private final TinhPhiService tinhPhi;

	private final KiemTraTinhPhiService kiemTra;

	private final PhamViTruyCapService phamViTruyCap;

	public TinhPhiController(TinhPhiService tinhPhi, KiemTraTinhPhiService kiemTra,
			PhamViTruyCapService phamViTruyCap) {
		this.tinhPhi = tinhPhi;
		this.kiemTra = kiemTra;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Chạy tính toán tự động thông báo phí kỳ (API-UC04-03)",
			description = "Lập bản nháp thông báo phí của mọi căn đang dùng trong kỳ đã kết thúc. Căn còn chỉ số "
					+ "chờ xác minh bị bỏ qua và được chỉ rõ. Chạy lại cùng kỳ cập nhật bản nháp, không tạo trùng.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = TinhPhiRequest.class))))
	@ChoPhep(KE_TOAN)
	@PostMapping
	public ResponseEntity<ApiResponse<KetQuaTinhPhiResponse>> chay(@RequestBody(required = false) byte[] body) {
		return ApiResponse.ok(this.tinhPhi.chay(this.phamViTruyCap.cuaNguoiDangGoi(), body),
				"Chạy tính toán tự động thông báo phí kỳ thành công");
	}

	@Operation(summary = "Kiểm tra đủ dữ liệu trước khi tính phí",
			description = "Dùng đúng phép lập kế hoạch của lần chạy thật nhưng không ghi gì. Khoản thiếu giá được "
					+ "trả trong response.")
	@ChoPhep(KE_TOAN)
	@GetMapping("/check")
	public ResponseEntity<ApiResponse<KiemTraTinhPhiResponse>> kiemTra(
			@RequestParam(required = false) String kyTinhPhi) {
		return ApiResponse.ok(this.kiemTra.kiemTra(this.phamViTruyCap.cuaNguoiDangGoi(), kyTinhPhi),
				"Kiểm tra dữ liệu tính phí thành công");
	}

}
