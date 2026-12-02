package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Một căn bị bỏ qua khi tính phí (spec 0024, AC-1). */
public record CanBoQua(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A-0101") String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A") String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LyDoBoQua lyDo) {
}
