package vn.edu.hust.chungcu.thongbaophi.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.thongbaophi.dto.ThongBaoPhiChiTiet;
import vn.edu.hust.chungcu.thongbaophi.dto.ThongBaoPhiTomTat;
import vn.edu.hust.chungcu.thongbaophi.service.TraCuuThongBaoPhiService;

/** Xem thông báo phí cho kế toán (spec 0024, AC-15, AC-16; tính năng 28 làm dày). */
@Tag(name = "Thông báo phí")
@RestController
@RequestMapping("/api/v1/billing-notices")
public class ThongBaoPhiController {

	private final TraCuuThongBaoPhiService traCuu;

	private final PhamViTruyCapService phamViTruyCap;

	public ThongBaoPhiController(TraCuuThongBaoPhiService traCuu, PhamViTruyCapService phamViTruyCap) {
		this.traCuu = traCuu;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Tra cứu danh sách thông báo phí (API-UC04-04)",
			description = "Lọc theo kỳ; luôn sắp theo kỳ giảm dần rồi mã căn tăng dần, không nhận sort.")
	@ChoPhep(KE_TOAN)
	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<ThongBaoPhiTomTat>>> danhSach(
			@RequestParam(required = false) String kyTinhPhi, @RequestParam(required = false) String page,
			@RequestParam(required = false) String size) {
		return ApiResponse.ok(this.traCuu.danhSach(this.phamViTruyCap.cuaNguoiDangGoi(), kyTinhPhi, page, size),
				"Tra cứu danh sách thông báo phí thành công");
	}

	@Operation(summary = "Chi tiết thông báo phí (API-UC04-05)",
			description = "Các dòng chi tiết theo thứ tự lập và các đoạn tiêu thụ đã dùng để tính.")
	@ChoPhep(KE_TOAN)
	@GetMapping("/{billingNoticeId}")
	public ResponseEntity<ApiResponse<ThongBaoPhiChiTiet>> chiTiet(@PathVariable String billingNoticeId) {
		return ApiResponse.ok(this.traCuu.chiTiet(this.phamViTruyCap.cuaNguoiDangGoi(), billingNoticeId),
				"Lấy chi tiết thông báo phí thành công");
	}

}
