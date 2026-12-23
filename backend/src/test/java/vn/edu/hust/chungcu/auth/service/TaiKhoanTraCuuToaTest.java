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
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.TaiKhoanTomTat;
import vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.dto.VaiTroTaiKhoan;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery.BoLocTaiKhoan;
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
				null, null, null, null);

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

		assertThatThrownBy(
				() -> service.danhSach(admin, null, null, null, null, null, null, null, "sai", null, null, null))
			.isInstanceOfSatisfying(ApiException.class, (e) -> {
				assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
				assertThat(e.getErrorCode()).isEqualTo(ErrorCodes.VALIDATION_FAILED);
				assertThat(e.getErrors()).anyMatch((err) -> "chuaCoHoSo".equals(err.field()));
			});

		assertThatThrownBy(
				() -> service.danhSach(admin, null, null, null, null, null, null, "A", "true", null, null, null))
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

		assertThatThrownBy(() -> service.danhSach(bql, null, null, null, null, null, null, "B", null, null, null, null))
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
					null, null, null, null, null)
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

		assertThatThrownBy(
				() -> service.danhSach(admin, null, null, null, null, null, null, null, "x", null, "y", null))
			.isInstanceOfSatisfying(ApiException.class, (e) -> {
				assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
				assertThat(e.getErrors()).extracting((err) -> err.field() + ":" + err.message())
					.containsExactly("chuaCoHoSo:Giá trị lọc không hợp lệ", "chuaPhanCongToa:Giá trị lọc không hợp lệ");
			});

		assertThatThrownBy(
				() -> service.danhSach(admin, null, null, null, null, null, null, null, null, " A ", "true", null))
			.isInstanceOfSatisfying(ApiException.class,
					(e) -> assertThat(e.getErrors()).extracting((err) -> err.field() + ":" + err.message())
						.containsExactly(
								"chuaPhanCongToa:Không lọc cùng lúc theo tòa phụ trách và theo chưa được gán tòa"));
	}

	// covers: AC-1, AC-6: mốc tính từ Clock (không phải giờ máy), Admin thì không có mốc
	@Test
	void mocCuDanCuTinhTuClockVaAdminKhongCoMoc() {
		// 18:00 UTC ngày 31/12 đã sang 01/01 ở múi giờ Việt Nam
		Clock clock = Clock.fixed(Instant.parse("2026-12-31T18:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
		TaiKhoanQuery query = query();

		dich(query, clock).danhSach(new NguoiQuanLy("ND00000002", Set.of(VaiTro.BAN_QUAN_LY)), null, null, null, null,
				null, null, null, null, null, null, null);
		assertThat(boLoc(query).mocCuDanCu()).isEqualTo(LocalDate.of(2027, 1, 1).minusDays(90));

		TaiKhoanQuery choAdmin = query();
		dich(choAdmin, clock).danhSach(new NguoiQuanLy("ND00000001", Set.of(VaiTro.QUAN_TRI_VIEN)), null, null, null,
				null, null, null, null, null, null, null, null);
		assertThat(boLoc(choAdmin).mocCuDanCu()).isNull();

		TaiKhoanQuery adminKiemBql = query();
		dich(adminKiemBql, clock).danhSach(
				new NguoiQuanLy("ND00000001", Set.of(VaiTro.QUAN_TRI_VIEN, VaiTro.BAN_QUAN_LY)), null, null, null, null,
				null, null, null, null, null, null, null);
		assertThat(boLoc(adminKiemBql).mocCuDanCu()).isNull();
	}

	// covers: AC-5: true, false, rỗng và vắng
	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "false", "true" })
	void hienCuDanCuHopLeKhongBao400(String giaTri) {
		TaiKhoanQuery query = query();
		Clock clock = Clock.fixed(Instant.parse("2026-12-23T03:00:00Z"), ZoneOffset.UTC);

		dich(query, clock).danhSach(new NguoiQuanLy("ND00000002", Set.of(VaiTro.BAN_QUAN_LY)), null, null, null, null,
				null, null, null, null, null, null, giaTri);

		LocalDate ky = "true".equals(giaTri) ? null : LocalDate.of(2026, 9, 24);
		assertThat(boLoc(query).mocCuDanCu()).isEqualTo(ky);
	}

	// covers: AC-5, AC-6: chỉ đúng chữ thường mới hợp lệ, Admin cũng bị kiểm
	@ParameterizedTest
	@ValueSource(strings = { "TRUE", "True", "1", "yes", " true" })
	void hienCuDanCuSaiLa400(String giaTri) {
		Clock clock = Clock.fixed(Instant.parse("2026-12-23T03:00:00Z"), ZoneOffset.UTC);
		for (VaiTro vaiTro : List.of(VaiTro.BAN_QUAN_LY, VaiTro.QUAN_TRI_VIEN)) {
			NguoiQuanLy nguoi = new NguoiQuanLy("ND00000002", Set.of(vaiTro));
			assertThatThrownBy(() -> dich(query(), clock).danhSach(nguoi, null, null, null, null, null, null, null,
					null, null, null, giaTri))
				.isInstanceOfSatisfying(ApiException.class, (e) -> {
					assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(e.getErrors()).extracting((err) -> err.field() + ":" + err.message())
						.containsExactly("hienCuDanCu:Giá trị lọc không hợp lệ");
				});
		}
	}

	private static TaiKhoanQuery query() {
		TaiKhoanQuery query = mock(TaiKhoanQuery.class);
		when(query.dem(any())).thenReturn(0L);
		return query;
	}

	private static TaiKhoanTraCuuService dich(TaiKhoanQuery query, Clock clock) {
		TaiKhoanPhamViService phamVi = mock(TaiKhoanPhamViService.class);
		when(phamVi.phamViToa(any(NguoiQuanLy.class))).thenReturn(PhamViToaTaiKhoan.TOAN_BO);
		return new TaiKhoanTraCuuService(query, phamVi, mock(ToaCuDanQuery.class), mock(ToaPhuTrachQuery.class), clock);
	}

	private static BoLocTaiKhoan boLoc(TaiKhoanQuery query) {
		ArgumentCaptor<BoLocTaiKhoan> bat = ArgumentCaptor.forClass(BoLocTaiKhoan.class);
		verify(query).dem(bat.capture());
		return bat.getValue();
	}

	static VaiTroTaiKhoan vaiTro(VaiTro v) {
		return new VaiTroTaiKhoan(v, "X", null, null, null, null, null, null, null, null);
	}

	static DongTaiKhoan dong(String ma) {
		return new DongTaiKhoan(ma, "Tên", "0900000000", "e@x.test", "Hoạt động", false, null, null,
				Instant.parse("2026-11-16T01:00:00Z"), Instant.parse("2026-11-16T01:00:00Z"), 0);
	}

}
