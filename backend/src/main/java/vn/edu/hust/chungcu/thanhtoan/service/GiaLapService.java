package vn.edu.hust.chungcu.thanhtoan.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.thanhtoan.cong.GiaLapCong;
import vn.edu.hust.chungcu.thanhtoan.cong.KhoaGiaLap;
import vn.edu.hust.chungcu.thanhtoan.cong.KyVnpay;
import vn.edu.hust.chungcu.thanhtoan.cong.ThanhToanCongProperties;
import vn.edu.hust.chungcu.thanhtoan.dto.KetQuaGiaLap;
import vn.edu.hust.chungcu.thanhtoan.dto.PhanHoiIpn;
import vn.edu.hust.chungcu.thanhtoan.repository.YeuCauCongGhi;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Cổng giả lập (spec 0028, AC-10): dựng bộ tham số IPN đúng định dạng VNPAY, ký bằng khóa
 * giả lập rồi đưa vào chính {@link XuLyIpnService} (có kiểm chữ ký). Không mở transaction
 * riêng, nên IPN đã commit trước khi dựng response; lỗi không bị nuốt.
 */
@Service
@ConditionalOnProperty(name = "app.thanh-toan.cong", havingValue = ThanhToanCongProperties.GIA_LAP)
public class GiaLapService {

	private static final DateTimeFormatter NGAY = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
		.withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

	private final SecureRandom ngauNhien = new SecureRandom();

	private final YeuCauCongGhi yeuCau;

	private final CongNoThongBaoPhiService congNo;

	private final XuLyIpnService ipn;

	private final KhoaGiaLap khoa;

	private final JsonMapper json;

	private final Clock clock;

	private final String publicUrl;

	GiaLapService(YeuCauCongGhi yeuCau, CongNoThongBaoPhiService congNo, XuLyIpnService ipn, KhoaGiaLap khoa,
			JsonMapper json, Clock clock, AppProperties app) {
		this.yeuCau = yeuCau;
		this.congNo = congNo;
		this.ipn = ipn;
		this.khoa = khoa;
		this.json = json;
		this.clock = clock;
		this.publicUrl = app.publicUrl();
	}

	public KetQuaGiaLap moPhong(PhamViTruyCap phamVi, String maYeuCauTho, byte[] body) {
		String ma = NhapLieuCong.maYeuCau(maYeuCauTho);
		NhapLieuCong.KetQuaGiaLap ketQua = NhapLieuCong.ketQuaGiaLap(this.json, body);
		ThoiDiem t = ThoiDiem.cua(this.clock);
		YeuCauCongGhi.DongYeuCau yc = this.yeuCau.doc(ma).orElseThrow(ThanhToanLoi::khongThay);
		List<CongNo> cn = this.congNo.doc(List.of(yc.maThongBaoPhi()), t.homNay());
		if (cn.isEmpty() || !phamVi.maCanHo().contains(cn.get(0).maCanHo())) {
			throw ThanhToanLoi.khongThay();
		}
		String maPhanHoi = (ketQua == NhapLieuCong.KetQuaGiaLap.THANH_CONG) ? "00" : "24";
		Map<String, String> p = new HashMap<>();
		p.put("vnp_TmnCode", GiaLapCong.MA_MERCHANT);
		p.put("vnp_TxnRef", ma);
		p.put("vnp_Amount", yc.soTien().toBigIntegerExact().multiply(java.math.BigInteger.valueOf(100)).toString());
		p.put("vnp_OrderInfo", "Thanh toan phi " + yc.maThongBaoPhi() + " ky " + cn.get(0).kyTinhPhi());
		p.put("vnp_ResponseCode", maPhanHoi);
		p.put("vnp_TransactionStatus", maPhanHoi);
		p.put("vnp_TransactionNo", String.format("%08d", this.ngauNhien.nextInt(100_000_000)));
		p.put("vnp_BankCode", "GIALAP");
		p.put("vnp_PayDate", NGAY.format(t.bayGio()));
		Map<String, String[]> tho = new HashMap<>();
		p.forEach((k, v) -> tho.put(k, new String[] { v }));
		tho.put(KyVnpay.CHU_KY, new String[] { this.khoa.ky(p) });
		PhanHoiIpn phanHoi = this.ipn.xuLy(tho);
		String urlQuayVe = this.publicUrl + "/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef=" + ma + "&vnp_ResponseCode="
				+ maPhanHoi;
		return new KetQuaGiaLap(phanHoi.rspCode(), urlQuayVe);
	}

}
