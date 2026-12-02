package vn.edu.hust.chungcu.thanhtoan.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.thanhtoan.cong.ThanhToanCongProperties;
import vn.edu.hust.chungcu.thanhtoan.dto.GiaLapRequest;
import vn.edu.hust.chungcu.thanhtoan.dto.KetQuaGiaLap;
import vn.edu.hust.chungcu.thanhtoan.service.GiaLapService;

/**
 * Cổng giả lập cho dev và demo (spec 0028, AC-10). Chỉ tạo khi
 * {@code app.thanh-toan.cong = gia-lap}; với {@code vnpay} đường dẫn này trả 404.
 */
@Tag(name = "Thanh toán")
@RestController
@ConditionalOnProperty(name = "app.thanh-toan.cong", havingValue = ThanhToanCongProperties.GIA_LAP)
public class GiaLapController {

	private final GiaLapService giaLap;

	private final PhamViTruyCapService phamViTruyCap;

	public GiaLapController(GiaLapService giaLap, PhamViTruyCapService phamViTruyCap) {
		this.giaLap = giaLap;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Mô phỏng kết quả của cổng thanh toán (chỉ cổng giả lập)",
			description = "Dựng IPN đúng định dạng VNPAY, ký bằng khóa giả lập rồi xử lý như IPN thật.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = GiaLapRequest.class))))
	@ChoPhep(CU_DAN)
	@PostMapping("/api/v1/payments/simulator/{maYeuCau}")
	public ResponseEntity<ApiResponse<KetQuaGiaLap>> moPhong(@PathVariable String maYeuCau,
			@RequestBody(required = false) byte[] body) {
		return ApiResponse.ok(this.giaLap.moPhong(this.phamViTruyCap.cuaNguoiDangGoi(), maYeuCau, body),
				"Mô phỏng kết quả thanh toán thành công");
	}

}
