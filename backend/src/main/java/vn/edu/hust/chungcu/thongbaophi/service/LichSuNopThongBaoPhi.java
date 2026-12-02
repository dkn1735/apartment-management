package vn.edu.hust.chungcu.thongbaophi.service;

import java.util.List;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.thanhtoan.service.LichSuNopService;
import vn.edu.hust.chungcu.thongbaophi.dto.GiaoDichDaNop;

/**
 * Lịch sử nộp của một thông báo (spec 0025, AC-8, AC-9). Từ spec 0027, việc đọc nằm ở
 * {@link LichSuNopService} của {@code thanhtoan}; lớp này chỉ đổi sang DTO của thông báo
 * phí.
 */
@Component
class LichSuNopThongBaoPhi {

	private final LichSuNopService lichSuNop;

	LichSuNopThongBaoPhi(LichSuNopService lichSuNop) {
		this.lichSuNop = lichSuNop;
	}

	List<GiaoDichDaNop> cua(String maThongBaoPhi, boolean cuDan) {
		return this.lichSuNop.cua(maThongBaoPhi, cuDan)
			.stream()
			.map(g -> new GiaoDichDaNop(g.maGiaoDich(), g.thoiGian(), g.soTien(), g.phuongThuc(), g.trangThai(),
					g.ketQuaDoiSoat(), g.maCuDan(), g.hoTenNguoiNop(), g.soPhieu()))
			.toList();
	}

}
