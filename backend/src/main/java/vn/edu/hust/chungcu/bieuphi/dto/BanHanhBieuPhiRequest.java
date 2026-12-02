package vn.edu.hust.chungcu.bieuphi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Body của {@code POST /api/v1/service-tariffs} (spec 0023, AC-5, AC-6). Chỉ để sinh
 * OpenAPI: server đọc body thô để mọi body sai đều ra 400 {@code VALIDATION_FAILED}.
 */
public record BanHanhBieuPhiRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) KhoanBieuPhi khoan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2027-01") String thangHieuLuc,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true, minimum = "0", maximum = "10000000",
				description = "Bắt buộc với khoản kiểu đơn giá") Long donGia,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				description = "Bắt buộc với điện và nước, tối đa 10 bậc") List<Bac> bacGia,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true, maxLength = 500) String canCu) {

	/** Một bậc nhập; {@code denMuc} bỏ trống ở bậc cuối. */
	public record Bac(
			@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true, minimum = "1",
					maximum = "100000") Integer denMuc,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "10000000") Long donGia) {
	}

}
