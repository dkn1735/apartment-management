package vn.edu.hust.chungcu.thanhtoan.cong;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * Cổng VNPAY 2.1.0 (spec 0028, AC-5). Ngày giờ theo GMT+7 như VNPAY đòi, không theo
 * {@code app.timezone}.
 */
public class VnpayCong implements CongThanhToan {

	static final ZoneId GIO_VNPAY = ZoneId.of("Asia/Ho_Chi_Minh");

	static final DateTimeFormatter NGAY = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(GIO_VNPAY);

	private final String tmnCode;

	private final byte[] khoa;

	private final String payUrl;

	private final String returnUrl;

	public VnpayCong(ThanhToanCongProperties.Vnpay vnpay, String publicUrl) {
		this.tmnCode = vnpay.tmnCode().strip();
		this.khoa = vnpay.hashSecret().strip().getBytes(StandardCharsets.UTF_8);
		this.payUrl = vnpay.payUrl().strip();
		this.returnUrl = publicUrl + "/phi-cua-toi/ket-qua-thanh-toan";
	}

	@Override
	public String dungUrl(YeuCauCong yc, String ipKhach) {
		Map<String, String> p = new HashMap<>();
		p.put("vnp_Version", "2.1.0");
		p.put("vnp_Command", "pay");
		p.put("vnp_TmnCode", this.tmnCode);
		p.put("vnp_Amount", yc.soTien().toBigIntegerExact().multiply(java.math.BigInteger.valueOf(100)).toString());
		p.put("vnp_CurrCode", "VND");
		p.put("vnp_TxnRef", yc.maYeuCau());
		p.put("vnp_OrderInfo", "Thanh toan phi " + yc.maThongBaoPhi() + " ky " + yc.kyTinhPhi());
		p.put("vnp_OrderType", "other");
		p.put("vnp_Locale", "vn");
		p.put("vnp_ReturnUrl", this.returnUrl);
		p.put("vnp_IpAddr", (ipKhach == null || ipKhach.isBlank()) ? "127.0.0.1" : ipKhach);
		p.put("vnp_CreateDate", NGAY.format(yc.taoLuc()));
		p.put("vnp_ExpireDate", NGAY.format(yc.hetHanLuc()));
		return this.payUrl + "?" + KyVnpay.query(p, this.khoa);
	}

	@Override
	public boolean kiemChuKy(Map<String, String> thamSo) {
		return KyVnpay.kiem(thamSo, this.khoa);
	}

	@Override
	public String maMerchant() {
		return this.tmnCode;
	}

}
