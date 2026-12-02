package vn.edu.hust.chungcu.thanhtoan.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Body của cổng giả lập (spec 0028, AC-10). */
public record GiaLapRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String ketQua) {
}
