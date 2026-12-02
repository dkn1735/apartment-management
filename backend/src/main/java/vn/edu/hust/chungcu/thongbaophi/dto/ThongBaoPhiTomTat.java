package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Một thông báo phí trong danh sách (spec 0024, AC-15). */
public record ThongBaoPhiTomTat(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "TBP00000001") String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A-0101") String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A") String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongTienPhaiThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate hanThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Bản nháp", "Đã phát hành", "Gửi thông báo thất bại" }) String trangThaiPhatHanh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				allowableValues = { "Chưa thanh toán", "Đã thanh toán một phần", "Đã thanh toán",
						"Nợ đọng" }) String trangThaiThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean coGhiChu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant tinhLuc){
}
