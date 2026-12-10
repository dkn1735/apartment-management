package vn.edu.hust.chungcu.auth.service;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Khóa của bộ đếm đăng nhập theo IP (spec 0030, AC-9): IPv4 giữ nguyên, IPv6 gộp theo /64
 * (một mạng nhà có cả khối /64 địa chỉ, nên đếm từng địa chỉ là vô nghĩa). Không tra DNS.
 */
public final class KhoaIp {

	/** Khóa dùng khi không đọc được IP (không xảy ra với Tomcat). */
	static final String KHONG_RO = "0.0.0.0";

	private static final Pattern IPV4_DAY_DU = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

	private static final Logger log = LoggerFactory.getLogger(KhoaIp.class);

	private KhoaIp() {
	}

	public static String tu(String diaChi) {
		String khoa = khoaCua(phanTich(diaChi));
		if (khoa == null) {
			log.warn("Không đọc được IP người gọi, dùng khóa {}", KHONG_RO);
			return KHONG_RO;
		}
		return khoa;
	}

	/**
	 * Khóa IP của một chuỗi người dùng nhập khi tìm (spec 0032, AC-3): bỏ một đuôi
	 * {@code /64}, rồi chỉ coi là IP khi chuỗi có dấu {@code :} hoặc đúng dạng bốn nhóm
	 * số (nên {@code 203} chỉ là chuỗi con). Không đọc được thì rỗng, không log.
	 */
	public static Optional<String> neuLaIp(String chuoi) {
		if (chuoi == null) {
			return Optional.empty();
		}
		String goc = chuoi.strip();
		if (goc.endsWith("/64")) {
			goc = goc.substring(0, goc.length() - 3);
		}
		if (!goc.contains(":") && !IPV4_DAY_DU.matcher(goc).matches()) {
			return Optional.empty();
		}
		return Optional.ofNullable(khoaCua(phanTich(goc)));
	}

	/**
	 * Dạng hiển thị của khóa (spec 0035, AC-7), cùng kết quả với {@code hienThiKhoaIp}
	 * của frontend: IPv4 giữ nguyên; khóa {@code /64} rút gọn theo RFC 5952, thay dãy
	 * nhóm {@code 0} liên tiếp dài nhất (ít nhất 2, bằng nhau thì lấy dãy đầu) bằng
	 * {@code ::}.
	 */
	static String hienThi(String khoa) {
		if (!khoa.endsWith("/64")) {
			return khoa;
		}
		String[] nhom = khoa.substring(0, khoa.length() - 3).split(":");
		if (nhom.length != 8) {
			return khoa;
		}
		int batDau = -1;
		int doDai = 0;
		for (int i = 0; i < nhom.length;) {
			if (!nhom[i].equals("0")) {
				i++;
				continue;
			}
			int j = i;
			while (j < nhom.length && nhom[j].equals("0")) {
				j++;
			}
			if (j - i > doDai) {
				batDau = i;
				doDai = j - i;
			}
			i = j;
		}
		if (doDai < 2) {
			return khoa;
		}
		return String.join(":", Arrays.copyOfRange(nhom, 0, batDau)) + "::"
				+ String.join(":", Arrays.copyOfRange(nhom, batDau + doDai, nhom.length)) + "/64";
	}

	private static String khoaCua(InetAddress ip) {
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
		return null;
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
