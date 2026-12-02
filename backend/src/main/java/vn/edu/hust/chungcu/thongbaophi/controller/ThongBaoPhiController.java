package vn.edu.hust.chungcu.thongbaophi.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_TRI;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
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
import vn.edu.hust.chungcu.thongbaophi.dto.BoLocThongBaoPhi;
import vn.edu.hust.chungcu.thongbaophi.dto.ThongBaoPhiChiTiet;
import vn.edu.hust.chungcu.thongbaophi.dto.ThongBaoPhiTomTat;
import vn.edu.hust.chungcu.thongbaophi.dto.TongHopThongBaoPhi;
import vn.edu.hust.chungcu.thongbaophi.service.TraCuuThongBaoPhiService;

/**
 * Xem thông báo phí cho kế toán, BQT và cư dân (spec 0024, AC-15, AC-16; spec 0025). Đọc
 * không ghi nhật ký kiểm toán.
 */
@Tag(name = "Thông báo phí")
@RestController
@RequestMapping("/api/v1/billing-notices")
public class ThongBaoPhiController {

	private static final String MO_TA_LOC = "Bộ lọc tùy chọn, kết hợp bằng AND. Kế toán và BQT thấy mọi tòa và bản "
			+ "nháp; cư dân chỉ thấy thông báo đã phát hành của căn đang ở. cuaToi=true cho người có thêm vai trò "
			+ "nhân viên xem góc nhìn cư dân của mình. trangThaiThanhToan so với trạng thái hiển thị, trong đó "
			+ "'Nợ đọng' suy ra từ ngày hôm nay, không lưu trong cột.";

	private final TraCuuThongBaoPhiService traCuu;

	private final PhamViTruyCapService phamViTruyCap;

	public ThongBaoPhiController(TraCuuThongBaoPhiService traCuu, PhamViTruyCapService phamViTruyCap) {
		this.traCuu = traCuu;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Tra cứu danh sách thông báo phí (API-UC04-04)",
			description = MO_TA_LOC + " Mặc định sắp theo kỳ giảm dần rồi mã căn tăng dần.")
	@ChoPhep({ KE_TOAN, BAN_QUAN_TRI, CU_DAN })
	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<ThongBaoPhiTomTat>>> danhSach(
			@Parameter(description = "Kỳ tính phí yyyy-MM") @RequestParam(required = false) String kyTinhPhi,
			@Parameter(description = "Mã tòa nhà") @RequestParam(required = false) String maToaNha,
			@Parameter(description = "Từ khóa mã căn, tối đa 20 ký tự",
					schema = @Schema(type = "string", maxLength = 20)) @RequestParam(required = false) String q,
			@Parameter(description = "Trạng thái phát hành, lặp lại được",
					array = @ArraySchema(schema = @Schema(type = "string",
							allowableValues = { "Bản nháp", "Đã phát hành", "Gửi thông báo thất bại" }))) @RequestParam(
									required = false) List<String> trangThaiPhatHanh,
			@Parameter(description = "Trạng thái thanh toán hiển thị, lặp lại được",
					array = @ArraySchema(schema = @Schema(type = "string",
							allowableValues = { "Chưa thanh toán", "Đã thanh toán một phần", "Đã thanh toán",
									"Nợ đọng" }))) @RequestParam(required = false) List<String> trangThaiThanhToan,
			@Parameter(description = "true để xem góc nhìn cư dân",
					schema = @Schema(type = "string", allowableValues = { "true", "false" })) @RequestParam(
							required = false) String cuaToi,
			@Parameter(description = "Trang, bắt đầu từ 1",
					schema = @Schema(type = "integer", minimum = "1", defaultValue = "1")) @RequestParam(
							required = false) String page,
			@Parameter(description = "Số dòng mỗi trang, tối đa 100",
					schema = @Schema(type = "integer", minimum = "1", maximum = "100",
							defaultValue = "20")) @RequestParam(required = false) String size,
			@Parameter(
					description = "Trường,chiều; trường là kyTinhPhi, maCanHo, tongTienPhaiThu, duNoConLai hoặc "
							+ "hanThanhToan",
					schema = @Schema(type = "string", defaultValue = "kyTinhPhi,desc")) @RequestParam(
							required = false) String sort) {
		BoLocThongBaoPhi boLoc = new BoLocThongBaoPhi(kyTinhPhi, maToaNha, q, trangThaiPhatHanh, trangThaiThanhToan,
				cuaToi);
		return ApiResponse.ok(this.traCuu.danhSach(this.phamViTruyCap.cuaNguoiDangGoi(), boLoc, page, size, sort),
				"Tra cứu danh sách thông báo phí thành công");
	}

	@Operation(summary = "Tổng hợp thông báo phí",
			description = MO_TA_LOC + " Không có page, size, sort; cùng điều kiện với danh sách.")
	@ChoPhep({ KE_TOAN, BAN_QUAN_TRI, CU_DAN })
	@GetMapping("/summary")
	public ResponseEntity<ApiResponse<TongHopThongBaoPhi>> tongHop(
			@Parameter(description = "Kỳ tính phí yyyy-MM") @RequestParam(required = false) String kyTinhPhi,
			@Parameter(description = "Mã tòa nhà") @RequestParam(required = false) String maToaNha,
			@Parameter(description = "Từ khóa mã căn, tối đa 20 ký tự",
					schema = @Schema(type = "string", maxLength = 20)) @RequestParam(required = false) String q,
			@Parameter(description = "Trạng thái phát hành, lặp lại được",
					array = @ArraySchema(schema = @Schema(type = "string",
							allowableValues = { "Bản nháp", "Đã phát hành", "Gửi thông báo thất bại" }))) @RequestParam(
									required = false) List<String> trangThaiPhatHanh,
			@Parameter(description = "Trạng thái thanh toán hiển thị, lặp lại được",
					array = @ArraySchema(schema = @Schema(type = "string",
							allowableValues = { "Chưa thanh toán", "Đã thanh toán một phần", "Đã thanh toán",
									"Nợ đọng" }))) @RequestParam(required = false) List<String> trangThaiThanhToan,
			@Parameter(description = "true để xem góc nhìn cư dân",
					schema = @Schema(type = "string", allowableValues = { "true", "false" })) @RequestParam(
							required = false) String cuaToi) {
		BoLocThongBaoPhi boLoc = new BoLocThongBaoPhi(kyTinhPhi, maToaNha, q, trangThaiPhatHanh, trangThaiThanhToan,
				cuaToi);
		return ApiResponse.ok(this.traCuu.tongHop(this.phamViTruyCap.cuaNguoiDangGoi(), boLoc),
				"Tổng hợp thông báo phí thành công");
	}

	@Operation(summary = "Chi tiết thông báo phí (API-UC04-05)",
			description = "Dòng chi tiết theo thứ tự lập, đoạn tiêu thụ đã tính, dư nợ và lịch sử nộp. Cư dân không "
					+ "nhận tên kế toán, mã bản ghi chỉ số, kết quả đối soát hay người nộp.")
	@ChoPhep({ KE_TOAN, BAN_QUAN_TRI, CU_DAN })
	@GetMapping("/{billingNoticeId}")
	public ResponseEntity<ApiResponse<ThongBaoPhiChiTiet>> chiTiet(@PathVariable String billingNoticeId,
			@Parameter(description = "true để xem góc nhìn cư dân",
					schema = @Schema(type = "string", allowableValues = { "true", "false" })) @RequestParam(
							required = false) String cuaToi) {
		return ApiResponse.ok(this.traCuu.chiTiet(this.phamViTruyCap.cuaNguoiDangGoi(), billingNoticeId, cuaToi),
				"Lấy chi tiết thông báo phí thành công");
	}

}
