package vn.edu.hust.chungcu.thanhtoan.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.thanhtoan.dto.BoLocDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.dto.ChayDoiSoatRequest;
import vn.edu.hust.chungcu.thanhtoan.dto.GiaoDichDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.dto.HuyGiaoDichRequest;
import vn.edu.hust.chungcu.thanhtoan.dto.KetQuaChayDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.dto.KetQuaXacNhan;
import vn.edu.hust.chungcu.thanhtoan.dto.TongGiaoDichDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.dto.XacNhanRequest;
import vn.edu.hust.chungcu.thanhtoan.service.ChayDoiSoatService;
import vn.edu.hust.chungcu.thanhtoan.service.HuyGiaoDichService;
import vn.edu.hust.chungcu.thanhtoan.service.TraCuuDoiSoatService;
import vn.edu.hust.chungcu.thanhtoan.service.XacNhanService;

/**
 * Chạy đối soát, xác nhận gạch nợ, hủy và tra cứu giao dịch (spec 0027, AC-6 tới AC-13).
 * Body của các thao tác ghi nhận thô để thứ tự lỗi do service giữ.
 */
@Tag(name = "Thanh toán")
@RestController
@RequestMapping("/api/v1/reconciliation")
public class DoiSoatController {

	private static final String MO_TA_LOC = "Bộ lọc lặp lại được cho trangThaiGiaoDich, ketQuaDoiSoat, phuongThuc; "
			+ "tuNgay, denNgay là yyyy-MM-dd theo múi giờ của hệ thống.";

	private final ChayDoiSoatService chay;

	private final XacNhanService xacNhan;

	private final HuyGiaoDichService huy;

	private final TraCuuDoiSoatService traCuu;

	private final PhamViTruyCapService phamViTruyCap;

	public DoiSoatController(ChayDoiSoatService chay, XacNhanService xacNhan, HuyGiaoDichService huy,
			TraCuuDoiSoatService traCuu, PhamViTruyCapService phamViTruyCap) {
		this.chay = chay;
		this.xacNhan = xacNhan;
		this.huy = huy;
		this.traCuu = traCuu;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Chạy đối soát thanh toán tự động (API-UC04-08)",
			description = "Phân loại mọi giao dịch chờ khớp bộ lọc thành Khớp, Chênh lệch hoặc Không tìm thấy hóa "
					+ "đơn. Không đổi tiền.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = ChayDoiSoatRequest.class))))
	@ChoPhep(KE_TOAN)
	@PostMapping("/run")
	public ResponseEntity<ApiResponse<KetQuaChayDoiSoat>> chay(@RequestBody(required = false) byte[] body) {
		return ApiResponse.ok(this.chay.chay(this.phamViTruyCap.cuaNguoiDangGoi(), body),
				"Khởi chạy đối soát thanh toán tự động thành công");
	}

	@Operation(summary = "Xác nhận đối soát và gạch nợ (API-UC04-09)",
			description = "Khóa thông báo, phân loại lại, rồi tính lại số đã thu bằng tổng giao dịch thành công.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = XacNhanRequest.class))))
	@ChoPhep(KE_TOAN)
	@PutMapping("/{transactionId}/confirm")
	public ResponseEntity<ApiResponse<KetQuaXacNhan>> xacNhan(@PathVariable String transactionId,
			@RequestBody(required = false) byte[] body) {
		return ApiResponse.ok(this.xacNhan.xacNhan(this.phamViTruyCap.cuaNguoiDangGoi(), transactionId, body),
				"Xác nhận đối soát và gạch nợ công nợ thành công");
	}

	@Operation(summary = "Hủy giao dịch thanh toán tiền mặt hoặc cổng",
			description = "Hủy một giao dịch tiền mặt hoặc cổng thanh toán kèm lý do, kể cả sau khi đã gạch nợ (dư nợ "
					+ "tăng lại). Hủy giao dịch cổng không gọi cổng; hoàn tiền làm tay trên trang merchant.",
			requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
					mediaType = "application/json", schema = @Schema(implementation = HuyGiaoDichRequest.class))))
	@ChoPhep(KE_TOAN)
	@PostMapping("/{transactionId}/cancel")
	public ResponseEntity<ApiResponse<KetQuaXacNhan>> huy(@PathVariable String transactionId,
			@RequestBody(required = false) byte[] body) {
		return ApiResponse.ok(this.huy.huy(this.phamViTruyCap.cuaNguoiDangGoi(), transactionId, body),
				"Hủy giao dịch thanh toán thành công");
	}

	@Operation(summary = "Tra cứu giao dịch đối soát", description = MO_TA_LOC)
	@ChoPhep(KE_TOAN)
	@GetMapping("/transactions")
	public ResponseEntity<ApiResponse<PageResponse<GiaoDichDoiSoat>>> danhSach(
			@RequestParam(required = false) List<String> trangThaiGiaoDich,
			@RequestParam(required = false) List<String> ketQuaDoiSoat,
			@RequestParam(required = false) List<String> phuongThuc,
			@Parameter(description = "Kỳ tính phí yyyy-MM") @RequestParam(required = false) String kyTinhPhi,
			@RequestParam(required = false) String maToaNha,
			@Parameter(description = "Mã căn, khớp theo vị trí") @RequestParam(required = false) String q,
			@Parameter(description = "Số phiếu PT") @RequestParam(required = false) String soPhieu,
			@RequestParam(required = false) String tuNgay, @RequestParam(required = false) String denNgay,
			@RequestParam(required = false) String page, @RequestParam(required = false) String size,
			@Parameter(description = "thoiGianGiaoDich, soTien hoặc maGiaoDich, kèm asc hoặc desc",
					schema = @Schema(type = "string", defaultValue = "thoiGianGiaoDich,desc")) @RequestParam(
							required = false) String sort) {
		BoLocDoiSoat boLoc = new BoLocDoiSoat(trangThaiGiaoDich, ketQuaDoiSoat, phuongThuc, kyTinhPhi, maToaNha, q,
				soPhieu, tuNgay, denNgay);
		return ApiResponse.ok(this.traCuu.danhSach(boLoc, page, size, sort), "Tra cứu giao dịch đối soát thành công");
	}

	@Operation(summary = "Tổng hợp giao dịch đối soát",
			description = MO_TA_LOC + " Không có page, size, sort; cùng điều kiện với danh sách.")
	@ChoPhep(KE_TOAN)
	@GetMapping("/transactions/summary")
	public ResponseEntity<ApiResponse<TongGiaoDichDoiSoat>> tongHop(
			@RequestParam(required = false) List<String> trangThaiGiaoDich,
			@RequestParam(required = false) List<String> ketQuaDoiSoat,
			@RequestParam(required = false) List<String> phuongThuc, @RequestParam(required = false) String kyTinhPhi,
			@RequestParam(required = false) String maToaNha, @RequestParam(required = false) String q,
			@RequestParam(required = false) String soPhieu, @RequestParam(required = false) String tuNgay,
			@RequestParam(required = false) String denNgay) {
		BoLocDoiSoat boLoc = new BoLocDoiSoat(trangThaiGiaoDich, ketQuaDoiSoat, phuongThuc, kyTinhPhi, maToaNha, q,
				soPhieu, tuNgay, denNgay);
		return ApiResponse.ok(this.traCuu.tongHop(boLoc), "Tổng hợp giao dịch đối soát thành công");
	}

}
