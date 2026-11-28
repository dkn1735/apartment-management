package vn.edu.hust.chungcu.chiso.service;

import java.util.List;

/** Tham số thô của danh sách tổng hợp (spec 0020, AC-5). */
public record BoLocTongHopYeuCau(String kyGhiChiSo, String maToaNha, String loaiDongHo, List<String> tinhTrang,
		String coTheTinhLai, String q, String page, String size, String sort) {
}
