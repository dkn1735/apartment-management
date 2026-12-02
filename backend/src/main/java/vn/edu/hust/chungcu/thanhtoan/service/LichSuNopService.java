package vn.edu.hust.chungcu.thanhtoan.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.thanhtoan.dto.LichSuNop;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichQuery;

/**
 * Lịch sử nộp của một thông báo cho chi tiết thông báo phí (spec 0027, AC-16; spec 0025,
 * AC-8, AC-9). Nhân viên thấy mọi giao dịch và người nộp; cư dân chỉ thấy giao dịch thành
 * công hoặc đang xác minh, không thấy kết quả đối soát và danh tính người nộp.
 */
@Service
public class LichSuNopService {

	private static final String[] MOI_TRANG_THAI = {};

	private static final String[] CU_DAN_THAY = { "Thành công", "Đang xác minh" };

	private final GiaoDichQuery query;

	private final CuTruDinhDanhService dinhDanh;

	LichSuNopService(GiaoDichQuery query, CuTruDinhDanhService dinhDanh) {
		this.query = query;
		this.dinhDanh = dinhDanh;
	}

	@Transactional(readOnly = true)
	public List<LichSuNop> cua(String maThongBaoPhi, boolean cuDan) {
		List<GiaoDichQuery.Dong> gd = this.query.theoThongBao(maThongBaoPhi, cuDan ? CU_DAN_THAY : MOI_TRANG_THAI);
		if (cuDan) {
			return gd.stream()
				.map(g -> new LichSuNop(g.maGiaoDich(), soPhieu(g), g.thoiGian(), g.soTien(), g.phuongThuc(),
						g.trangThai(), null, null, null))
				.toList();
		}
		Map<String, ThongTinCuDan> nguoiNop = this.dinhDanh.chiTietCuDanTheoMa(
				gd.stream().map(GiaoDichQuery.Dong::maCuDan).filter(Objects::nonNull).distinct().toList());
		return gd.stream().map(g -> {
			ThongTinCuDan nguoi = nguoiNop.get(g.maCuDan());
			return new LichSuNop(g.maGiaoDich(), soPhieu(g), g.thoiGian(), g.soTien(), g.phuongThuc(), g.trangThai(),
					g.ketQua(), g.maCuDan(), (nguoi == null) ? null : nguoi.hoTen());
		}).toList();
	}

	private static String soPhieu(GiaoDichQuery.Dong g) {
		return "Tiền mặt".equals(g.phuongThuc()) ? g.thamChieu() : null;
	}

}
