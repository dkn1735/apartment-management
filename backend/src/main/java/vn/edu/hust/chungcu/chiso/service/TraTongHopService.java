package vn.edu.hust.chungcu.chiso.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;

/** Danh sách tổng hợp: lọc, sắp, phân trang trong bộ nhớ (spec 0020, AC-5). */
@Service
public class TraTongHopService {

	private final TongHopKyService tongHop;

	private final Clock clock;

	TraTongHopService(TongHopKyService tongHop, Clock clock) {
		this.tongHop = tongHop;
		this.clock = clock;
	}

	/** Tham số (400), rồi phạm vi (404). */
	@Transactional(readOnly = true)
	public PageResponse<DongTongHop> danhSach(PhamViTruyCap phamVi, BoLocTongHopYeuCau yeuCau) {
		ThamSoTongHop thamSo = ThamSoTongHop.danhSach(yeuCau, YearMonth.from(LocalDate.now(this.clock)));
		List<DongTongHop> dong = this.tongHop.theoKy(thamSo.ky(), ToaTongHop.cua(phamVi, thamSo.maToaNha()))
			.stream()
			.filter(d -> khop(d, thamSo))
			.sorted(thuTu(thamSo.trang()))
			.toList();
		TrangYeuCau trang = thamSo.trang();
		List<DongTongHop> trongTrang = dong.stream().skip(trang.offset()).limit(trang.size()).toList();
		return PageResponse.of(trongTrang, trang, dong.size());
	}

	private static boolean khop(DongTongHop dong, ThamSoTongHop loc) {
		return (loc.loaiDongHo() == null || loc.loaiDongHo().equals(dong.loaiDongHo()))
				&& (loc.tinhTrang().isEmpty() || loc.tinhTrang().contains(dong.tinhTrang()))
				&& (loc.coTheTinhLai() == null || loc.coTheTinhLai() == dong.coTheTinhLai()) && (loc.q() == null
						|| dong.maCanHo().toUpperCase(Locale.ROOT).contains(loc.q().toUpperCase(Locale.ROOT)));
	}

	/** Chỉ khóa chính đổi chiều; khóa phụ luôn tăng dần. */
	private static Comparator<DongTongHop> thuTu(TrangYeuCau trang) {
		boolean theoLuong = ThamSoTongHop.SAP_LUONG.equals(trang.sortField());
		Comparator<DongTongHop> chinh = theoLuong ? Comparator.comparing(DongTongHop::luongTieuThu)
				: Comparator.comparing(DongTongHop::maCanHo);
		if (trang.dir() == Sort.Direction.DESC) {
			chinh = chinh.reversed();
		}
		return chinh.thenComparing(theoLuong ? TongHopKyService.THU_TU : TongHopKyService.THEO_LOAI);
	}

}
