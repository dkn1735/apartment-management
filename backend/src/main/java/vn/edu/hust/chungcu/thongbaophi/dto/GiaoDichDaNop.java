package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Một lần nộp tiền của thông báo phí (spec 0025, AC-8). Cư dân chỉ thấy giao dịch
 * {@code 'Thành công'} và {@code 'Đang xác minh'}, và ba trường cuối là {@code null}.
 */
public record GiaoDichDaNop(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "GD00000001") String maGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant thoiGianGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
				"Trực tuyến (Cổng thanh toán)", "Tiền mặt", "Chuyển khoản" }) String phuongThucThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				allowableValues = { "Đang xác minh", "Thành công", "Thất bại", "Đã hủy" }) String trangThaiGiaoDich,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				allowableValues = { "Chờ đối soát", "Khớp", "Chênh lệch",
						"Không tìm thấy hóa đơn" }) String ketQuaDoiSoat,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maCuDan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenNguoiNop,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true,
				example = "PT00000001") String soPhieu){
}
