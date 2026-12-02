package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.thanhtoan.dto.DongPhieu;
import vn.edu.hust.chungcu.thanhtoan.dto.PhieuThu;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichQuery;

/** Dựng và đọc một phiếu thu tiền mặt (spec 0027, AC-14). */
@Service
public class PhieuThuService {

	private final GiaoDichQuery query;

	private final CuTruDinhDanhService dinhDanh;

	PhieuThuService(GiaoDichQuery query, CuTruDinhDanhService dinhDanh) {
		this.query = query;
		this.dinhDanh = dinhDanh;
	}

	/** Phiếu theo số; sai định dạng hoặc không có thì 404. */
	@Transactional(readOnly = true)
	public PhieuThu cua(String soPhieuTho) {
		return doc(NhapLieuThanhToan.soPhieuDuongDan(soPhieuTho));
	}

	PhieuThu doc(String soPhieu) {
		List<GiaoDichQuery.Dong> dong = this.query.theoPhieu(soPhieu);
		if (dong.isEmpty()) {
			throw ThanhToanLoi.khongThay();
		}
		GiaoDichQuery.Dong dau = dong.get(0);
		Map<String, ThongTinCuDan> nguoiNop = this.dinhDanh.chiTietCuDanTheoMa(List.of(dau.maCuDan()));
		Map<String, String> keToan = this.dinhDanh.hoTenKeToanTheoMa(List.of(dau.maKeToanThu()));
		BigDecimal tong = dong.stream()
			.filter(d -> !"Đã hủy".equals(d.trangThai()))
			.map(GiaoDichQuery.Dong::soTien)
			.reduce(BigDecimal.ZERO, BigDecimal::add);
		List<DongPhieu> dongPhieu = dong.stream()
			.map(d -> new DongPhieu(d.maGiaoDich(), d.maThongBaoPhi(), d.ky(), TienNguyen.dong(d.soTien()),
					d.trangThai(), d.ketQua(), d.lyDoHuy()))
			.toList();
		ThongTinCuDan cuDan = nguoiNop.get(dau.maCuDan());
		return new PhieuThu(soPhieu, dau.maCanHo(), dau.maToaNha(), dau.maCuDan(),
				Objects.isNull(cuDan) ? null : cuDan.hoTen(), dau.maKeToanThu(), keToan.get(dau.maKeToanThu()),
				dau.thoiGian(), TienNguyen.dong(tong), dongPhieu);
	}

}
