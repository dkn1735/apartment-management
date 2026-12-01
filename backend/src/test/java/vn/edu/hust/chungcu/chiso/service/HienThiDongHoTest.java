package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;

/**
 * Kiểm tra {@link HienThiDongHo}: gom truy vấn theo trang (AC-4) và ẩn trường với cư dân
 * (AC-6).
 */
class HienThiDongHoTest {

	@Test
	void dungNhieuDongChiGoiToaVaNguoiCapNhatMotLan() {
		AtomicInteger lanGoiToa = new AtomicInteger();
		AtomicInteger lanGoiNguoi = new AtomicInteger();
		ViTriLapService viTriLap = new ViTriLapService(null) {
			@Override
			public Map<String, String> toaNhaCuaCanHo(Collection<String> maCanHo) {
				lanGoiToa.incrementAndGet();
				return maCanHo.stream().collect(java.util.stream.Collectors.toMap(m -> m, m -> "A"));
			}
		};
		CuTruDinhDanhService dinhDanh = new CuTruDinhDanhService(null) {
			@Override
			public Map<String, String> hoTenNvbqlTheoMa(Collection<String> maNvbql) {
				lanGoiNguoi.incrementAndGet();
				return Map.of("BQL00000001", "Trần BQL");
			}
		};
		HienThiDongHo hienThi = new HienThiDongHo(viTriLap, dinhDanh);
		List<DongHoDong> haiMuoiDong = IntStream.rangeClosed(1, 20)
			.mapToObj(i -> dongCanHo(String.format("DH%08d", i), String.format("A-%04d", i), "Đang hoạt động"))
			.toList();

		List<DongHoResponse> ketQua = hienThi.dung(haiMuoiDong, Map.of(), "2026-11", GocNhinDongHo.NHAN_VIEN);

		assertThat(ketQua).hasSize(20);
		assertThat(lanGoiToa.get()).isEqualTo(1);
		assertThat(lanGoiNguoi.get()).isEqualTo(1);
		assertThat(ketQua.getFirst().hoTenNguoiCapNhat()).isEqualTo("Trần BQL");
		assertThat(ketQua.getFirst().tinhTrangKy()).isEqualTo("Chưa ghi");
	}

	@Test
	void cuDanKhongGoiNguoiCapNhatVaChiThayTruongRutGon() {
		AtomicInteger lanGoiNguoi = new AtomicInteger();
		ViTriLapService viTriLap = new ViTriLapService(null) {
			@Override
			public Map<String, String> toaNhaCuaCanHo(Collection<String> maCanHo) {
				return Map.of("A-0201", "A");
			}
		};
		CuTruDinhDanhService dinhDanh = new CuTruDinhDanhService(null) {
			@Override
			public Map<String, String> hoTenNvbqlTheoMa(Collection<String> maNvbql) {
				lanGoiNguoi.incrementAndGet();
				return Map.of();
			}
		};
		HienThiDongHo hienThi = new HienThiDongHo(viTriLap, dinhDanh);

		List<DongHoResponse> kq = hienThi.dung(List.of(dongCanHo("DH00000001", "A-0201", "Đang hoạt động")), Map.of(),
				"2026-11", GocNhinDongHo.CU_DAN_CAN_HO);

		assertThat(lanGoiNguoi.get()).isZero();
		DongHoResponse d = kq.getFirst();
		assertThat(d.maToaNha()).isEqualTo("A");
		assertThat(d.chiSoGanNhat()).isNull();
		assertThat(d.tinhTrangKy()).isNull();
		assertThat(d.hoTenNguoiCapNhat()).isNull();
		assertThat(d.capNhatLuc()).isNull();
	}

	@Test
	void dongHoKhuVucVaDaNgungDienDungToaVaDeNullTinhTrangKy() {
		ViTriLapService viTriLap = new ViTriLapService(null) {
			@Override
			public Map<String, String> toaNhaCuaCanHo(Collection<String> maCanHo) {
				return Map.of();
			}
		};
		CuTruDinhDanhService dinhDanh = new CuTruDinhDanhService(null) {
			@Override
			public Map<String, String> hoTenNvbqlTheoMa(Collection<String> maNvbql) {
				return Map.of();
			}
		};
		HienThiDongHo hienThi = new HienThiDongHo(viTriLap, dinhDanh);
		DongHoDong khuVucNgung = new DongHoDong("DH00000009", null, "KV00000001", "Nước", "Sảnh", "Ngừng sử dụng", null,
				BigDecimal.ZERO, LocalDate.of(2026, 10, 1), BigDecimal.TEN, LocalDate.of(2026, 11, 1), "Hỏng", null,
				null, Instant.parse("2026-11-01T00:00:00Z"), BigDecimal.TEN, null, null);

		List<DongHoResponse> kq = hienThi.dung(List.of(khuVucNgung),
				Map.of("KV00000001", new KhuVucViTri("KV00000001", "Sảnh A", "A")), "2026-11", GocNhinDongHo.NHAN_VIEN);

		assertThat(kq.getFirst().tenKhuVuc()).isEqualTo("Sảnh A");
		assertThat(kq.getFirst().maToaNha()).isEqualTo("A");
		assertThat(kq.getFirst().tinhTrangKy()).isNull();
	}

	private static DongHoDong dongCanHo(String ma, String maCanHo, String trangThai) {
		return new DongHoDong(ma, maCanHo, null, "Điện", "Hộp kỹ thuật", trangThai, "S1", BigDecimal.ZERO,
				LocalDate.of(2026, 11, 1), null, null, null, null, "BQL00000001", Instant.parse("2026-11-01T00:00:00Z"),
				BigDecimal.ZERO, null, null);
	}

}
