package vn.edu.hust.chungcu.thanhtoan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Nội dung biên nhận điện tử (spec 0028, AC-12). Thứ tự trường cố định vì mã kiểm tra là
 * HMAC trên đúng chuỗi JSON đã lưu; tiền là số nguyên, {@code ngayCap} là ISO 8601 UTC
 * cắt tới giây. Trường vắng vẫn ghi {@code null}.
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
@JsonPropertyOrder({ "maBienNhan", "maGiaoDich", "maThongBaoPhi", "kyTinhPhi", "maCanHo", "maToaNha", "maCuDan",
		"hoTenNguoiNop", "phuongThuc", "thamChieu", "soTien", "soTienDaThuSau", "duNoConLaiSau", "maKeToanXacNhan",
		"hoTenKeToanXacNhan", "ngayCap" })
public record NoiDungBienNhan(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maBienNhan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCuDan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenNguoiNop,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String phuongThuc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String thamChieu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soTienDaThuSau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long duNoConLaiSau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maKeToanXacNhan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenKeToanXacNhan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-12-02T03:04:05Z") String ngayCap) {
}
