package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Body tạo yêu cầu thanh toán cổng (spec 0028, AC-2). */
public record TaoYeuCauRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maThongBaoPhi) {
}
