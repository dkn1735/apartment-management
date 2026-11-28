package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.auth.repository.CuTruDinhDanhQuery;

/** Định danh kỹ thuật viên và chuẩn hóa từ khóa tìm kiếm (spec 0018, AC-6, AC-11). */
class CuTruDinhDanhServiceTest {

	// covers: AC-6, AC-11
	@Test
	void boQuaTruyVanKhiTapMaKyThuatVienRongVaTraMapKhiCoMa() {
		AtomicInteger soLanGoi = new AtomicInteger();
		CuTruDinhDanhQuery fake = new CuTruDinhDanhQuery(null) {
			@Override
			public Optional<String> maNvKyThuatCua(String maNguoiDung) {
				return "ND00000003".equals(maNguoiDung) ? Optional.of("KT00000001") : Optional.empty();
			}

			@Override
			public Map<String, String> hoTenNvKyThuat(Collection<String> maNv) {
				soLanGoi.incrementAndGet();
				return Map.of("KT00000001", "Lê Kỹ Thuật");
			}
		};
		CuTruDinhDanhService service = new CuTruDinhDanhService(fake);

		assertThat(service.hoTenNvKyThuatTheoMa(List.of())).isEmpty();
		assertThat(soLanGoi.get()).isZero();

		assertThat(service.hoTenNvKyThuatTheoMa(List.of("KT00000001"))).containsEntry("KT00000001", "Lê Kỹ Thuật");
		assertThat(soLanGoi.get()).isEqualTo(1);
		assertThat(service.maNvKyThuatCua("ND00000003")).contains("KT00000001");
		assertThat(service.maNvKyThuatCua("ND99999999")).isEmpty();
	}

	@Test
	void chuanHoaTuKhoaSoDienThoaiVaThoatKyTuDacBiet() {
		assertThat(CuTruDinhDanhService.tuKhoa(null)).isEqualTo(new CuTruDinhDanhQuery.TuKhoa(null, null, null));
		assertThat(CuTruDinhDanhService.tuKhoa("")).isEqualTo(new CuTruDinhDanhQuery.TuKhoa(null, null, null));

		CuTruDinhDanhQuery.TuKhoa sdt = CuTruDinhDanhService.tuKhoa("+84 900.000-003");
		assertThat(sdt.soDienThoai()).isEqualTo("0900000003");
		assertThat(sdt.soCccd()).isNull();

		CuTruDinhDanhQuery.TuKhoa kyTu = CuTruDinhDanhService.tuKhoa("100%_a\\b");
		assertThat(kyTu.mau()).isEqualTo("%100\\%\\_a\\\\b%");
		assertThat(kyTu.soDienThoai()).isNull();
		assertThat(kyTu.soCccd()).isNull();
	}

}
