package vn.edu.hust.chungcu.thanhtoan.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.thanhtoan.dto.BienNhan;
import vn.edu.hust.chungcu.thanhtoan.dto.PhiCanTra;
import vn.edu.hust.chungcu.thanhtoan.dto.TaoYeuCauRequest;
import vn.edu.hust.chungcu.thanhtoan.dto.TrangThaiYeuCau;
import vn.edu.hust.chungcu.thanhtoan.dto.YeuCauThanhToan;
import vn.edu.hust.chungcu.thanhtoan.service.BienNhanService;
import vn.edu.hust.chungcu.thanhtoan.service.PhiCanTraService;
import vn.edu.hust.chungcu.thanhtoan.service.TaoYeuCauService;
import vn.edu.hust.chungcu.thanhtoan.service.TrangThaiYeuCauService;

/**
 * Phí cần trả, tạo yêu cầu cổng, trạng thái và biên nhận (spec 0028, AC-1 tới AC-5,
 * AC-11, AC-13). Body tạo yêu cầu nhận thô để thứ tự lỗi do service giữ.
 */
@Tag(name = "Thanh toán")
@RestController
public class ThanhToanTrucTuyenController {

	private final PhiCanTraService phiCanTra;

	private final TaoYeuCauService taoYeuCau;

	private final TrangThaiYeuCauService trangThai;

	private final BienNhanService bienNhan;

	private final PhamViTruyCapService phamViTruyCap;

	public ThanhToanTrucTuyenController(PhiCanTraService phiCanTra, TaoYeuCauService taoYeuCau,
			TrangThaiYeuCauService trangThai, BienNhanService bienNhan, PhamViTruyCapService phamViTruyCap) {
		this.phiCanTra = phiCanTra;
		this.taoYeuCau = taoYeuCau;
		this.trangThai = trangThai;
		this.bienNhan = bienNhan;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Xem danh sách phí cần thanh toán (API-UC05-01)",
			description = "Các kỳ đã phát hành còn nợ của căn cư dân đang ở, kèm số có thể trả và yêu cầu cổng còn mở. "
					+ "Không phân trang.")
	@ChoPhep(CU_DAN)
	@GetMapping("/api/v1/resident/billing-notices/unpaid")
	public ResponseEntity<ApiResponse<PhiCanTra>> phiCanTra() {
		return ApiResponse.ok(this.phiCanTra.cua(this.phamViTruyCap.cuaNguoiDangGoi()),
				"Lấy danh sách thông báo phí chưa thanh toán thành công");
	}

	@Operation(summary = "Khởi tạo giao dịch thanh toán cổng điện tử (API-UC05-02)",
			description = "Tạo yêu cầu giữ chỗ 15 phút cho đủ số còn lại của một kỳ. Kỳ đã có yêu cầu còn mở thì trả "
					+ "200 với yêu cầu đó.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = TaoYeuCauRequest.class))))
	@ChoPhep(CU_DAN)
	@PostMapping("/api/v1/payments/create-intent")
	public ResponseEntity<ApiResponse<YeuCauThanhToan>> taoYeuCau(@RequestBody(required = false) byte[] body,
			HttpServletRequest request) {
		TaoYeuCauService.KetQua kq = this.taoYeuCau.tao(this.phamViTruyCap.cuaNguoiDangGoi(), body,
				request.getRemoteAddr());
		String cau = "Khởi tạo giao dịch thanh toán cổng điện tử thành công";
		return kq.taoMoi() ? ApiResponse.created(kq.yeuCau(), cau) : ApiResponse.ok(kq.yeuCau(), cau);
	}

	@Operation(summary = "Tra cứu trạng thái xử lý giao dịch (API-UC05-04)",
			description = "transactionId là mã yêu cầu TT. Chỉ đọc dữ liệu đã ghi, không gọi cổng.")
	@ChoPhep({ CU_DAN, KE_TOAN })
	@GetMapping("/api/v1/payments/status/{transactionId}")
	public ResponseEntity<ApiResponse<TrangThaiYeuCau>> trangThai(@PathVariable String transactionId) {
		return ApiResponse.ok(this.trangThai.xem(this.phamViTruyCap.cuaNguoiDangGoi(), transactionId),
				"Tra cứu trạng thái xử lý giao dịch thành công");
	}

	@Operation(summary = "Lấy biên nhận điện tử (API-UC05-05)",
			description = "transactionId là mã giao dịch GD. Nội dung đọc lại từ bản đã lưu; hopLe là kết quả kiểm "
					+ "lại mã kiểm tra.")
	@ChoPhep({ CU_DAN, KE_TOAN })
	@GetMapping("/api/v1/payments/{transactionId}/receipt")
	public ResponseEntity<ApiResponse<BienNhan>> bienNhan(@PathVariable String transactionId) {
		return ApiResponse.ok(this.bienNhan.xem(this.phamViTruyCap.cuaNguoiDangGoi(), transactionId),
				"Lấy biên nhận điện tử thành công");
	}

}
