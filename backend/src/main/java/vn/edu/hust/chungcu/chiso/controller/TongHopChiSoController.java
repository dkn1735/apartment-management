package vn.edu.hust.chungcu.chiso.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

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
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;
import vn.edu.hust.chungcu.chiso.dto.TomTatKy;
import vn.edu.hust.chungcu.chiso.service.BoLocTongHopYeuCau;
import vn.edu.hust.chungcu.chiso.service.TomTatKyService;
import vn.edu.hust.chungcu.chiso.service.TraTongHopService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;

/** Tổng hợp chỉ số cho kế toán (spec 0020, API surface). */
@Tag(name = "Chỉ số điện nước")
@RestController
@RequestMapping("/api/v1/meter-readings/batch")
public class TongHopChiSoController {

	private final TraTongHopService traService;

	private final TomTatKyService tomTatService;

	private final PhamViTruyCapService phamViTruyCap;

	public TongHopChiSoController(TraTongHopService traService, TomTatKyService tomTatService,
			PhamViTruyCapService phamViTruyCap) {
		this.traService = traService;
		this.tomTatService = tomTatService;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Tổng hợp chỉ số tiêu thụ theo kỳ (API-UC03-06)",
			description = "Mỗi dòng là một căn và một loại đồng hồ kèm các đoạn tiêu thụ. kyGhiChiSo bắt buộc; "
					+ "tinhTrang lặp được; sort theo maCanHo hoặc luongTieuThu.")
	@ChoPhep(KE_TOAN)
	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<DongTongHop>>> danhSach(
			@RequestParam(required = false) String kyGhiChiSo, @RequestParam(required = false) String maToaNha,
			@RequestParam(required = false) String loaiDongHo, @RequestParam(required = false) List<String> tinhTrang,
			@RequestParam(required = false) String coTheTinhLai, @RequestParam(required = false) String q,
			@RequestParam(required = false) String page, @RequestParam(required = false) String size,
			@RequestParam(required = false) String sort) {
		BoLocTongHopYeuCau loc = new BoLocTongHopYeuCau(kyGhiChiSo, maToaNha, loaiDongHo, tinhTrang, coTheTinhLai, q,
				page, size, sort);
		return ApiResponse.ok(this.traService.danhSach(this.phamViTruyCap.cuaNguoiDangGoi(), loc),
				"Tổng hợp chỉ số tiêu thụ phục vụ tính phí thành công");
	}

	@Operation(summary = "Tóm tắt chỉ số một kỳ",
			description = "Tổng lượng và số dòng theo loại. Vắng kyGhiChiSo thì lấy kỳ liền trước kỳ hiện tại.")
	@ChoPhep(KE_TOAN)
	@GetMapping("/summary")
	public ResponseEntity<ApiResponse<TomTatKy>> tomTat(@RequestParam(required = false) String kyGhiChiSo,
			@RequestParam(required = false) String maToaNha) {
		return ApiResponse.ok(this.tomTatService.tomTat(this.phamViTruyCap.cuaNguoiDangGoi(), kyGhiChiSo, maToaNha),
				"Lấy tóm tắt chỉ số kỳ thành công");
	}

}
