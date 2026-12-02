package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Kết quả một lần phát hành hàng loạt (spec 0026, AC-1). */
public record KetQuaPhatHanhResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-10") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				description = "Hạn ghi đè, null khi không gửi hạn mới") LocalDate hanThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				description = "Null khi không phát hành thông báo nào") Instant phatHanhLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soPhatHanh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soKhongNguoiNhan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soThuChoGui,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Tổng các thông báo vừa phát hành, đồng") BigDecimal tongTienPhaiThu) {
}
