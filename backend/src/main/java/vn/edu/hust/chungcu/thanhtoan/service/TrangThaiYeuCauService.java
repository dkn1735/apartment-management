package vn.edu.hust.chungcu.thanhtoan.service;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.thanhtoan.dto.TrangThaiYeuCau;
import vn.edu.hust.chungcu.thanhtoan.repository.BienNhanGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.YeuCauCongGhi;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;

/**
 * Trạng thái một yêu cầu cổng (spec 0028, AC-11). Chỉ đọc DB, không gọi cổng. Cư dân thấy
 * cả trạng thái {@code 'Đã hủy'} của giao dịch sinh từ yêu cầu của họ (ngoại lệ có chủ
 * đích so với lịch sử nộp của 0025).
 */
@Service
public class TrangThaiYeuCauService {

	private final YeuCauCongGhi yeuCau;

	private final GiaoDichGhi ghi;

	private final BienNhanGhi bienNhan;

	private final PhamViGiaoDich phamViGiaoDich;

	private final Clock clock;

	TrangThaiYeuCauService(YeuCauCongGhi yeuCau, GiaoDichGhi ghi, BienNhanGhi bienNhan, PhamViGiaoDich phamViGiaoDich,
			Clock clock) {
		this.yeuCau = yeuCau;
		this.ghi = ghi;
		this.bienNhan = bienNhan;
		this.phamViGiaoDich = phamViGiaoDich;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public TrangThaiYeuCau xem(PhamViTruyCap phamVi, String maYeuCauTho) {
		String ma = NhapLieuCong.maYeuCau(maYeuCauTho);
		YeuCauCongGhi.DongYeuCau yc = this.yeuCau.doc(ma).orElseThrow(ThanhToanLoi::khongThay);
		CongNo cn = this.phamViGiaoDich.kiem(phamVi, yc.maThongBaoPhi());
		String trangThaiGiaoDich = null;
		boolean coBienNhan = false;
		if (yc.maGiaoDich() != null) {
			trangThaiGiaoDich = this.ghi.doc(yc.maGiaoDich()).map(GiaoDichGhi.DongGiaoDich::trangThai).orElse(null);
			coBienNhan = !this.bienNhan.coBienNhan(List.of(yc.maGiaoDich())).isEmpty();
		}
		return new TrangThaiYeuCau(yc.maYeuCau(), yc.maThongBaoPhi(), cn.kyTinhPhi(), cn.maCanHo(),
				TienNguyen.dong(yc.soTien()), yc.taoLuc(), yc.hetHanLuc(),
				TrangThaiHienThi.cua(yc, ThoiDiem.cua(this.clock).bayGio()), yc.maGiaoDich(), trangThaiGiaoDich,
				coBienNhan);
	}

}
