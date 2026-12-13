package vn.edu.hust.chungcu.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Một cảnh báo "đã bị chặn" vừa được ghi (spec 0036); listener gửi email sau commit.
 *
 * @param nguoiNhan email của các Quản trị viên, mỗi người một thư; không in ra log
 */
public record CanhBaoIpDaChan(LoaiChanIp loai, String khoaIp, int nguong, Duration thoiGian, Instant chanDen,
		List<String> nguoiNhan) {

	@Override
	public String toString() {
		return "CanhBaoIpDaChan[loai=" + this.loai + ", khoaIp=" + this.khoaIp + ", ***]";
	}

}
