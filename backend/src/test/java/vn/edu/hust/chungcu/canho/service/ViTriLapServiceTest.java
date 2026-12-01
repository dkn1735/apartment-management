package vn.edu.hust.chungcu.canho.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;
import vn.edu.hust.chungcu.canho.repository.ViTriLapQuery;

/** Kiểm tra ngắn mạch tập rỗng và ủy quyền của {@link ViTriLapService} (spec 0017). */
class ViTriLapServiceTest {

	@Test
	void tapRongThiKhongTruyVan() {
		AtomicInteger soLanGoi = new AtomicInteger();
		ViTriLapQuery query = new ViTriLapQuery(null) {
			@Override
			public Map<String, String> toaNhaCuaCanHo(Collection<String> maCanHo) {
				soLanGoi.incrementAndGet();
				return Map.of();
			}

			@Override
			public List<KhuVucViTri> khuVucThuocToa(Collection<String> maToaNha) {
				soLanGoi.incrementAndGet();
				return List.of();
			}
		};
		ViTriLapService service = new ViTriLapService(query);

		assertThat(service.toaNhaCuaCanHo(List.of())).isEmpty();
		assertThat(service.khuVucThuocToa(List.of())).isEmpty();
		assertThat(soLanGoi.get()).isZero();
	}

	@Test
	void tapKhacRongVaTraKhuVucUyQuyenDung() {
		KhuVucViTri sanh = new KhuVucViTri("KV00000001", "Sảnh A", "A");
		ViTriLapQuery query = new ViTriLapQuery(null) {
			@Override
			public Map<String, String> toaNhaCuaCanHo(Collection<String> maCanHo) {
				return Map.of("A-0101", "A");
			}

			@Override
			public List<KhuVucViTri> khuVucThuocToa(Collection<String> maToaNha) {
				return List.of(sanh);
			}

			@Override
			public Optional<KhuVucViTri> khuVuc(String maKhuVuc) {
				return "KV00000001".equals(maKhuVuc) ? Optional.of(sanh) : Optional.empty();
			}
		};
		ViTriLapService service = new ViTriLapService(query);

		assertThat(service.toaNhaCuaCanHo(List.of("A-0101"))).containsEntry("A-0101", "A");
		assertThat(service.khuVucThuocToa(List.of("A"))).containsExactly(sanh);
		assertThat(service.khuVuc("KV00000001")).contains(sanh);
		assertThat(service.khuVuc("KV99999999")).isEmpty();
	}

}
