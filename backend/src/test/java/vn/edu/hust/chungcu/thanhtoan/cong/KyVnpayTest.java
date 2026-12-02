package vn.edu.hust.chungcu.thanhtoan.cong;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Ký và kiểm chữ ký theo mẫu Java của VNPAY 2.1.0 (spec 0028, AC-5, AC-7). */
class KyVnpayTest {

	private static final byte[] KHOA = "khoa-thu-nghiem".getBytes(StandardCharsets.UTF_8);

	@Test
	void chuoiKySapTheoTenMaHoaGiaTriBoRongVaBoChuKy() {
		Map<String, String> p = new HashMap<>();
		p.put("vnp_TxnRef", "TT00000001");
		p.put("vnp_Amount", "60400000");
		p.put("vnp_OrderInfo", "Thanh toan phi TBP00000001 ky 2031-01");
		p.put("vnp_ReturnUrl", "http://localhost:3000/phi-cua-toi/ket-qua-thanh-toan");
		p.put("vnp_BankCode", "");
		p.put("vnp_SecureHash", "abc");
		p.put("vnp_SecureHashType", "HmacSHA512");
		assertThat(KyVnpay.chuoiKy(p))
			.isEqualTo("vnp_Amount=60400000" + "&vnp_OrderInfo=Thanh+toan+phi+TBP00000001+ky+2031-01"
					+ "&vnp_ReturnUrl=http%3A%2F%2Flocalhost%3A3000%2Fphi-cua-toi%2Fket-qua-thanh-toan"
					+ "&vnp_TxnRef=TT00000001");
	}

	@Test
	void chuKyLaHmacSha512HexTrenChuoiKy() {
		Map<String, String> p = Map.of("vnp_Amount", "100", "vnp_TxnRef", "TT00000001");
		// Giá trị tính độc lập: echo -n 'vnp_Amount=100&vnp_TxnRef=TT00000001' | openssl
		// dgst -sha512 -hmac khoa-thu-nghiem
		assertThat(KyVnpay.ky(p, KHOA)).isEqualTo("135ed03d7d793383873f3166e69ecadfdf8839b70ada087ce357661c0cf18c90"
				+ "25f0767df241a02042d0334f14f31f7c5ac38bed74721d40c8b98f3582750d1f");
	}

	@Test
	void ipnDaGiaiMaKiemDungKhiThamSoGiuNguyenVaSaiKhiSuaMotThamSo() {
		Map<String, String> p = new LinkedHashMap<>();
		p.put("vnp_TxnRef", "TT00000001");
		p.put("vnp_OrderInfo", "Thanh toan phi");
		p.put("vnp_Amount", "100");
		p.put("vnp_SecureHash", KyVnpay.ky(p, KHOA).toUpperCase());
		assertThat(KyVnpay.kiem(p, KHOA)).isTrue();
		p.put("vnp_Amount", "200");
		assertThat(KyVnpay.kiem(p, KHOA)).isFalse();
		p.remove("vnp_SecureHash");
		assertThat(KyVnpay.kiem(p, KHOA)).isFalse();
	}

	@Test
	void urlVnpayMangDuThamSoVaChuKyKiemLaiDuoc() {
		VnpayCong cong = new VnpayCong(new ThanhToanCongProperties.Vnpay("DEMOTMN1", "khoa-thu-nghiem",
				"https://sandbox.vnpayment.vn/paymentv2/vpcpay.html"), "http://localhost:3000");
		String url = cong.dungUrl(new YeuCauCong("TT00000007", "TBP00000001", "2031-01", BigDecimal.valueOf(604000),
				Instant.parse("2026-11-16T01:00:00Z"), Instant.parse("2026-11-16T01:15:00Z")), "10.0.0.5");
		Map<String, String> p = new HashMap<>();
		for (String cap : URI.create(url).getRawQuery().split("&")) {
			String[] kv = cap.split("=", 2);
			p.put(kv[0], java.net.URLDecoder.decode(kv[1], StandardCharsets.US_ASCII));
		}
		assertThat(p).containsEntry("vnp_Version", "2.1.0")
			.containsEntry("vnp_Command", "pay")
			.containsEntry("vnp_TmnCode", "DEMOTMN1")
			.containsEntry("vnp_Amount", "60400000")
			.containsEntry("vnp_CurrCode", "VND")
			.containsEntry("vnp_TxnRef", "TT00000007")
			.containsEntry("vnp_OrderInfo", "Thanh toan phi TBP00000001 ky 2031-01")
			.containsEntry("vnp_OrderType", "other")
			.containsEntry("vnp_Locale", "vn")
			.containsEntry("vnp_ReturnUrl", "http://localhost:3000/phi-cua-toi/ket-qua-thanh-toan")
			.containsEntry("vnp_IpAddr", "10.0.0.5")
			.containsEntry("vnp_CreateDate", "20261116080000")
			.containsEntry("vnp_ExpireDate", "20261116081500");
		assertThat(cong.kiemChuKy(p)).isTrue();
	}

}
