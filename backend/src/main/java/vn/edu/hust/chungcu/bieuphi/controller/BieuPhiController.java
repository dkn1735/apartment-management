package vn.edu.hust.chungcu.bieuphi.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_TRI;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;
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
import vn.edu.hust.chungcu.bieuphi.dto.BanHanhBieuPhiRequest;
import vn.edu.hust.chungcu.bieuphi.dto.DanhMucBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.dto.HuyBieuPhiRequest;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.service.BanHanhBieuPhiService;
import vn.edu.hust.chungcu.bieuphi.service.HuyBieuPhiService;
import vn.edu.hust.chungcu.bieuphi.service.TraCuuBieuPhiService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;

/**
 * Biểu phí dịch vụ (spec 0023, API surface). Body của hai {@code POST} nhận thô để mọi
 * body sai (rỗng, hỏng, không phải object) đều ra 400 {@code VALIDATION_FAILED} và để thứ
 * tự 403 trước 400 do service giữ.
 */
@Tag(name = "Biểu phí dịch vụ")
@RestController
@RequestMapping("/api/v1/service-tariffs")
public class BieuPhiController {

	private final TraCuuBieuPhiService traCuu;

	private final BanHanhBieuPhiService banHanh;

	private final HuyBieuPhiService huy;

	private final PhamViTruyCapService phamViTruyCap;

	public BieuPhiController(TraCuuBieuPhiService traCuu, BanHanhBieuPhiService banHanh, HuyBieuPhiService huy,
			PhamViTruyCapService phamViTruyCap) {
		this.traCuu = traCuu;
		this.banHanh = banHanh;
		this.huy = huy;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Danh mục biểu phí dịch vụ (API-UC04-01)",
			description = "Luôn đủ bảy khoản: giá đang áp dụng (null khi chưa cấu hình) và các giá sắp áp dụng. "
					+ "BQT và cư dân không thấy người thực hiện, lý do hủy hay bản đã hủy.")
	@ChoPhep({ BAN_QUAN_LY, BAN_QUAN_TRI, KE_TOAN, CU_DAN })
	@GetMapping
	public ResponseEntity<ApiResponse<DanhMucBieuPhiResponse>> danhMuc() {
		return ApiResponse.ok(this.traCuu.danhMuc(this.phamViTruyCap.cuaNguoiDangGoi()),
				"Tra cứu danh mục biểu phí dịch vụ thành công");
	}

	@Operation(summary = "Lịch sử phiên bản biểu phí",
			description = "Mọi phiên bản kể cả đã hủy, mới nhất trước. Lọc theo khoản bằng tên hằng của KhoanBieuPhi.")
	@ChoPhep({ BAN_QUAN_LY, KE_TOAN })
	@GetMapping("/history")
	public ResponseEntity<ApiResponse<PageResponse<PhienBanBieuPhiResponse>>> lichSu(
			@RequestParam(required = false) String khoan, @RequestParam(required = false) String page,
			@RequestParam(required = false) String size) {
		return ApiResponse.ok(this.traCuu.lichSu(this.phamViTruyCap.cuaNguoiDangGoi(), khoan, page, size),
				"Tra cứu lịch sử biểu phí dịch vụ thành công");
	}

	@Operation(summary = "Ban hành biểu phí dịch vụ (API-UC04-02)",
			description = "Ban hành một phiên bản giá cho một khoản, bắt đầu từ ngày 1 của tháng không sớm hơn tháng "
					+ "hiện tại. Điện và nước nhập theo bậc lũy tiến, các khoản còn lại nhập đơn giá.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = BanHanhBieuPhiRequest.class))))
	@ChoPhep(KE_TOAN)
	@PostMapping
	public ResponseEntity<ApiResponse<PhienBanBieuPhiResponse>> banHanh(@RequestBody(required = false) byte[] body) {
		return ApiResponse.created(this.banHanh.banHanh(this.phamViTruyCap.cuaNguoiDangGoi(), body),
				"Ban hành biểu phí dịch vụ thành công");
	}

	@Operation(summary = "Hủy phiên bản biểu phí",
			description = "Chỉ hủy được bản có tháng hiệu lực từ tháng hiện tại trở đi, kèm lý do. Bản đã hủy hoặc "
					+ "đã áp dụng cho tháng đã qua trả 409.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = HuyBieuPhiRequest.class))))
	@ChoPhep(KE_TOAN)
	@PostMapping("/{tariffId}/cancel")
	public ResponseEntity<ApiResponse<PhienBanBieuPhiResponse>> huy(@PathVariable String tariffId,
			@RequestBody(required = false) byte[] body) {
		return ApiResponse.ok(this.huy.huy(this.phamViTruyCap.cuaNguoiDangGoi(), tariffId, body),
				"Hủy biểu phí dịch vụ thành công");
	}

}
