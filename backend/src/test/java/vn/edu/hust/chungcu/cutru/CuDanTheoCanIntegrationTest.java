package vn.edu.hust.chungcu.cutru;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.cutru.service.CuTruService;

/**
 * Lấy cư dân đang cư trú theo lô căn bằng một câu SQL, cùng điều kiện hiệu lực với
 * {@code maCuDanDangCuTru} (spec 0026, AC-6).
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({ "dev", "seed", "test" })
class CuDanTheoCanIntegrationTest {

	private static final LocalDate HOM_NAY = LocalDate.parse("2026-11-16");

	@Autowired
	CuTruService cuTru;

	@Test
	void theoLoTrungVoiTungCanVaBoCanKhongCoNguoi() {
		List<String> can = List.of("A-0101", "A-0201", "A-0301", "KHONG-CO");

		Map<String, List<String>> theoLo = this.cuTru.maCuDanDangCuTruTheoCan(can, HOM_NAY);

		assertThat(theoLo).isNotEmpty();
		for (String ma : can) {
			List<String> rieng = this.cuTru.maCuDanDangCuTru(ma, HOM_NAY);
			if (rieng.isEmpty()) {
				assertThat(theoLo).doesNotContainKey(ma);
			}
			else {
				assertThat(theoLo.get(ma)).containsExactlyInAnyOrderElementsOf(rieng).doesNotHaveDuplicates();
			}
		}
	}

	@Test
	void tapRongKhongTruyVan() {
		assertThat(this.cuTru.maCuDanDangCuTruTheoCan(List.of(), HOM_NAY)).isEmpty();
	}

}
