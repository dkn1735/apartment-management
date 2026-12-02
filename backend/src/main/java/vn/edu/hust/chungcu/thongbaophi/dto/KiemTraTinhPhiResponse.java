package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;

/** Kết quả kiểm tra đủ dữ liệu trước khi tính phí (spec 0024, AC-14). */
public record KiemTraTinhPhiResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soCanCanLap,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soCanDuocTinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soCoGhiChu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soBanNhap,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soDaPhatHanh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<KhoanBieuPhi> khoanThieuGia,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<CanBoQua> canBoQua) {
}
