package vn.edu.hust.chungcu.thanhtoan.cong;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Ký và kiểm chữ ký theo VNPAY 2.1.0 (spec 0028, AC-5, AC-7), như mẫu Java của VNPAY: sắp
 * tham số theo tên, bỏ giá trị rỗng, mã hóa giá trị bằng {@code URLEncoder} US-ASCII
 * (khoảng trắng thành {@code +}), nối {@code ten=giaTri} bằng {@code &}, rồi HMAC SHA512
 * hex. IPN nhận tham số đã giải mã nên được mã hóa lại trước khi ký.
 */
public final class KyVnpay {

	public static final String CHU_KY = "vnp_SecureHash";

	public static final String LOAI_CHU_KY = "vnp_SecureHashType";

	private static final Set<String> KHONG_KY = Set.of(CHU_KY, LOAI_CHU_KY);

	private KyVnpay() {
	}

	/** Chuỗi được ký, cũng là query string (tên {@code vnp_*} không cần mã hóa). */
	public static String chuoiKy(Map<String, String> thamSo) {
		return new TreeMap<>(thamSo).entrySet()
			.stream()
			.filter(e -> !KHONG_KY.contains(e.getKey()) && e.getValue() != null && !e.getValue().isEmpty())
			.map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII))
			.collect(Collectors.joining("&"));
	}

	public static String ky(Map<String, String> thamSo, byte[] khoa) {
		return hmacSha512(khoa, chuoiKy(thamSo));
	}

	/** Query string đầy đủ kèm {@code vnp_SecureHash}. */
	public static String query(Map<String, String> thamSo, byte[] khoa) {
		String chuoi = chuoiKy(thamSo);
		return chuoi + "&" + CHU_KY + "=" + hmacSha512(khoa, chuoi);
	}

	/** So chữ ký bằng so sánh thời gian hằng; thiếu chữ ký thì sai. */
	public static boolean kiem(Map<String, String> thamSo, byte[] khoa) {
		String nhan = thamSo.get(CHU_KY);
		if (nhan == null || nhan.isEmpty()) {
			return false;
		}
		byte[] tinh = ky(thamSo, khoa).getBytes(StandardCharsets.US_ASCII);
		return MessageDigest.isEqual(tinh, nhan.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
	}

	static String hmacSha512(byte[] khoa, String du) {
		try {
			Mac mac = Mac.getInstance("HmacSHA512");
			mac.init(new SecretKeySpec(khoa, "HmacSHA512"));
			return HexFormat.of().formatHex(mac.doFinal(du.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Không tính được HMAC SHA512", ex);
		}
	}

}
