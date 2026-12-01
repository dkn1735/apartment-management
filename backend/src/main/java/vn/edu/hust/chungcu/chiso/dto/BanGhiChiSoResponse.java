package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/** Một bản ghi chỉ số (spec 0018, AC-6). */
public record BanGhiChiSoResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "BG00000001") String maBanGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "DH00000001") String maDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11") String kyGhiChiSo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal chiSoKyTruoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal chiSoHienTai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal luongTieuThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Đã ghi nhận", "Chờ xác minh ngoại lệ", "Chưa ghi nhận/Đồng hồ lỗi" }) String trangThaiGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean tangBatThuong,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String ghiChu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String lyDoChinhSua,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String hoTenNguoiGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant thoiGianGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String hoTenNguoiSua,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) Instant suaLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
				allowableValues = { "Đồng hồ hỏng", "Đứt niêm phong", "Không tiếp cận được" }) String loaiSuCo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
				allowableValues = { "Đã duyệt", "Từ chối" }) String ketQuaXacMinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
				allowableValues = { "Chấp nhận số đọc", "Quay vòng số", "Thay đồng hồ",
						"Điều chỉnh" }) String loaiNgoaiLe,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal giaTriQuayVong,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal chiSoCuoiCu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal chiSoDauMoi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String ghiChuXacMinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String hoTenNguoiXacMinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) Instant xacMinhLuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true, example = "TLT00000001") String maTepAnh){
}
