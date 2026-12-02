package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Body chạy đối soát; mọi trường tùy chọn (spec 0027, AC-6). */
public record ChayDoiSoatRequest(
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String soPhieu) {
}
