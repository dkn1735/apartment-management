package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.TaiKhoanTomTat;
import vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.dto.VaiTroTaiKhoan;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery.DongTaiKhoan;
import vn.edu.hust.chungcu.auth.repository.ToaCuDanQuery;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;

/**
 * Trường {@code toaNha} của danh sách tốn đúng một truy vấn theo lô cho cả trang (spec
 * 0042, AC-8).
 */
class TaiKhoanTraCuuToaTest {

	@Test
	void toaNhaCuaCaTrangDocBangMotTruyVan() {
		TaiKhoanQuery query = mock(TaiKhoanQuery.class);
		ToaCuDanQuery toaCuDan = mock(ToaCuDanQuery.class);
		TaiKhoanPhamViService phamVi = mock(TaiKhoanPhamViService.class);
		DongTaiKhoan a = dong("ND00000020");
		DongTaiKhoan b = dong("ND00000021");
		when(phamVi.phamViToa(any(NguoiQuanLy.class))).thenReturn(PhamViToaTaiKhoan.TOAN_BO);
		when(query.dem(any())).thenReturn(2L);
		when(query.danhSach(any(), any())).thenReturn(List.of(a, b));
		when(query.vaiTroCua(anyCollection()))
			.thenReturn(Map.of("ND00000020", List.<VaiTroTaiKhoan>of(), "ND00000021", List.<VaiTroTaiKhoan>of()));
		when(toaCuDan.toaCua(anyCollection())).thenReturn(Map.of("ND00000020",
				List.of(new ToaNhaTomTat("A", "Tòa A"), new ToaNhaTomTat("B", "Tòa B")), "ND00000021", List.of()));
		TaiKhoanTraCuuService service = new TaiKhoanTraCuuService(query, phamVi, toaCuDan, Clock.systemUTC());

		PageResponse<TaiKhoanTomTat> trang = service.danhSach(
				new NguoiQuanLy("ND00000001", Set.of(VaiTro.QUAN_TRI_VIEN)), null, null, null, null, null, null, null,
				null);

		verify(toaCuDan, times(1)).toaCua(anyCollection());
		assertThat(trang.items().get(0).toaNha()).extracting(ToaNhaTomTat::maToaNha).containsExactly("A", "B");
		assertThat(trang.items().get(1).toaNha()).isEmpty();
	}

	// covers: AC-7
	@Test
	void danhSachBaoLoiKhiLocChuaCoHoSoKhongHopLeHoacTrungMaToaNha() {
		TaiKhoanTraCuuService service = new TaiKhoanTraCuuService(mock(TaiKhoanQuery.class),
				mock(TaiKhoanPhamViService.class), mock(ToaCuDanQuery.class), Clock.systemUTC());
		NguoiQuanLy admin = new NguoiQuanLy("ND00000001", Set.of(VaiTro.QUAN_TRI_VIEN));

		assertThatThrownBy(() -> service.danhSach(admin, null, null, null, null, null, null, null, "sai"))
			.isInstanceOfSatisfying(ApiException.class, (e) -> {
				assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
				assertThat(e.getErrorCode()).isEqualTo(ErrorCodes.VALIDATION_FAILED);
				assertThat(e.getErrors()).anyMatch((err) -> "chuaCoHoSo".equals(err.field()));
			});

		assertThatThrownBy(() -> service.danhSach(admin, null, null, null, null, null, null, "A", "true"))
			.isInstanceOfSatisfying(ApiException.class, (e) -> {
				assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
				assertThat(e.getErrorCode()).isEqualTo(ErrorCodes.VALIDATION_FAILED);
				assertThat(e.getErrors()).anyMatch((err) -> "chuaCoHoSo".equals(err.field()));
			});
	}

	// covers: AC-7
	@Test
	void danhSachTra404KhiBqlLocTheoToaNgoaiPhamVi() {
		TaiKhoanPhamViService phamVi = mock(TaiKhoanPhamViService.class);
		when(phamVi.phamViToa(any(NguoiQuanLy.class))).thenReturn(PhamViToaTaiKhoan.chiToa(List.of("A")));
		TaiKhoanTraCuuService service = new TaiKhoanTraCuuService(mock(TaiKhoanQuery.class), phamVi,
				mock(ToaCuDanQuery.class), Clock.systemUTC());
		NguoiQuanLy bql = new NguoiQuanLy("ND00000002", Set.of(VaiTro.BAN_QUAN_LY));

		assertThatThrownBy(() -> service.danhSach(bql, null, null, null, null, null, null, "B", null))
			.isInstanceOfSatisfying(ApiException.class, (e) -> {
				assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
				assertThat(e.getErrorCode()).isEqualTo(ErrorCodes.NOT_FOUND);
			});
	}

	static DongTaiKhoan dong(String ma) {
		return new DongTaiKhoan(ma, "Tên", "0900000000", "e@x.test", "Hoạt động", false, null, null,
				Instant.parse("2026-11-16T01:00:00Z"), Instant.parse("2026-11-16T01:00:00Z"), 0);
	}

}
