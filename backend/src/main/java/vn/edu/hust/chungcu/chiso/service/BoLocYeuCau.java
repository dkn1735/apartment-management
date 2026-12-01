package vn.edu.hust.chungcu.chiso.service;

import java.util.List;

/** Tham số thô của {@code GET /api/v1/meters}, mọi trường có thể {@code null}. */
public record BoLocYeuCau(String maToaNha, String loaiDongHo, String noiLap, List<String> trangThaiDongHo,
		List<String> tinhTrangKy, String q, String page, String size, String sort) {
}
