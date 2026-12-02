package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Body hủy giao dịch (spec 0027, AC-12). */
public record HuyGiaoDichRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String lyDo) {
}
