package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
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
 * Xác nhận một giao dịch và gạch nợ (spec 0027, AC-8 tới AC-11). Đọc không khóa để biết
 * thông báo, khóa thông báo, đọc lại giao dịch dưới khóa, phân loại lại, UPDATE có điều
 * kiện trạng thái, tính lại số đã thu rồi cấp biên nhận điện tử (spec 0028, AC-12).
 */
@Service
public class XacNhanService {

	private final CuTruDinhDanhService dinhDanh;

	private final GiaoDichGhi ghi;

	private final CongNoThongBaoPhiService congNo;

	private final GachNo gachNo;

	private final CapBienNhanService capBienNhan;

	private final KetQuaGiaoDich ketQua;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	XacNhanService(CuTruDinhDanhService dinhDanh, GiaoDichGhi ghi, CongNoThongBaoPhiService congNo, GachNo gachNo,
			CapBienNhanService capBienNhan, KetQuaGiaoDich ketQua, NhatKyService nhatKy, JsonMapper json, Clock clock,
			PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.ghi = ghi;
		this.congNo = congNo;
		this.gachNo = gachNo;
		this.capBienNhan = capBienNhan;
		this.ketQua = ketQua;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public KetQuaXacNhan xacNhan(PhamViTruyCap phamVi, String maGiaoDichTho, byte[] body) {
		String ma = NhapLieuThanhToan.maGiaoDich(maGiaoDichTho);
		NhapLieuThanhToan.XacNhan nhap = NhapLieuThanhToan.xacNhan(this.json, body);
		String maKeToan = this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThanhToanLoi::khongCoQuyen);
		return this.giaoDich.execute(status -> trongGiaoDich(phamVi, maKeToan, ma, nhap));
	}

	private KetQuaXacNhan trongGiaoDich(PhamViTruyCap phamVi, String maKeToan, String ma,
			NhapLieuThanhToan.XacNhan nhap) {
		GiaoDichGhi.DongGiaoDich truoc = this.ghi.doc(ma).orElseThrow(ThanhToanLoi::khongThay);
		String tbp = truoc.maThongBaoPhi();
		List<CongNo> khoa = (tbp == null) ? List.of() : this.congNo.khoaDeThu(List.of(tbp));
		GiaoDichGhi.DongGiaoDich gd = (tbp == null) ? truoc
				: this.ghi.docVaKhoa(ma).orElseThrow(ThanhToanLoi::khongThay);
		CongNo cn = khoa.isEmpty() ? null : khoa.get(0);
		if (!"Đang xác minh".equals(gd.trangThai())) {
			throw ThanhToanLoi.daXuLy();
		}
		if ("Chờ đối soát".equals(gd.ketQua())) {
			throw ThanhToanLoi.chuaDoiSoat();
		}
		String lai = PhanLoaiGiaoDich.cua(cn, gd.soTien());
		if (PhanLoaiGiaoDich.KHONG_TIM_THAY.equals(lai)) {
			throw ThanhToanLoi.khongTimThayHoaDon();
		}
		if (gd.soTien().compareTo(cn.duNoConLai()) > 0) {
			throw ThanhToanLoi.vuotDuNoGiaoDich();
		}
		if (PhanLoaiGiaoDich.CHENH_LECH.equals(lai) && nhap.ghiChu() == null) {
			throw ThanhToanLoi.ketQuaDaDoi();
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		if (!this.ghi.xacNhan(ma, lai, maKeToan, t.bayGio(), nhap.ghiChu())) {
			throw ThanhToanLoi.daXuLy();
		}
		CongNo sau = this.gachNo.tinhLai(tbp, t);
		String maBienNhan = this.capBienNhan.cap(gd, cn, sau, maKeToan, t.bayGio());
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.THANHTOAN_XAC_NHAN_GACH_NO, phamVi.maNguoiDung(),
				DoiTuongTacDong.giaoDichThanhToan(ma),
				new ChiTietNhatKyThanhToan.XacNhan(tbp, nhap.ketQuaDaXem(), lai, gd.soTien().longValueExact(),
						cn.soTienDaThu().longValueExact(), sau.soTienDaThu().longValueExact(), nhap.ghiChu(),
						maBienNhan)));
		return this.ketQua.dung(ma, sau);
	}

}
