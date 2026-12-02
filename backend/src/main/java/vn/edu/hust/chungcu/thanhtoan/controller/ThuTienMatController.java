package vn.edu.hust.chungcu.thanhtoan.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import vn.edu.hust.chungcu.thanhtoan.dto.ChuanBiLapPhieu;
import vn.edu.hust.chungcu.thanhtoan.dto.LapPhieuRequest;
import vn.edu.hust.chungcu.thanhtoan.dto.PhieuThu;
import vn.edu.hust.chungcu.thanhtoan.service.ChuanBiLapPhieuService;
import vn.edu.hust.chungcu.thanhtoan.service.LapPhieuService;
import vn.edu.hust.chungcu.thanhtoan.service.PhieuThuService;

/**
 * Lập phiếu thu tiền mặt, chuẩn bị form và xem phiếu (spec 0027, AC-1, AC-14, AC-15).
 * Body của {@code POST} nhận thô để thứ tự lỗi do service giữ.
 */
@Tag(name = "Thanh toán")
@RestController
@RequestMapping("/api/v1/payments/cash-collection")
public class ThuTienMatController {

	private static final String MO_TA_TAO = "Lập một phiếu thu số PT cho một căn, mỗi kỳ một giao dịch chờ đối soát. "
			+ "Gửi lại cùng khóa yêu cầu và cùng nội dung trả 200 với phiếu cũ.";

	private final LapPhieuService lapPhieu;

	private final PhieuThuService phieuThu;

	private final ChuanBiLapPhieuService chuanBi;

	private final PhamViTruyCapService phamViTruyCap;

	public ThuTienMatController(LapPhieuService lapPhieu, PhieuThuService phieuThu, ChuanBiLapPhieuService chuanBi,
			PhamViTruyCapService phamViTruyCap) {
		this.lapPhieu = lapPhieu;
		this.phieuThu = phieuThu;
		this.chuanBi = chuanBi;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Lập phiếu thu tiền mặt tại quầy (API-UC04-07)", description = MO_TA_TAO,
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = LapPhieuRequest.class))))
	@ChoPhep(KE_TOAN)
	@PostMapping
	public ResponseEntity<ApiResponse<PhieuThu>> lap(@RequestBody(required = false) byte[] body) {
		LapPhieuService.KetQua kq = this.lapPhieu.lap(this.phamViTruyCap.cuaNguoiDangGoi(), body);
		String cau = "Ghi nhận thu tiền mặt tại quầy thành công";
		return kq.taoMoi() ? ApiResponse.created(kq.phieu(), cau) : ApiResponse.ok(kq.phieu(), cau);
	}

	@Operation(summary = "Chuẩn bị lập phiếu thu của một căn",
			description = "Người nộp khả dĩ và các thông báo thu được còn nợ, kèm số có thể thu.")
	@ChoPhep(KE_TOAN)
	@GetMapping("/prepare")
	public ResponseEntity<ApiResponse<ChuanBiLapPhieu>> chuanBi(
			@Parameter(description = "Mã căn hộ") @RequestParam(required = false) String maCanHo) {
		return ApiResponse.ok(this.chuanBi.chuanBi(maCanHo), "Chuẩn bị lập phiếu thu thành công");
	}

	@Operation(summary = "Xem phiếu thu tiền mặt")
	@ChoPhep(KE_TOAN)
	@GetMapping("/{soPhieu}")
	public ResponseEntity<ApiResponse<PhieuThu>> xem(@PathVariable String soPhieu) {
		return ApiResponse.ok(this.phieuThu.cua(soPhieu), "Xem phiếu thu thành công");
	}

}
