package vn.edu.hust.chungcu.cutru.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.cutru.entity.HoSoCuTru;
import vn.edu.hust.chungcu.cutru.repository.CanVaCuDan;
import vn.edu.hust.chungcu.cutru.repository.HoSoCuTruRepository;

/** Phần công khai của phân hệ cư trú mà phân hệ khác được gọi. */
@Service
public class CuTruService {

	private final HoSoCuTruRepository hoSoCuTru;

	public CuTruService(HoSoCuTruRepository hoSoCuTru) {
		this.hoSoCuTru = hoSoCuTru;
	}

	/**
	 * Mã các căn hộ mà cư dân đang cư trú vào {@code ngay}: hồ sơ {@code Hợp lệ}, đã bắt
	 * đầu và chưa kết thúc. Không trùng, tăng dần.
	 */
	@Transactional(readOnly = true)
	public List<String> maCanHoDangCuTru(String maCuDan, LocalDate ngay) {
		return this.hoSoCuTru.findMaCanHoConHieuLuc(maCuDan, HoSoCuTru.HOP_LE, ngay);
	}

	/**
	 * Căn có người đang cư trú vào {@code ngay} (spec 0014, AC-10). Gọi dưới khóa dòng
	 * căn để kết quả không đổi tới hết transaction.
	 */
	@Transactional(readOnly = true)
	public boolean coNguoiDangCuTru(String maCanHo, LocalDate ngay) {
		return this.hoSoCuTru.coHoSoConHieuLuc(maCanHo, HoSoCuTru.HOP_LE, ngay);
	}

	/** Cư dân có hồ sơ hợp lệ còn hiệu lực tại căn vào {@code ngay} (spec 0016). */
	@Transactional(readOnly = true)
	public boolean dangCuTruHopLe(String maCanHo, String maCuDan, LocalDate ngay) {
		return maCuDanDangCuTru(maCanHo, ngay).contains(maCuDan);
	}

	/** Mã mọi cư dân đang cư trú hợp lệ tại căn vào {@code ngay} (spec 0016, AC-4). */
	@Transactional(readOnly = true)
	public List<String> maCuDanDangCuTru(String maCanHo, LocalDate ngay) {
		return this.hoSoCuTru.findMaCuDanConHieuLuc(maCanHo, HoSoCuTru.HOP_LE, ngay);
	}

	/**
	 * Mã mọi cư dân đang cư trú hợp lệ vào {@code ngay} theo từng căn, bằng một câu SQL
	 * (spec 0026, AC-6). Cùng điều kiện hiệu lực với {@link #maCuDanDangCuTru}; căn không
	 * có ai thì vắng khỏi map; tập rỗng thì không truy vấn.
	 */
	@Transactional(readOnly = true)
	public Map<String, List<String>> maCuDanDangCuTruTheoCan(Collection<String> maCanHo, LocalDate ngay) {
		if (maCanHo.isEmpty()) {
			return Map.of();
		}
		return this.hoSoCuTru.findCanVaCuDanConHieuLuc(maCanHo, HoSoCuTru.HOP_LE, ngay)
			.stream()
			.collect(Collectors.groupingBy(CanVaCuDan::maCanHo, LinkedHashMap::new,
					Collectors.mapping(CanVaCuDan::maCuDan, Collectors.toList())));
	}

}
