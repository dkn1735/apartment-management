package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Tính lại số đã thu bằng tổng giao dịch thành công rồi ghi qua {@code thongbaophi},
 * không bao giờ cộng dồn (spec 0027, AC-10, AC-18). Gọi trong transaction đang giữ khóa
 * thông báo.
 */
@Component
class GachNo {

	private final GiaoDichGhi ghi;

	private final CongNoThongBaoPhiService congNo;

	GachNo(GiaoDichGhi ghi, CongNoThongBaoPhiService congNo) {
		this.ghi = ghi;
		this.congNo = congNo;
	}

	CongNo tinhLai(String maThongBaoPhi, ThoiDiem t) {
		BigDecimal daThu = this.ghi.daThuDung(maThongBaoPhi);
		return this.congNo.ghiDaThu(maThongBaoPhi, daThu, t.homNay());
	}

}
