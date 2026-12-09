package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Chỉ trả kết quả; số lần và mốc lượt cuối nằm ở nhật ký và log (spec 0034, AC-9). */
public record XoaDemIpResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) KetQuaXoaDemIp ketQua) {
}
