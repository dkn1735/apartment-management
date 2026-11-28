package vn.edu.hust.chungcu.chiso.service;

import java.util.List;

/** Tham số thô của {@code GET /api/v1/meter-readings}, mọi trường có thể {@code null}. */
public record BoLocHangDoiYeuCau(List<String> trangThaiGhi, String maToaNha, String loaiDongHo, String kyGhiChiSo,
		String conLoi, String q, String page, String size, String sort) {
}
