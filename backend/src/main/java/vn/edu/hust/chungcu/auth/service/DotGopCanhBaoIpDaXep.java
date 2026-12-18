package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import java.util.List;
import vn.edu.hust.chungcu.auth.repository.IpTrongDot;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;

/**
 * Một thư gộp cảnh báo IP vừa được xếp khi đóng đợt (spec 0041); listener gửi sau commit.
 *
 * @param ip mọi thành viên theo thứ tự vào đợt; thư tự cắt còn 20 dòng
 * @param nguoiNhan email của các Quản trị viên, mỗi người một thư; không in ra log
 */
public record DotGopCanhBaoIpDaXep(String maDot, MucCanhBaoIp muc, Instant moLuc, Instant hetLuc, List<IpTrongDot> ip,
		List<String> nguoiNhan) {

	@Override
	public String toString() {
		return "DotGopCanhBaoIpDaXep[maDot=" + this.maDot + ", muc=" + this.muc + ", ***]";
	}

}
