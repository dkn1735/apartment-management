package vn.edu.hust.chungcu.auth.service;

import java.util.List;

/**
 * Một thư tóm tắt cảnh báo IP vừa được xếp (spec 0037); listener gửi sau commit.
 *
 * @param sapChan phần "sắp bị chặn", {@code null} khi không có IP nào
 * @param daChan phần "đã bị chặn", {@code null} khi không có IP nào
 * @param thu mỗi người nhận một thư, không in ra log
 */
public record TomTatCanhBaoIpDaXep(String maTomTat, PhanTomTatIp sapChan, PhanTomTatIp daChan, List<ThuTomTat> thu) {

	@Override
	public String toString() {
		return "TomTatCanhBaoIpDaXep[maTomTat=" + this.maTomTat + ", ***]";
	}

}
