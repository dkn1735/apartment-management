package vn.edu.hust.chungcu.hotro.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** Một dòng của danh sách phiếu của căn (spec 0038, AC-6). */
public record TomTatPhieuHoTro(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maTicket,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String phanLoaiSuCo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tieuDe,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String mucDoUuTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant thoiGianGui,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				description = "Họ tên người gửi; null với dữ liệu cũ không có người gửi") String nguoiGui) {
}
