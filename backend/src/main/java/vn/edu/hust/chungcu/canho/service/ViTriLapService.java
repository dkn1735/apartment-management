package vn.edu.hust.chungcu.canho.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;
import vn.edu.hust.chungcu.canho.repository.ViTriLapQuery;

/**
 * Nơi lắp thiết bị (căn hộ, khu vực dùng chung) thuộc tòa nào, cho phân hệ khác gọi (spec
 * 0017, Kiến trúc phân hệ). Mỗi hàm tối đa một câu SQL; tập rỗng thì không truy vấn.
 */
@Service
public class ViTriLapService {

	private final ViTriLapQuery query;

	public ViTriLapService(ViTriLapQuery query) {
		this.query = query;
	}

	/** Mã căn sang mã tòa; căn không tồn tại vắng khỏi map. */
	public Map<String, String> toaNhaCuaCanHo(Collection<String> maCanHo) {
		return maCanHo.isEmpty() ? Map.of() : this.query.toaNhaCuaCanHo(maCanHo);
	}

	public List<KhuVucViTri> khuVucThuocToa(Collection<String> maToaNha) {
		return maToaNha.isEmpty() ? List.of() : this.query.khuVucThuocToa(maToaNha);
	}

	public Optional<KhuVucViTri> khuVuc(String maKhuVuc) {
		return this.query.khuVuc(maKhuVuc);
	}

}
