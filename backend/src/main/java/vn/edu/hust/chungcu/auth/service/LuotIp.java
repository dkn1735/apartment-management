package vn.edu.hust.chungcu.auth.service;

import java.time.Duration;
import java.time.Instant;
import vn.edu.hust.chungcu.auth.repository.KetQuaGiuLuot;

/**
 * Kết quả giữ lượt theo IP (spec 0030, 0031).
 *
 * @param lanSaiCu mốc lượt cuối trước lượt này, để hoàn lượt trả lại đúng mốc (spec 0030,
 * AC-3)
 * @param soLanMoi bộ đếm sau lượt này; 0 khi đang chặn hoặc khi lượt này đặt chặn
 * @param chuaCanhBao đợt đếm này chưa cảnh báo (spec 0035)
 */
public record LuotIp(LuotThu luot, Instant lanSaiCu, int soLanMoi, boolean chuaCanhBao) {

	public LuotIp(LuotThu luot, Instant lanSaiCu) {
		this(luot, lanSaiCu, 0, false);
	}

	static LuotIp tu(KetQuaGiuLuot ketQua, Instant now, Duration thoiGian) {
		return new LuotIp(LuotThu.tu(ketQua, now, thoiGian), ketQua.lanSaiCu(),
				(ketQua.demMoi() != null) ? ketQua.demMoi() : 0, Boolean.TRUE.equals(ketQua.chuaCanhBao()));
	}

}
