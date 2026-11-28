package vn.edu.hust.chungcu.chiso.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;
import vn.edu.hust.chungcu.chiso.dto.DoanTieuThu;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;
import vn.edu.hust.chungcu.chiso.repository.DongHoKyDong;
import vn.edu.hust.chungcu.chiso.repository.TongHopKyQuery;

/**
 * Lượng tiêu thụ của một kỳ, tính lúc đọc. Đường tính duy nhất của API tổng hợp và UC04
 * (spec 0020, AC-7, Hợp đồng cho UC04).
 */
@Service
public class TongHopKyService {

	/** Thứ tự mặc định: mã căn, rồi {@code 'Điện'} trước {@code 'Nước'}. */
	static final Comparator<DongTongHop> THEO_LOAI = Comparator
		.comparingInt(d -> GiaTriDongHo.LOAI.indexOf(d.loaiDongHo()));

	static final Comparator<DongTongHop> THU_TU = Comparator.comparing(DongTongHop::maCanHo).thenComparing(THEO_LOAI);

	private record Khoa(String maCanHo, String loaiDongHo) {
	}

	private final TongHopKyQuery query;

	private final CanHoCuTruService canHo;

	private final ViTriLapService viTriLap;

	private final Clock clock;

	TongHopKyService(TongHopKyQuery query, CanHoCuTruService canHo, ViTriLapService viTriLap, Clock clock) {
		this.query = query;
		this.canHo = canHo;
		this.viTriLap = viTriLap;
		this.clock = clock;
	}

	/**
	 * Mọi dòng của kỳ trong các tòa, không phân trang. Không tự giới hạn phạm vi: người
	 * gọi truyền tập tòa đã được phép.
	 * @throws IllegalArgumentException khi {@code ky} sau kỳ hiện tại
	 */
	@Transactional(readOnly = true)
	public List<DongTongHop> theoKy(YearMonth ky, Collection<String> maToaNha) {
		if (ky.isAfter(YearMonth.from(LocalDate.now(this.clock)))) {
			throw new IllegalArgumentException("Kỳ sau kỳ hiện tại: " + ky);
		}
		if (maToaNha.isEmpty()) {
			return List.of();
		}
		Set<String> maCanHo = this.canHo.maCanHoThuocBoLoc(maToaNha, null, null);
		if (maCanHo.isEmpty()) {
			return List.of();
		}
		Map<Khoa, List<DongHoKyDong>> nhom = this.query.dongHoCuaKy(ky, maCanHo)
			.stream()
			.collect(Collectors.groupingBy(d -> new Khoa(d.maCanHo(), d.loaiDongHo()), LinkedHashMap::new,
					Collectors.toList()));
		Map<String, String> toa = this.viTriLap
			.toaNhaCuaCanHo(nhom.keySet().stream().map(Khoa::maCanHo).collect(Collectors.toSet()));
		return nhom.entrySet()
			.stream()
			.map(e -> dong(e.getKey(), toa.get(e.getKey().maCanHo()), e.getValue(), ky))
			.sorted(THU_TU)
			.toList();
	}

	private static DongTongHop dong(Khoa khoa, String maToaNha, List<DongHoKyDong> dongHo, YearMonth ky) {
		List<DoanTieuThu> doan = dongHo.stream().flatMap(d -> DoanTieuThuKy.cua(d, ky).stream()).toList();
		TinhTrangDongTongHop.KetQua kq = TinhTrangDongTongHop.cua(doan);
		return new DongTongHop(khoa.maCanHo(), maToaNha, khoa.loaiDongHo(), kq.tinhTrang(), kq.luongTieuThu(),
				kq.coTheTinhLai(), doan);
	}

}
