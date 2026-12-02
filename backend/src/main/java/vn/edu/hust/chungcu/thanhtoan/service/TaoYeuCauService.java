package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;
import vn.edu.hust.chungcu.thanhtoan.cong.CongThanhToan;
import vn.edu.hust.chungcu.thanhtoan.cong.YeuCauCong;
import vn.edu.hust.chungcu.thanhtoan.dto.YeuCauThanhToan;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.YeuCauCongGhi;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Tạo yêu cầu thanh toán cổng (spec 0028, AC-2 tới AC-5). Trong một transaction: khóa
 * thông báo, kiểm phạm vi, dọn yêu cầu quá hạn, trả yêu cầu còn mở nếu có, rồi tính có
 * thể trả và chèn yêu cầu mới giữ chỗ 15 phút.
 */
@Service
public class TaoYeuCauService {

	static final Duration HAN = Duration.ofMinutes(15);

	/** Kết quả; {@code taoMoi} false khi trả lại yêu cầu đang mở. */
	public record KetQua(YeuCauThanhToan yeuCau, boolean taoMoi) {
	}

	private final CuTruDinhDanhService dinhDanh;

	private final CongNoThongBaoPhiService congNo;

	private final GiaoDichGhi ghi;

	private final YeuCauCongGhi yeuCau;

	private final CongThanhToan cong;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	TaoYeuCauService(CuTruDinhDanhService dinhDanh, CongNoThongBaoPhiService congNo, GiaoDichGhi ghi,
			YeuCauCongGhi yeuCau, CongThanhToan cong, NhatKyService nhatKy, JsonMapper json, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.congNo = congNo;
		this.ghi = ghi;
		this.yeuCau = yeuCau;
		this.cong = cong;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public KetQua tao(PhamViTruyCap phamVi, byte[] body, String ipKhach) {
		String tbp = NhapLieuCong.maThongBaoPhi(this.json, body);
		String maCuDan = this.dinhDanh.maCuDanCua(phamVi.maNguoiDung()).orElseThrow(ThanhToanLoi::khongCoQuyen);
		return this.giaoDich.execute(status -> trongGiaoDich(phamVi, maCuDan, tbp, ipKhach));
	}

	private KetQua trongGiaoDich(PhamViTruyCap phamVi, String maCuDan, String tbp, String ipKhach) {
		List<CongNo> khoa = this.congNo.khoaDeThu(List.of(tbp));
		if (khoa.isEmpty()) {
			throw ThanhToanLoi.khongThay();
		}
		CongNo cn = khoa.get(0);
		if (!phamVi.maCanHo().contains(cn.maCanHo()) || "Bản nháp".equals(cn.trangThaiPhatHanh())) {
			throw ThanhToanLoi.khongThay();
		}
		if (cn.tongTienPhaiThu().signum() == 0) {
			throw ThanhToanLoi.khongConNo();
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		this.yeuCau.danhDauHetHan(tbp, t.bayGio());
		var mo = this.yeuCau.dangMo(tbp, t.bayGio());
		if (mo.isPresent()) {
			return new KetQua(dto(mo.get(), cn.kyTinhPhi(), t.bayGio()), false);
		}
		BigDecimal cho = this.ghi.tongGiaoDichCho(new String[] { tbp }).getOrDefault(tbp, BigDecimal.ZERO);
		BigDecimal coTheTra = cn.duNoConLai().subtract(cho);
		if (coTheTra.signum() <= 0) {
			throw ThanhToanLoi.khongConNo();
		}
		String ma = this.yeuCau.maMoi();
		Instant hetHan = t.bayGio().plus(HAN);
		String url = this.cong.dungUrl(new YeuCauCong(ma, tbp, cn.kyTinhPhi(), coTheTra, t.bayGio(), hetHan), ipKhach);
		YeuCauCongGhi.DongYeuCau moi = new YeuCauCongGhi.DongYeuCau(ma, tbp, maCuDan, coTheTra, t.bayGio(), hetHan,
				"Chờ thanh toán", url, null, null);
		this.yeuCau.chen(moi);
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.THANHTOAN_TAO_YEU_CAU, phamVi.maNguoiDung(),
				DoiTuongTacDong.yeuCauThanhToanCong(ma),
				new ChiTietNhatKyThanhToan.TaoYeuCau(tbp, coTheTra.longValueExact(), hetHan.toString())));
		return new KetQua(dto(moi, cn.kyTinhPhi(), t.bayGio()), true);
	}

	private static YeuCauThanhToan dto(YeuCauCongGhi.DongYeuCau d, String ky, Instant bayGio) {
		return new YeuCauThanhToan(d.maYeuCau(), d.maThongBaoPhi(), ky, TienNguyen.dong(d.soTien()), d.taoLuc(),
				d.hetHanLuc(), d.urlThanhToan(), TrangThaiHienThi.cua(d, bayGio));
	}

}
