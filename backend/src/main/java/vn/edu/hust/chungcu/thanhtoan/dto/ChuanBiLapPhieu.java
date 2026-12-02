package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Dữ liệu để dựng form lập phiếu thu (spec 0027, AC-15). */
public record ChuanBiLapPhieu(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<NguoiNop> nguoiNop,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ThongBaoCanThu> thongBao) {
}
