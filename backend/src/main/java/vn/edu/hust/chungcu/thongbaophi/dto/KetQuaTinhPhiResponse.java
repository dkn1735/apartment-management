package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Kết quả một lần chạy tính phí (spec 0024, AC-1). */
public record KetQuaTinhPhiResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate hanThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant tinhLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soTao,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soCapNhat,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soXoa,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soBoQua,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soCoGhiChu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Tổng các bản nháp vừa tạo hoặc cập nhật, đồng") BigDecimal tongTienPhaiThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<CanBoQua> canBoQua) {
}
