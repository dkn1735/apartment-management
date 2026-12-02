package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.repository.CongNoGhi;
import vn.edu.hust.chungcu.thongbaophi.repository.ThongBaoPhiQuery;

/**
 * Cổng công khai để {@code thanhtoan} đọc, khóa và ghi lại số đã thu của thông báo phí
 * (spec 0027, Decision). {@code thanhtoan} không đụng bảng {@code thong_bao_phi} trực
 * tiếp. Không lấy advisory lock của tính phí.
 */
@Service
public class CongNoThongBaoPhiService {

	private final ThongBaoPhiQuery query;

	private final CongNoGhi ghi;

	CongNoThongBaoPhiService(ThongBaoPhiQuery query, CongNoGhi ghi) {
		this.query = query;
		this.ghi = ghi;
	}

	/** Đọc không khóa; thông báo không tồn tại thì vắng trong kết quả. */
	@Transactional(readOnly = true)
	public List<CongNo> doc(Collection<String> ma, LocalDate homNay) {
		if (ma.isEmpty()) {
			return List.of();
		}
		return this.query.congNoTheoMa(ma.toArray(String[]::new), homNay)
			.stream()
			.map(CongNoThongBaoPhiService::dang)
			.toList();
	}

	/** Khóa {@code FOR NO KEY UPDATE} theo mã tăng dần, trả ảnh chụp trong khóa. */
	@Transactional(propagation = Propagation.MANDATORY)
	public List<CongNo> khoaDeThu(Collection<String> ma) {
		if (ma.isEmpty()) {
			return List.of();
		}
		return this.ghi.khoa(ma.stream().distinct().toArray(String[]::new));
	}

	/**
	 * Ghi đúng ba cột (số đã thu, dư nợ, trạng thái theo số) và trả ảnh chụp mới.
	 * @throws IllegalStateException khi số âm hoặc vượt tổng phải thu
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public CongNo ghiDaThu(String maThongBaoPhi, BigDecimal soTienDaThu, LocalDate homNay) {
		if (!this.ghi.ghiDaThu(maThongBaoPhi, soTienDaThu)) {
			throw new IllegalStateException("Số đã thu " + soTienDaThu + " không hợp lệ cho " + maThongBaoPhi);
		}
		return doc(List.of(maThongBaoPhi), homNay).get(0);
	}

	/** Thông báo thu được còn nợ của căn, kỳ cũ trước (spec 0027, AC-15). */
	@Transactional(readOnly = true)
	public List<CongNo> conNoCuaCan(String maCanHo, LocalDate homNay) {
		return this.query.congNoCuaCan(maCanHo, homNay).stream().map(CongNoThongBaoPhiService::dang).toList();
	}

	private static CongNo dang(ThongBaoPhiQuery.CongNoDong d) {
		return new CongNo(d.maThongBaoPhi(), d.maCanHo(), d.kyTinhPhi(), d.trangThaiPhatHanh(), d.han(), d.tong(),
				d.daThu(), d.duNo(), d.trangThaiThanhToan(), d.trangThaiHienThi());
	}

}
