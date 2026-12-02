package vn.edu.hust.chungcu.thanhtoan.service;

import java.time.Clock;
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
import vn.edu.hust.chungcu.thanhtoan.dto.KetQuaXacNhan;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Hủy một giao dịch tiền mặt hoặc cổng thanh toán, kể cả sau khi đã gạch nợ (spec 0027,
 * AC-12; spec 0028, AC-15). Hủy không gọi cổng; hoàn tiền làm tay trên trang merchant.
 * Dòng đang xác minh không đổi tiền nên không khóa thông báo; dòng đã gạch khóa thông báo
 * rồi tính lại số đã thu.
 */
@Service
public class HuyGiaoDichService {

	private static final String[] CHO = { "Đang xác minh" };

	private static final String[] THANH_CONG = { "Thành công" };

	private final CuTruDinhDanhService dinhDanh;

	private final GiaoDichGhi ghi;

	private final CongNoThongBaoPhiService congNo;

	private final GachNo gachNo;

	private final KetQuaGiaoDich ketQua;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	HuyGiaoDichService(CuTruDinhDanhService dinhDanh, GiaoDichGhi ghi, CongNoThongBaoPhiService congNo, GachNo gachNo,
			KetQuaGiaoDich ketQua, NhatKyService nhatKy, JsonMapper json, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.ghi = ghi;
		this.congNo = congNo;
		this.gachNo = gachNo;
		this.ketQua = ketQua;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public KetQuaXacNhan huy(PhamViTruyCap phamVi, String maGiaoDichTho, byte[] body) {
		String ma = NhapLieuThanhToan.maGiaoDich(maGiaoDichTho);
		String lyDo = NhapLieuThanhToan.lyDoHuy(this.json, body);
		String maKeToan = this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThanhToanLoi::khongCoQuyen);
		return this.giaoDich.execute(status -> trongGiaoDich(phamVi, maKeToan, ma, lyDo));
	}

	private KetQuaXacNhan trongGiaoDich(PhamViTruyCap phamVi, String maKeToan, String ma, String lyDo) {
		GiaoDichGhi.DongGiaoDich truoc = this.ghi.doc(ma).orElseThrow(ThanhToanLoi::khongThay);
		if ("Chuyển khoản".equals(truoc.phuongThuc())) {
			throw ThanhToanLoi.khongPhaiTienMat();
		}
		if ("Đã hủy".equals(truoc.trangThai()) || "Thất bại".equals(truoc.trangThai())) {
			throw ThanhToanLoi.daXuLy();
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		String tbp = truoc.maThongBaoPhi();
		boolean sauGachNo = "Thành công".equals(truoc.trangThai());
		CongNo cn = null;
		if (sauGachNo) {
			cn = this.congNo.khoaDeThu(List.of(tbp)).get(0);
			GiaoDichGhi.DongGiaoDich gd = this.ghi.docVaKhoa(ma).orElseThrow(ThanhToanLoi::khongThay);
			if (!"Thành công".equals(gd.trangThai())) {
				throw ThanhToanLoi.daXuLy();
			}
		}
		if (!this.ghi.huy(ma, sauGachNo ? THANH_CONG : CHO, lyDo, maKeToan, t.bayGio())) {
			throw ThanhToanLoi.daXuLy();
		}
		CongNo sau = sauGachNo ? this.gachNo.tinhLai(tbp, t) : this.congNo.doc(List.of(tbp), t.homNay()).get(0);
		long truocDaThu = (cn == null) ? sau.soTienDaThu().longValueExact() : cn.soTienDaThu().longValueExact();
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.THANHTOAN_HUY_GIAO_DICH, phamVi.maNguoiDung(),
				DoiTuongTacDong.giaoDichThanhToan(ma),
				new ChiTietNhatKyThanhToan.Huy(tbp, lyDo, sauGachNo, truocDaThu, sau.soTienDaThu().longValueExact())));
		return this.ketQua.dung(ma, sau);
	}

}
