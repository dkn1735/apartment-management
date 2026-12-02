package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

/** Body lập phiếu thu tiền mặt (spec 0027, AC-1). */
public record LapPhieuRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID khoaYeuCau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCuDan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DongPhieuRequest> dong) {
}
