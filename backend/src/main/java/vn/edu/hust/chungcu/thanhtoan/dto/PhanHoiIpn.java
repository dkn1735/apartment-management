package vn.edu.hust.chungcu.thanhtoan.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Phản hồi IPN theo định dạng VNPAY (spec 0028, AC-6). Ngoại lệ có chủ đích của quy ước
 * response: không bọc {@code ApiResponse}, vì VNPAY chỉ hiểu đúng hai khóa này và sẽ gửi
 * lại mãi nếu nhận dạng khác.
 */
@JsonPropertyOrder({ "RspCode", "Message" })
public record PhanHoiIpn(
		@JsonProperty("RspCode") @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "00") String rspCode,
		@JsonProperty("Message") @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				example = "Confirm Success") String message) {

	public static final PhanHoiIpn THANH_CONG = new PhanHoiIpn("00", "Confirm Success");

	public static final PhanHoiIpn KHONG_THAY = new PhanHoiIpn("01", "Order not found");

	public static final PhanHoiIpn DA_XAC_NHAN = new PhanHoiIpn("02", "Order already confirmed");

	public static final PhanHoiIpn SAI_SO_TIEN = new PhanHoiIpn("04", "Invalid amount");

	public static final PhanHoiIpn SAI_CHU_KY = new PhanHoiIpn("97", "Invalid Checksum");

	public static final PhanHoiIpn LOI_KHAC = new PhanHoiIpn("99", "Unknown error");

}
