package vn.edu.hust.chungcu.auth.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.QUAN_TRI_VIEN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.dto.DemIpResponse;
import vn.edu.hust.chungcu.auth.dto.KetQuaXoaDemIp;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.dto.XoaDemIpResponse;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.DemIpTraCuuService;
import vn.edu.hust.chungcu.auth.service.NguoiQuanLy;
import vn.edu.hust.chungcu.auth.service.XoaDemIpService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;

/**
 * Xem IP đang đếm, tức sắp bị chặn (spec 0033), và xóa sớm bộ đếm của một IP (spec 0034).
 * Chỉ Quản trị viên.
 */
@Tag(name = "IP bị chặn")
@RestController
@RequestMapping("/api/v1/ip-counters")
public class DemIpController {

	private static final Map<KetQuaXoaDemIp, String> THONG_BAO_XOA = Map.of(KetQuaXoaDemIp.DA_XOA,
			"Đã xóa bộ đếm của IP", KetQuaXoaDemIp.DANG_CHAN, "IP này đang bị chặn, hãy gỡ ở tab Đang chặn",
			KetQuaXoaDemIp.KHONG_CON_DEM, "IP này không còn đang đếm");

	private final DemIpTraCuuService traCuu;

	private final XoaDemIpService xoaDem;

	public DemIpController(DemIpTraCuuService traCuu, XoaDemIpService xoaDem) {
		this.traCuu = traCuu;
		this.xoaDem = xoaDem;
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

	@Operation(operationId = "xoaDemIp", summary = "Xóa bộ đếm của một IP đang đếm",
			description = "Chỉ xóa dòng đang đếm của đúng loại đó, lượt kế tiếp đếm lại từ 1. Mọi trường hợp "
					+ "không lỗi đều trả 200 kèm ketQua: DA_XOA, DANG_CHAN (dùng gỡ chặn) hoặc KHONG_CON_DEM.")
	@ChoPhep({ QUAN_TRI_VIEN })
	@DeleteMapping("/{loai}")
	public ResponseEntity<ApiResponse<XoaDemIpResponse>> xoa(Authentication authentication,
			@Parameter(description = "Loại bộ đếm",
					schema = @Schema(implementation = LoaiChanIp.class)) @PathVariable String loai,
			@Parameter(description = "Khóa IP gốc, IPv6 viết đầy đủ kèm /64, ví dụ 2001:db8:1:2:0:0:0:0/64",
					schema = @Schema(type = "string", maxLength = 45)) @RequestParam(required = false) String khoaIp) {
		KetQuaXoaDemIp ketQua = this.xoaDem.xoa(NguoiQuanLy.tu(authentication), loai, khoaIp);
		return ApiResponse.ok(new XoaDemIpResponse(ketQua), THONG_BAO_XOA.get(ketQua));
	}

}
