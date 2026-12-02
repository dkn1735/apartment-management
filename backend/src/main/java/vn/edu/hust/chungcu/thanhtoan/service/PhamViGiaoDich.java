package vn.edu.hust.chungcu.thanhtoan.service;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Phạm vi xem trạng thái và biên nhận (spec 0028, AC-11, AC-13): kế toán xem mọi; cư dân
 * chỉ xem theo thông báo của căn mình. Ngoài phạm vi trả cùng 404 như không tồn tại.
 */
@Component
class PhamViGiaoDich {

	private final CongNoThongBaoPhiService congNo;

	private final Clock clock;

	PhamViGiaoDich(CongNoThongBaoPhiService congNo, Clock clock) {
		this.congNo = congNo;
		this.clock = clock;
	}

	/** Đọc công nợ của thông báo rồi kiểm phạm vi; thông báo vắng thì 404. */
	CongNo kiem(PhamViTruyCap phamVi, String maThongBaoPhi) {
		if (maThongBaoPhi == null) {
			throw ThanhToanLoi.khongThay();
		}
		List<CongNo> cn = this.congNo.doc(List.of(maThongBaoPhi), ThoiDiem.cua(this.clock).homNay());
		if (cn.isEmpty()) {
			throw ThanhToanLoi.khongThay();
		}
		if (!phamVi.coVaiTro(VaiTro.KE_TOAN) && !phamVi.maCanHo().contains(cn.get(0).maCanHo())) {
			throw ThanhToanLoi.khongThay();
		}
		return cn.get(0);
	}

}
