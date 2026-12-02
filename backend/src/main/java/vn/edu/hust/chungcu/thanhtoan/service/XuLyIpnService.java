package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigInteger;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;
import vn.edu.hust.chungcu.thanhtoan.cong.CongThanhToan;
import vn.edu.hust.chungcu.thanhtoan.cong.KyVnpay;
import vn.edu.hust.chungcu.thanhtoan.dto.PhanHoiIpn;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.YeuCauCongGhi;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Xử lý IPN của cổng (spec 0028, AC-7 tới AC-9). Chữ ký kiểm trước khi mở transaction nên
 * IPN sai chữ ký không chạm DB. Các mã {@code 00}, {@code 01}, {@code 02}, {@code 04},
 * {@code 97} là kết quả bình thường; lỗi bất ngờ (kể cả vi phạm UNIQUE của tham chiếu
 * cổng) được ném ra để transaction rollback và nơi gọi quyết định.
 */
@Service
public class XuLyIpnService {

	private static final Logger log = LoggerFactory.getLogger(XuLyIpnService.class);

	private final CongThanhToan cong;

	private final YeuCauCongGhi yeuCau;

	private final GiaoDichGhi ghi;

	private final CongNoThongBaoPhiService congNo;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	XuLyIpnService(CongThanhToan cong, YeuCauCongGhi yeuCau, GiaoDichGhi ghi, CongNoThongBaoPhiService congNo,
			NhatKyService nhatKy, JsonMapper json, Clock clock, PlatformTransactionManager transactionManager) {
		this.cong = cong;
		this.yeuCau = yeuCau;
		this.ghi = ghi;
		this.congNo = congNo;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	/** Nhận đúng bản đồ tham số của servlet để phát hiện khóa xuất hiện hai lần. */
	public PhanHoiIpn xuLy(Map<String, String[]> thamSoTho) {
		Map<String, String> p = new HashMap<>();
		for (Map.Entry<String, String[]> e : thamSoTho.entrySet()) {
			if (!e.getKey().startsWith("vnp_")) {
				continue;
			}
			if (e.getValue() == null || e.getValue().length != 1) {
				log.warn("Từ chối IPN: tham số {} xuất hiện nhiều lần", e.getKey());
				return PhanHoiIpn.SAI_CHU_KY;
			}
			p.put(e.getKey(), e.getValue()[0]);
		}
		if (!this.cong.maMerchant().equals(p.get("vnp_TmnCode")) || !this.cong.kiemChuKy(p)) {
			log.warn("Từ chối IPN sai chữ ký hoặc sai mã merchant: vnp_TxnRef={}", p.get("vnp_TxnRef"));
			return PhanHoiIpn.SAI_CHU_KY;
		}
		String ma = p.get("vnp_TxnRef");
		if (ma == null || !NhapLieuCong.TT.matcher(ma).matches()) {
			return PhanHoiIpn.KHONG_THAY;
		}
		return this.giaoDich.execute(status -> trongGiaoDich(ma, p));
	}

	private PhanHoiIpn trongGiaoDich(String ma, Map<String, String> p) {
		var truoc = this.yeuCau.doc(ma);
		if (truoc.isEmpty()) {
			return PhanHoiIpn.KHONG_THAY;
		}
		this.congNo.khoaDeThu(List.of(truoc.get().maThongBaoPhi()));
		YeuCauCongGhi.DongYeuCau yc = this.yeuCau.docVaKhoa(ma).orElseThrow();
		if (yc.maGiaoDich() != null) {
			return PhanHoiIpn.DA_XAC_NHAN;
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		YeuCauCongGhi.PhanHoi phanHoi = new YeuCauCongGhi.PhanHoi(p.get("vnp_ResponseCode"), p.get("vnp_TransactionNo"),
				p.get("vnp_BankCode"), t.bayGio(), thamSoJson(p));
		if (!dungSoTien(p.get("vnp_Amount"), yc)) {
			this.yeuCau.ghiSaiSoTien(ma, phanHoi);
			ghiNhatKy(ma, "SAI_SO_TIEN", PhanHoiIpn.SAI_SO_TIEN, null, p);
			log.error("IPN sai số tiền: maYeuCau={}, vnp_Amount={}", ma, p.get("vnp_Amount"));
			return PhanHoiIpn.SAI_SO_TIEN;
		}
		boolean thanhCong = "00".equals(p.get("vnp_ResponseCode")) && "00".equals(p.get("vnp_TransactionStatus"));
		if (thanhCong) {
			String maGiaoDich = this.ghi.chenCong(yc.maThongBaoPhi(), yc.maCuDan(), ma, yc.soTien(), t.bayGio());
			this.yeuCau.ghiKetQua(ma, "Đã thanh toán", maGiaoDich, phanHoi);
			ghiNhatKy(ma, "THANH_CONG", PhanHoiIpn.THANH_CONG, maGiaoDich, p);
			return PhanHoiIpn.THANH_CONG;
		}
		if ("Thất bại".equals(yc.trangThai())) {
			return PhanHoiIpn.DA_XAC_NHAN;
		}
		this.yeuCau.ghiKetQua(ma, "Thất bại", null, phanHoi);
		ghiNhatKy(ma, "THAT_BAI", PhanHoiIpn.THANH_CONG, null, p);
		return PhanHoiIpn.THANH_CONG;
	}

	private static boolean dungSoTien(String vnpAmount, YeuCauCongGhi.DongYeuCau yc) {
		if (vnpAmount == null || !vnpAmount.matches("^[0-9]{1,20}$")) {
			return false;
		}
		BigInteger mongDoi = yc.soTien().toBigIntegerExact().multiply(BigInteger.valueOf(100));
		return new BigInteger(vnpAmount).equals(mongDoi);
	}

	/** Mọi tham số trừ chữ ký, sắp theo tên. */
	private String thamSoJson(Map<String, String> p) {
		Map<String, String> sach = new TreeMap<>(p);
		sach.remove(KyVnpay.CHU_KY);
		sach.remove(KyVnpay.LOAI_CHU_KY);
		return this.json.writeValueAsString(sach);
	}

	private void ghiNhatKy(String ma, String ketQua, PhanHoiIpn rsp, String maGiaoDich, Map<String, String> p) {
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.THANHTOAN_NHAN_IPN, null, DoiTuongTacDong.yeuCauThanhToanCong(ma),
				new ChiTietNhatKyThanhToan.NhanIpn(ketQua, rsp.rspCode(), maGiaoDich, p.get("vnp_TransactionNo"),
						p.get("vnp_ResponseCode"))));
	}

}
