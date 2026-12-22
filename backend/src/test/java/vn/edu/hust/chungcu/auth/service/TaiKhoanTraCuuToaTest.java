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
import vn.edu.hust.chungcu.auth.repository.ToaPhuTrachQuery;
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
		ToaPhuTrachQuery toaPhuTrach = mock(ToaPhuTrachQuery.class);
		when(toaPhuTrach.toaCua(anyCollection())).thenReturn(Map.of("ND00000020", List.of(), "ND00000021", List.of()));
		TaiKhoanTraCuuService service = new TaiKhoanTraCuuService(query, phamVi, toaCuDan, toaPhuTrach,
				Clock.systemUTC());

		PageResponse<TaiKhoanTomTat> trang = service.danhSach(
				new NguoiQuanLy("ND00000001", Set.of(VaiTro.QUAN_TRI_VIEN)), null, null, null, null, null, null, null,
				null, null, null);

		verify(toaCuDan, times(1)).toaCua(anyCollection());
		assertThat(trang.items().get(0).toaNha()).extracting(ToaNhaTomTat::maToaNha).containsExactly("A", "B");
		assertThat(trang.items().get(1).toaNha()).isEmpty();
	}

	// covers: AC-7
	@Test
	void danhSachBaoLoiKhiLocChuaCoHoSoKhongHopLeHoacTrungMaToaNha() {
		TaiKhoanTraCuuService service = new TaiKhoanTraCuuService(mock(TaiKhoanQuery.class),
				mock(TaiKhoanPhamViService.class), mock(ToaCuDanQuery.class), mock(ToaPhuTrachQuery.class),
				Clock.systemUTC());
		NguoiQuanLy admin = new NguoiQuanLy("ND00000001", Set.of(VaiTro.QUAN_TRI_VIEN));

		assertThatThrownBy(() -> service.danhSach(admin, null, null, null, null, null, null, null, "sai", null, null))
			.isInstanceOfSatisfying(ApiException.class, (e) -> {
				assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
				assertThat(e.getErrorCode()).isEqualTo(ErrorCodes.VALIDATION_FAILED);
				assertThat(e.getErrors()).anyMatch((err) -> "chuaCoHoSo".equals(err.field()));
			});

		assertThatThrownBy(() -> service.danhSach(admin, null, null, null, null, null, null, "A", "true", null, null))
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
				mock(ToaCuDanQuery.class), mock(ToaPhuTrachQuery.class), Clock.systemUTC());
		NguoiQuanLy bql = new NguoiQuanLy("ND00000002", Set.of(VaiTro.BAN_QUAN_LY));

		assertThatThrownBy(() -> service.danhSach(bql, null, null, null, null, null, null, "B", null, null, null))
			.isInstanceOfSatisfying(ApiException.class, (e) -> {
				assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
				assertThat(e.getErrorCode()).isEqualTo(ErrorCodes.NOT_FOUND);
			});
	}

	// covers: spec 0044 AC-4: một truy vấn phân công cho cả trang, chuaGanToa theo vai
	// trò theo tòa và phân công
	@Test
	void toaPhuTrachDocTheoLoVaChuaGanToaTheoVaiTroTheoToa() {
		TaiKhoanQuery query = mock(TaiKhoanQuery.class);
		ToaCuDanQuery toaCuDan = mock(ToaCuDanQuery.class);
		ToaPhuTrachQuery toaPhuTrach = mock(ToaPhuTrachQuery.class);
		TaiKhoanPhamViService phamVi = mock(TaiKhoanPhamViService.class);
		List<String> ma = List.of("ND00000030", "ND00000031", "ND00000032", "ND00000033");
		when(phamVi.phamViToa(any(NguoiQuanLy.class))).thenReturn(PhamViToaTaiKhoan.TOAN_BO);
		when(query.dem(any())).thenReturn(4L);
		when(query.danhSach(any(), any())).thenReturn(ma.stream().map(TaiKhoanTraCuuToaTest::dong).toList());
		when(query.vaiTroCua(anyCollection())).thenReturn(Map.of("ND00000030", List.of(vaiTro(VaiTro.BAN_QUAN_LY)),
				"ND00000031", List.of(vaiTro(VaiTro.KY_THUAT)), "ND00000032", List.of(vaiTro(VaiTro.KE_TOAN)),
				"ND00000033", List.of(vaiTro(VaiTro.QUAN_TRI_VIEN), vaiTro(VaiTro.BAO_VE))));
		when(toaCuDan.toaCua(anyCollection())).thenReturn(Map.of("ND00000030", List.of(), "ND00000031", List.of(),
				"ND00000032", List.of(), "ND00000033", List.of()));
		when(toaPhuTrach.toaCua(anyCollection())).thenReturn(Map.of("ND00000030", List.of(), "ND00000031",
				List.of(new ToaNhaTomTat("B", "Tòa Ánh Dương"), new ToaNhaTomTat("A", "Tòa Bình Minh")), "ND00000032",
				List.of(), "ND00000033", List.of()));
		TaiKhoanTraCuuService service = new TaiKhoanTraCuuService(query, phamVi, toaCuDan, toaPhuTrach,
				Clock.systemUTC());

		List<TaiKhoanTomTat> items = service
			.danhSach(new NguoiQuanLy("ND00000001", Set.of(VaiTro.QUAN_TRI_VIEN)), null, null, null, null, null, null,
					null, null, null, null)
			.items();

		verify(toaPhuTrach, times(1)).toaCua(anyCollection());
		assertThat(items).extracting(TaiKhoanTomTat::chuaGanToa).containsExactly(true, false, false, true);
		assertThat(items.get(1).toaNhaPhuTrach()).extracting(ToaNhaTomTat::maToaNha).containsExactly("B", "A");
		assertThat(items.get(0).toaNhaPhuTrach()).isEmpty();
	}

	// covers: spec 0044 AC-2: giá trị sai, loại trừ với maToaNhaPhuTrach, thứ tự sau
	// chuaCoHoSo
	@Test
	void danhSachBaoLoiKhiLocChuaPhanCongToaKhongHopLeHoacTrungToaPhuTrach() {
		TaiKhoanTraCuuService service = new TaiKhoanTraCuuService(mock(TaiKhoanQuery.class),
				mock(TaiKhoanPhamViService.class), mock(ToaCuDanQuery.class), mock(ToaPhuTrachQuery.class),
				Clock.systemUTC());
		NguoiQuanLy admin = new NguoiQuanLy("ND00000001", Set.of(VaiTro.QUAN_TRI_VIEN));

		assertThatThrownBy(() -> service.danhSach(admin, null, null, null, null, null, null, null, "x", null, "y"))
			.isInstanceOfSatisfying(ApiException.class, (e) -> {
				assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
				assertThat(e.getErrors()).extracting((err) -> err.field() + ":" + err.message())
					.containsExactly("chuaCoHoSo:Giá trị lọc không hợp lệ", "chuaPhanCongToa:Giá trị lọc không hợp lệ");
			});

		assertThatThrownBy(() -> service.danhSach(admin, null, null, null, null, null, null, null, null, " A ", "true"))
			.isInstanceOfSatisfying(ApiException.class,
					(e) -> assertThat(e.getErrors()).extracting((err) -> err.field() + ":" + err.message())
						.containsExactly(
								"chuaPhanCongToa:Không lọc cùng lúc theo tòa phụ trách và theo chưa được gán tòa"));
	}

	static VaiTroTaiKhoan vaiTro(VaiTro v) {
		return new VaiTroTaiKhoan(v, "X", null, null, null, null, null, null, null, null);
	}

	static DongTaiKhoan dong(String ma) {
		return new DongTaiKhoan(ma, "Tên", "0900000000", "e@x.test", "Hoạt động", false, null, null,
				Instant.parse("2026-11-16T01:00:00Z"), Instant.parse("2026-11-16T01:00:00Z"), 0);
	}

}
