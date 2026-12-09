package vn.edu.hust.chungcu.auth.service;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Khóa của bộ đếm đăng nhập theo IP (spec 0030, AC-9): IPv4 giữ nguyên, IPv6 gộp theo /64
 * (một mạng nhà có cả khối /64 địa chỉ, nên đếm từng địa chỉ là vô nghĩa). Không tra DNS.
 */
public final class KhoaIp {

	/** Khóa dùng khi không đọc được IP (không xảy ra với Tomcat). */
	static final String KHONG_RO = "0.0.0.0";

	private static final Logger log = LoggerFactory.getLogger(KhoaIp.class);

	private KhoaIp() {
	}

	public static String tu(String diaChi) {
		InetAddress ip = phanTich(diaChi);
		if (ip instanceof Inet4Address) {
			return ip.getHostAddress();
		}
		if (ip instanceof Inet6Address) {
			byte[] bytes = ip.getAddress();
			byte[] tienTo = new byte[16];
			System.arraycopy(bytes, 0, tienTo, 0, 8);
			try {
				return InetAddress.getByAddress(tienTo).getHostAddress() + "/64";
			}
			catch (java.net.UnknownHostException ex) {
				throw new IllegalStateException(ex);
			}
		}
		log.warn("Không đọc được IP người gọi, dùng khóa {}", KHONG_RO);
		return KHONG_RO;
	}

	private static InetAddress phanTich(String diaChi) {
		if (diaChi == null || diaChi.isBlank()) {
			return null;
		}
		String chuoi = diaChi.strip();
		int zone = chuoi.indexOf('%');
		if (zone >= 0) {
			chuoi = chuoi.substring(0, zone);
		}
		try {
			return InetAddress.ofLiteral(chuoi);
		}
		catch (IllegalArgumentException ex) {
			return null;
		}
	}

}
