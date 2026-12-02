package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.thongbaophi.dto.KiemTraTinhPhiResponse;

/**
 * Kiểm tra đủ dữ liệu trước khi tính phí (spec 0024, AC-14): dùng đúng
 * {@link KeHoachTinhPhi} của lần chạy thật nhưng không giữ khóa, không ghi, không ghi
 * nhật ký; thiếu giá được trả trong response thay vì ném lỗi.
 */
@Service
public class KiemTraTinhPhiService {

	private final DuLieuTinhPhi duLieu;

	private final Clock clock;

	KiemTraTinhPhiService(DuLieuTinhPhi duLieu, Clock clock) {
		this.duLieu = duLieu;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public KiemTraTinhPhiResponse kiemTra(PhamViTruyCap phamVi, String kyTinhPhi) {
		List<FieldError> loi = new ArrayList<>();
		var ky = NhapLieuTinhPhi.ky(kyTinhPhi, true, loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		if (!ky.isBefore(t.kyHienTai())) {
			throw ThongBaoPhiLoi.kyChuaKetThuc(t.kyHienTai());
		}
		DuLieuTinhPhi.DuLieu du = this.duLieu.thu(ky, phamVi.maToaNha());
		KeHoachTinhPhi.KetQua kehoach = KeHoachTinhPhi.lap(du.nguon());
		long soBanNhap = du.thongBaoDangCo()
			.stream()
			.filter(x -> GiaTriTinhPhi.BAN_NHAP.equals(x.trangThaiPhatHanh()))
			.count();
		return new KiemTraTinhPhiResponse(ky.toString(), kehoach.soCanCanLap(), kehoach.banNhap().size(),
				kehoach.soCoGhiChu(), (int) soBanNhap, du.thongBaoDangCo().size() - (int) soBanNhap,
				kehoach.khoanThieuGia(), kehoach.canBoQua());
	}

}
