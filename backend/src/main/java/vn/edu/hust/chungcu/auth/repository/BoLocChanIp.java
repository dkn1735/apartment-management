package vn.edu.hust.chungcu.auth.repository;

import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Bộ lọc dùng chung cho danh sách IP đang chặn (spec 0032) và đang đếm (spec 0033).
 *
 * @param loai lọc một loại, null là cả hai
 * @param khoaChinhXac so khớp đúng {@code khoa_ip} khi {@code q} là một IP
 * @param mau mẫu {@code ILIKE} đã thoát, dùng khi {@code q} không đọc được thành IP
 */
public record BoLocChanIp(LoaiChanIp loai, String khoaChinhXac, String mau) {

	/** Mẫu {@code %q%} đã thoát cho tìm chuỗi con. */
	public static String mauChuoiCon(String q) {
		return "%" + MauTimKiem.thoat(q) + "%";
	}

}
