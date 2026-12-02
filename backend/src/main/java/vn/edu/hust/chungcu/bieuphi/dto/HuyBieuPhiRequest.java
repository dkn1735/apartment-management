package vn.edu.hust.chungcu.bieuphi.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Body của {@code POST /api/v1/service-tariffs/{tariffId}/cancel} (chỉ để sinh OpenAPI).
 */
public record HuyBieuPhiRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 500) String lyDo) {
}
