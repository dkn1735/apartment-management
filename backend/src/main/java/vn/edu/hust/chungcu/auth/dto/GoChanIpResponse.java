package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Kết quả gỡ chặn IP; {@code daGo} false khi IP không còn bị chặn (spec 0032, AC-5). */
public record GoChanIpResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean daGo) {
}
