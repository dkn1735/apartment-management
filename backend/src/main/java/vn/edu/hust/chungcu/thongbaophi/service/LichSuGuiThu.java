package vn.edu.hust.chungcu.thongbaophi.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.thongbaophi.dto.ThuDaGui;
import vn.edu.hust.chungcu.thongbaophi.repository.ThuBaoPhiRepository;

/**
 * Các thư đã gửi của một thông báo cho chi tiết của nhân viên (spec 0026, AC-17): sắp
 * {@code lanGui} giảm dần, rồi họ tên, rồi mã cư dân. Họ tên lấy theo lô; không có email.
 */
@Component
class LichSuGuiThu {

	private final ThuBaoPhiRepository thu;

	private final CuTruDinhDanhService dinhDanh;

	LichSuGuiThu(ThuBaoPhiRepository thu, CuTruDinhDanhService dinhDanh) {
		this.thu = thu;
		this.dinhDanh = dinhDanh;
	}

	List<ThuDaGui> cua(String maThongBaoPhi) {
		List<ThuBaoPhiRepository.ThuDong> dong = this.thu.cuaThongBao(maThongBaoPhi);
		if (dong.isEmpty()) {
			return List.of();
		}
		Map<String, ThongTinCuDan> cuDan = this.dinhDanh
			.chiTietCuDanTheoMa(dong.stream().map(ThuBaoPhiRepository.ThuDong::maCuDan).distinct().toList());
		return dong.stream()
			.map(d -> new ThuDaGui(d.lanGui(), d.maCuDan(), hoTen(cuDan, d.maCuDan()), d.trangThai(), d.xuLyLuc()))
			.sorted(Comparator.comparingInt(ThuDaGui::lanGui)
				.reversed()
				.thenComparing(ThuDaGui::hoTenCuDan, Comparator.nullsLast(Comparator.naturalOrder()))
				.thenComparing(ThuDaGui::maCuDan))
			.toList();
	}

	private static String hoTen(Map<String, ThongTinCuDan> cuDan, String ma) {
		ThongTinCuDan t = cuDan.get(ma);
		return (t == null) ? null : t.hoTen();
	}

}
