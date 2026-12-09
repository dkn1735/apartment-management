package vn.edu.hust.chungcu.auth.service;

import java.time.Duration;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Ngưỡng, cửa sổ đếm và luật "sắp bị chặn" theo từng loại, một nguồn cho danh sách đang
 * chặn (spec 0032) và đang đếm (spec 0033).
 */
final class GioiHanTheoLoai {

	private GioiHanTheoLoai() {
	}

	static int nguong(LoaiChanIp loai) {
		return (loai == LoaiChanIp.DANG_NHAP) ? GioiHanIpDangNhap.SO_LAN_SAI_TOI_DA
				: GioiHanIpQuenMatKhau.SO_YEU_CAU_TOI_DA;
	}

	static Duration thoiGian(LoaiChanIp loai) {
		return (loai == LoaiChanIp.DANG_NHAP) ? GioiHanIpDangNhap.THOI_GIAN_CHAN : GioiHanIpQuenMatKhau.THOI_GIAN_CHAN;
	}

	/** Từ 75% ngưỡng (spec 0033, AC-3), so bằng số nguyên. */
	static boolean sapBiChan(int soLan, int nguong) {
		return (long) soLan * 4 >= (long) nguong * 3;
	}

}
