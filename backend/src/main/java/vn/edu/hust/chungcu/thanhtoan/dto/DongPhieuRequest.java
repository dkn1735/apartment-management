package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Một dòng của body lập phiếu (spec 0027, AC-1). */
public record DongPhieuRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soTien) {
}
