package vn.edu.hust.chungcu.auth.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.QUAN_TRI_VIEN;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.dto.ChanIpResponse;
import vn.edu.hust.chungcu.auth.dto.GoChanIpResponse;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.ChanIpTraCuuService;
import vn.edu.hust.chungcu.auth.service.GoChanIpService;
import vn.edu.hust.chungcu.auth.service.NguoiQuanLy;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.api.PageResponse;

/**
 * Xem và gỡ sớm IP đang bị chặn đăng nhập hoặc quên mật khẩu (spec 0032). Chỉ Quản trị
 * viên.
 */
@Tag(name = "IP bị chặn")
@RestController
@RequestMapping("/api/v1/ip-blocks")
public class ChanIpController {

	private final ChanIpTraCuuService traCuu;

	private final GoChanIpService go;

	public ChanIpController(ChanIpTraCuuService traCuu, GoChanIpService go) {
		this.traCuu = traCuu;
		this.go = go;
	}

	@Operation(operationId = "danhSachChanIp", summary = "Danh sách IP đang bị chặn",
			description = "Gộp chặn đăng nhập (spec 0030) và chặn quên mật khẩu (spec 0031), chỉ dòng đang chặn. "
					+ "Mặc định hết chặn muộn nhất trước. q là IP (đọc được thì so khớp đúng khóa) hoặc chuỗi con.")
	@ChoPhep({ QUAN_TRI_VIEN })
	@GetMapping
	public ResponseEntity<ApiResponse<PageResponse<ChanIpResponse>>> danhSach(
			@Parameter(description = "Trang, bắt đầu từ 1",
					schema = @Schema(type = "integer", minimum = "1", defaultValue = "1")) @RequestParam(
							required = false) String page,
			@Parameter(description = "Số dòng mỗi trang, tối đa 100",
					schema = @Schema(type = "integer", minimum = "1", maximum = "100",
							defaultValue = "20")) @RequestParam(required = false) String size,
			@Parameter(description = "chanDen, cộng ,asc hoặc ,desc",
					schema = @Schema(type = "string",
							defaultValue = ChanIpTraCuuService.SAP_XEP_MAC_DINH)) @RequestParam(
									required = false) String sort,
			@Parameter(description = "Lọc một loại chặn",
					schema = @Schema(implementation = LoaiChanIp.class)) @RequestParam(required = false) String loai,
			@Parameter(description = "Tìm theo IP, tối đa 100 ký tự",
					schema = @Schema(type = "string", maxLength = 100)) @RequestParam(required = false) String q) {
		return TaiKhoanController
			.khongLuu(ApiResponse.ok(this.traCuu.danhSach(page, size, sort, loai, q), "Tra cứu IP bị chặn thành công"));
	}

	@Operation(operationId = "goChanIp", summary = "Gỡ sớm một IP bị chặn",
			description = "Xóa dòng đang chặn của đúng loại đó. Trả 200 cả khi IP không còn bị chặn (daGo là false).")
	@ChoPhep({ QUAN_TRI_VIEN })
	@DeleteMapping("/{loai}")
	public ResponseEntity<ApiResponse<GoChanIpResponse>> goChan(Authentication authentication,
			@Parameter(description = "Loại chặn",
					schema = @Schema(implementation = LoaiChanIp.class)) @PathVariable String loai,
			@Parameter(description = "Khóa IP gốc, IPv6 viết đầy đủ kèm /64, ví dụ 2001:db8:1:2:0:0:0:0/64",
					schema = @Schema(type = "string", maxLength = 45)) @RequestParam(required = false) String khoaIp) {
		GoChanIpResponse ketQua = this.go.go(NguoiQuanLy.tu(authentication), loai, khoaIp);
		return ApiResponse.ok(ketQua, ketQua.daGo() ? "Gỡ chặn IP thành công" : "IP này không còn bị chặn");
	}

}
