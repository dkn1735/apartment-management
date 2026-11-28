package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Tóm tắt chỉ số một kỳ, luôn đủ hai loại (spec 0020, AC-6). */
public record TomTatKy(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-10") String kyGhiChiSo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11") String kyHienTai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean tamTinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<TomTatLoai> theoLoai) {
}
