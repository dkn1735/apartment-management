package vn.edu.hust.chungcu.hotro.controller;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KY_THUAT;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.phanquyen.ChoPhep;
import vn.edu.hust.chungcu.auth.service.PhamViTruyCapService;
import vn.edu.hust.chungcu.common.api.ApiResponse;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.common.tep.NoiDungTep;
import vn.edu.hust.chungcu.common.tep.TepDaTaiLen;
import vn.edu.hust.chungcu.hotro.dto.TaiTepPhieuHoTroBody;
import vn.edu.hust.chungcu.hotro.service.TepPhieuHoTroService;
import vn.edu.hust.chungcu.hotro.service.TepPhieuHoTroService.TepXem;

/** Tải lên, bỏ và xem tệp đính kèm phiếu (spec 0039, API surface). */
@Tag(name = "Phiếu hỗ trợ")
@RestController
@RequestMapping("/api/v1/support-tickets")
public class TepPhieuHoTroController {

	private static final String PHAN_TEP = "tep";

	private final TepPhieuHoTroService tepService;

	private final PhamViTruyCapService phamViTruyCap;

	public TepPhieuHoTroController(TepPhieuHoTroService tepService, PhamViTruyCapService phamViTruyCap) {
		this.tepService = tepService;
		this.phamViTruyCap = phamViTruyCap;
	}

	@Operation(summary = "Tải tệp đính kèm lên (API-UC06-02)",
			description = "Ảnh JPEG, PNG, WebP hoặc video MP4, MOV tới 20MB. Trả maTep (TLT) để gửi trong "
					+ "maTepDinhKem của phiếu; tệp không gắn vào phiếu nào bị xóa sau 24 giờ. Mỗi cư dân có tối đa "
					+ "10 tệp chưa gắn; đủ thì 429 trước khi body được đọc.")
	@RequestBody(content = @Content(mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
			schema = @Schema(implementation = TaiTepPhieuHoTroBody.class)))
	@ChoPhep(CU_DAN)
	@PostMapping(path = "/upload-attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ApiResponse<TepDaTaiLen>> taiTepLen(MultipartHttpServletRequest request) throws IOException {
		PhamViTruyCap phamVi = this.phamViTruyCap.cuaNguoiDangGoi();
		// Kiểm giới hạn trước khi đọc phần tep: resolve-lazily nên body chưa ghi ra thư
		// mục tạm
		this.tepService.kiemConChoTai(phamVi);
		MultipartFile tep = request.getFile(PHAN_TEP);
		if (tep == null) {
			throw new ApiException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "Dữ liệu không hợp lệ",
					List.of(new FieldError(PHAN_TEP, "Vui lòng chọn tệp")));
		}
		try (InputStream noiDung = tep.getInputStream()) {
			return ApiResponse.created(this.tepService.taiLen(phamVi, tep.getOriginalFilename(), noiDung),
					"Tải tệp đính kèm thành công");
		}
	}

	@Operation(summary = "Bỏ tệp đính kèm chưa gửi",
			description = "Luôn trả 204 khi mã đúng dạng TLT, kể cả khi tệp không có, đã gắn hoặc của người khác "
					+ "(không xóa gì).")
	@ChoPhep(CU_DAN)
	@DeleteMapping("/upload-attachment/{maTep}")
	public ResponseEntity<Void> boTep(@PathVariable String maTep) {
		this.tepService.boTepChuaGan(this.phamViTruyCap.cuaNguoiDangGoi(), maTep);
		return ResponseEntity.noContent().build();
	}

	@Operation(summary = "Xem tệp đính kèm của phiếu",
			description = "Cư dân của căn, BQL và kỹ thuật của tòa. Không bọc ApiResponse, không hỗ trợ Range.")
	@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", content = {
			@Content(mediaType = MediaType.IMAGE_JPEG_VALUE, schema = @Schema(type = "string", format = "binary")),
			@Content(mediaType = MediaType.IMAGE_PNG_VALUE, schema = @Schema(type = "string", format = "binary")),
			@Content(mediaType = "image/webp", schema = @Schema(type = "string", format = "binary")),
			@Content(mediaType = "video/mp4", schema = @Schema(type = "string", format = "binary")),
			@Content(mediaType = "video/quicktime", schema = @Schema(type = "string", format = "binary")) })
	@ChoPhep({ CU_DAN, BAN_QUAN_LY, KY_THUAT })
	@GetMapping("/{maTicket}/attachments/{maTep}")
	public ResponseEntity<Resource> xemTep(@PathVariable String maTicket, @PathVariable String maTep) {
		TepXem xem = this.tepService.xem(this.phamViTruyCap.cuaNguoiDangGoi(), maTicket, maTep);
		NoiDungTep tep = xem.noiDung();
		String tenTep = "tep-" + xem.maTep() + "." + tep.duoi();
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
