package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Một cảnh báo vừa được ghi (spec 0035); listener gửi email sau commit.
 *
 * @param hetDemLuc lúc bộ đếm tự về 0 nếu IP không thử thêm
 * @param nguoiNhan email của các Quản trị viên, mỗi người một thư; không in ra log
 */
public record CanhBaoIpDaXep(LoaiChanIp loai, String khoaIp, int soLan, int nguong, Instant hetDemLuc,
		List<String> nguoiNhan) {

	@Override
	public String toString() {
		return "CanhBaoIpDaXep[loai=" + this.loai + ", khoaIp=" + this.khoaIp + ", ***]";
	}

}
