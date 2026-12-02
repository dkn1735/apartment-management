package vn.edu.hust.chungcu.thanhtoan.cong;

import java.math.BigDecimal;
import java.time.Instant;

/** Dữ liệu một yêu cầu cần để dựng URL cổng (spec 0028, AC-5). */
public record YeuCauCong(String maYeuCau, String maThongBaoPhi, String kyTinhPhi, BigDecimal soTien, Instant taoLuc,
		Instant hetHanLuc) {
}
