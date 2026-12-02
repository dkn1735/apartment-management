package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.edu.hust.chungcu.bieuphi.dto.BangGiaThang;
import vn.edu.hust.chungcu.canho.dto.CanHoTinhPhi;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;

/**
 * Dữ liệu nguồn của một lần lập kế hoạch tính phí (spec 0024, Value sourcing).
 *
 * @param canHo mọi căn trong phạm vi tòa, kể cả {@code 'Trống'}
 * @param canDaPhatHanh căn đã có thông báo kỳ này khác {@code 'Bản nháp'}
 * @param xeTheoCan mã căn sang số xe tính phí theo loại phương tiện
 */
record NguonTinhPhi(YearMonth ky, List<CanHoTinhPhi> canHo, Set<String> canDaPhatHanh, List<DongTongHop> chiSo,
		BangGiaThang gia, Map<String, Map<String, Integer>> xeTheoCan) {
}
