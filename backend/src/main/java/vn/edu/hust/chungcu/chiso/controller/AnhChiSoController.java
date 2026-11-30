package vn.edu.hust.chungcu.chiso.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KY_THUAT;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.chiso.service.AnhBanGhiService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.tep.NoiDungTep;
import vn.edu.hust.chungcu.common.tep.TepDaTaiLen;

/** Ảnh minh chứng chỉ số (spec 0021, API surface). */
@Tag(name = "Chỉ số điện nước")
@RestController
@RequestMapping("/api/v1/meter-readings")
public class AnhChiSoController {

	private final AnhBanGhiService anhService;

	private final PhamViTruyCapService phamViTruyCap;

	public AnhChiSoController(AnhBanGhiService anhService, PhamViTruyCapService phamViTruyCap) {
		this.anhService = anhService;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Tải ảnh đồng hồ lên",
			description = "JPEG, PNG hoặc WebP tới 10MB. Trả maTep để gửi trong maTepAnh; "
					+ "tệp không gắn vào bản ghi nào bị xóa sau 24 giờ.")
	@ChoPhep({ KY_THUAT, BAN_QUAN_LY })
	@PostMapping(path = "/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ApiResponse<TepDaTaiLen>> taiLen(@RequestPart("tep") MultipartFile tep) throws IOException {
		try (InputStream noiDung = tep.getInputStream()) {
			return ApiResponse.created(
					this.anhService.taiLen(this.phamViTruyCap.cuaNguoiDangGoi(), tep.getOriginalFilename(), noiDung),
					"Tải ảnh lên thành công");
		}
	}

	@Operation(summary = "Xem ảnh đồng hồ của bản ghi",
			description = "Chỉ ảnh đang gắn, chỉ tòa trong phạm vi. Không bọc ApiResponse.")
	@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", content = {
			@Content(mediaType = MediaType.IMAGE_JPEG_VALUE, schema = @Schema(type = "string", format = "binary")),
			@Content(mediaType = MediaType.IMAGE_PNG_VALUE, schema = @Schema(type = "string", format = "binary")),
			@Content(mediaType = "image/webp", schema = @Schema(type = "string", format = "binary")) })
	@ChoPhep({ KY_THUAT, BAN_QUAN_LY })
	@GetMapping("/{readingId}/photo")
	public ResponseEntity<Resource> xem(@PathVariable String readingId) {
		AnhBanGhiService.AnhBanGhi anh = this.anhService.xem(this.phamViTruyCap.cuaNguoiDangGoi(), readingId);
		NoiDungTep tep = anh.tep();
		String tenTep = "anh-" + anh.maBanGhi() + "." + tep.duoi();
		return ResponseEntity.ok()
			.contentType(MediaType.parseMediaType(tep.loaiNoiDung()))
			.contentLength(tep.dungLuongByte())
			.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(tenTep).build().toString())
			.header(HttpHeaders.CACHE_CONTROL, "private, no-store")
			.header("X-Content-Type-Options", "nosniff")
			.header("Content-Security-Policy", "default-src 'none'; sandbox")
			.body(tep.noiDung());
	}

}
