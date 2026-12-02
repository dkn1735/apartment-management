package vn.edu.hust.chungcu.thongbaophi.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.thongbaophi.dto.GiaoDichDaNop;
import vn.edu.hust.chungcu.thongbaophi.repository.ThongBaoPhiQuery;

/**
 * Lịch sử nộp của một thông báo (spec 0025, AC-8, AC-9). Nhân viên thấy mọi giao dịch và
 * người nộp; cư dân chỉ thấy giao dịch thành công hoặc đang xác minh, không có kết quả
 * đối soát và danh tính người nộp.
 */
@Component
class LichSuNopThongBaoPhi {

	private static final String[] MOI_TRANG_THAI = {};

	private static final String[] CU_DAN_THAY = { "Thành công", "Đang xác minh" };

	private final ThongBaoPhiQuery query;

	private final CuTruDinhDanhService dinhDanh;

	LichSuNopThongBaoPhi(ThongBaoPhiQuery query, CuTruDinhDanhService dinhDanh) {
		this.query = query;
		this.dinhDanh = dinhDanh;
	}

	List<GiaoDichDaNop> cua(String maThongBaoPhi, boolean cuDan) {
		List<ThongBaoPhiQuery.GiaoDich> gd = this.query.giaoDich(maThongBaoPhi, cuDan ? CU_DAN_THAY : MOI_TRANG_THAI);
		if (cuDan) {
			return gd.stream()
				.map(g -> new GiaoDichDaNop(g.maGiaoDich(), g.thoiGian(), g.soTien(), g.phuongThuc(), g.trangThai(),
						null, null, null))
				.toList();
		}
		Map<String, ThongTinCuDan> nguoiNop = this.dinhDanh.chiTietCuDanTheoMa(
				gd.stream().map(ThongBaoPhiQuery.GiaoDich::maCuDan).filter(Objects::nonNull).distinct().toList());
		return gd.stream().map(g -> {
			ThongTinCuDan nguoi = nguoiNop.get(g.maCuDan());
			return new GiaoDichDaNop(g.maGiaoDich(), g.thoiGian(), g.soTien(), g.phuongThuc(), g.trangThai(),
					g.ketQuaDoiSoat(), g.maCuDan(), (nguoi == null) ? null : nguoi.hoTen());
		}).toList();
	}

}
