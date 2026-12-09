package vn.edu.hust.chungcu.auth.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.QUAN_TRI_VIEN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.dto.DemIpResponse;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.DemIpTraCuuService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;

/** Xem IP đang đếm, tức sắp bị chặn (spec 0033). Chỉ Quản trị viên, chỉ đọc. */
@Tag(name = "IP bị chặn")
@RestController
@RequestMapping("/api/v1/ip-counters")
public class DemIpController {

	private final DemIpTraCuuService traCuu;

	public DemIpController(DemIpTraCuuService traCuu) {
		this.traCuu = traCuu;
	}

	@Operation(operationId = "danhSachDemIp", summary = "Danh sách IP đang đếm",
			description = "IP có bộ đếm lớn hơn 0, lượt cuối còn trong cửa sổ và không đang chặn, của cả đăng nhập sai "
					+ "(spec 0030) và quên mật khẩu (spec 0031). Cửa sổ trượt: bộ đếm tự về 0 lúc hetDemLuc, "
					+ "mỗi lượt mới làm mốc này lùi lại. Mặc định gần ngưỡng nhất trước.")
	@ChoPhep({ QUAN_TRI_VIEN })
	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<DemIpResponse>>> danhSach(
			@Parameter(description = "Trang, bắt đầu từ 1",
					schema = @Schema(type = "integer", minimum = "1", defaultValue = "1")) @RequestParam(
							required = false) String page,
			@Parameter(description = "Số dòng mỗi trang, tối đa 100",
					schema = @Schema(type = "integer", minimum = "1", maximum = "100",
							defaultValue = "20")) @RequestParam(required = false) String size,
			@Parameter(description = "mucDo hoặc hetDemLuc, cộng ,asc hoặc ,desc",
					schema = @Schema(type = "string",
							defaultValue = DemIpTraCuuService.SAP_XEP_MAC_DINH)) @RequestParam(
									required = false) String sort,
			@Parameter(description = "Lọc một loại",
					schema = @Schema(implementation = LoaiChanIp.class)) @RequestParam(required = false) String loai,
			@Parameter(description = "Tìm theo IP, tối đa 100 ký tự",
					schema = @Schema(type = "string", maxLength = 100)) @RequestParam(required = false) String q) {
		return TaiKhoanController.khongLuu(
				ApiResponse.ok(this.traCuu.danhSach(page, size, sort, loai, q), "Tra cứu IP đang đếm thành công"));
	}

}
