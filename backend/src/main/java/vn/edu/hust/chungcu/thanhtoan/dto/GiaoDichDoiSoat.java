package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/** Một giao dịch trong bảng đối soát (spec 0027, AC-13). */
public record GiaoDichDoiSoat(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String soPhieu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String thamChieu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String phuongThuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant thoiGianGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThaiGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String ketQuaDoiSoat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Instant phanLoaiLuc,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) BigDecimal duNoHienTai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCuDan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenNguoiNop,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maKeToanThu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenKeToanThu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maKeToanDoiSoat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenKeToanDoiSoat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Instant thoiGianDoiSoat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String ghiChuDoiSoat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String lyDoHuy,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenKeToanHuy,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Instant huyLuc) {
}
