package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/** Phí cần trả của cư dân (spec 0028, AC-1). */
public record PhiCanTra(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongDuNo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ThongBaoCanTra> thongBao) {
}
