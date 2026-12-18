package vn.edu.hust.chungcu.hotro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.hotro.dto.ChiTietPhieuHoTro;
import vn.edu.hust.chungcu.hotro.dto.TomTatPhieuHoTro;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroQuery;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroQuery.PhamViPhieu;

/**
 * Tra cứu chi tiết, danh sách và phạm vi kết hợp nhiều vai trò (spec 0038, AC-5 đến
 * AC-9).
 */
class TraCuuPhieuHoTroServiceTest {

	private static final Instant LUC = Instant.parse("2026-11-16T01:00:00Z");

	private final PhieuHoTroQuery query = mock(PhieuHoTroQuery.class);

	private final TepDinhKemPhieuService tepDinhKem = mock(TepDinhKemPhieuService.class);

	private final TraCuuPhieuHoTroService service = new TraCuuPhieuHoTroService(this.query, this.tepDinhKem);

	@BeforeEach
	void chuanBi() {
		when(this.tepDinhKem.kemTep(any())).thenAnswer(lan -> lan.getArgument(0));
	}

	// AC-7
	@Test
	void chiTietSaiDinhDangMaTicketTra404KhongTruyVan() {
		PhamViTruyCap phamVi = new PhamViTruyCap("ND00000007", Set.of(VaiTro.CU_DAN), List.of(), List.of("A-0101"));

		assertThatThrownBy(() -> this.service.chiTiet(phamVi, "TK-123")).isInstanceOfSatisfying(ApiException.class,
				(ex) -> {
					assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
					assertThat(ex.getErrorCode()).isEqualTo("NOT_FOUND");
				});
		verifyNoInteractions(this.query);
	}

	// AC-7: người vừa là cư dân vừa là BQL thấy hợp của hai phạm vi
	@Test
	void chiTietNguoiNhieuVaiTroTruyenCaCanVaToa() {
		PhamViTruyCap phamVi = new PhamViTruyCap("ND00000006", Set.of(VaiTro.CU_DAN, VaiTro.BAN_QUAN_LY), List.of("B"),
				List.of("A-0101"));
		ChiTietPhieuHoTro duKien = chiTiet();
		when(this.query.chiTiet(eq("TK00000001"), any())).thenReturn(Optional.of(duKien));

		ChiTietPhieuHoTro ketQua = this.service.chiTiet(phamVi, " tk00000001 ");

		assertThat(ketQua).isSameAs(duKien);
		ArgumentCaptor<PhamViPhieu> cap = ArgumentCaptor.forClass(PhamViPhieu.class);
		verify(this.query).chiTiet(eq("TK00000001"), cap.capture());
		assertThat(cap.getValue().maCanHo()).containsExactly("A-0101");
		assertThat(cap.getValue().maToaNha()).containsExactly("B");
	}

	// AC-7
	@Test
	void chiTietKhongCoTrongPhamViTra404() {
		PhamViTruyCap phamVi = new PhamViTruyCap("ND00000002", Set.of(VaiTro.BAN_QUAN_LY), List.of("A"),
				List.of("B-0101"));
		when(this.query.chiTiet(eq("TK00000099"), any())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> this.service.chiTiet(phamVi, "TK00000099")).isInstanceOfSatisfying(ApiException.class,
				(ex) -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
		ArgumentCaptor<PhamViPhieu> cap = ArgumentCaptor.forClass(PhamViPhieu.class);
		verify(this.query).chiTiet(eq("TK00000099"), cap.capture());
		assertThat(cap.getValue().maCanHo()).isEmpty();
		assertThat(cap.getValue().maToaNha()).containsExactly("A");
	}

	// AC-5: chuẩn hóa NFC trạng thái lọc và kiểm page/size
	@Test
	void danhSachChuanHoaTrangThaiVaTraTrang() {
		PhamViTruyCap phamVi = new PhamViTruyCap("ND00000007", Set.of(VaiTro.CU_DAN), List.of(),
				List.of("A-0101", "A-0201"));
		String trangThaiNfd = Normalizer.normalize("  Chờ tiếp nhận  ", Normalizer.Form.NFD);
		TomTatPhieuHoTro tomTat = new TomTatPhieuHoTro("TK00000001", "A-0101", "Kỹ thuật", "Hỏng đèn", "Chờ tiếp nhận",
				"Trung bình", LUC, "Nguyễn Văn A");
		when(this.query.dem(List.of("A-0101"), "Chờ tiếp nhận")).thenReturn(1L);
		when(this.query.trang(eq(List.of("A-0101")), eq("Chờ tiếp nhận"), any(TrangYeuCau.class)))
			.thenReturn(List.of(tomTat));

		PageResponse<TomTatPhieuHoTro> ketQua = this.service.danhSach(phamVi, "a-0101", trangThaiNfd, "1", "10");

		assertThat(ketQua.items()).containsExactly(tomTat);
		assertThat(ketQua.totalItems()).isEqualTo(1L);
	}

	// AC-5: trạng thái sai và page sai gom lỗi cùng lúc, không gọi query
	@Test
	void danhSachThamSoSaiTra400KhongTruyVan() {
		PhamViTruyCap phamVi = new PhamViTruyCap("ND00000007", Set.of(VaiTro.CU_DAN), List.of(), List.of("A-0101"));

		assertThatThrownBy(() -> this.service.danhSach(phamVi, "KHAC-0101", "Không hợp lệ", "0", "101"))
			.isInstanceOfSatisfying(ApiException.class, (ex) -> {
				assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
				assertThat(ex.getErrors()).extracting((e) -> e.field()).containsExactly("trangThai", "page", "size");
				assertThat(ex.getErrors().getFirst().message()).isEqualTo("Trạng thái không hợp lệ");
			});
		verifyNoInteractions(this.query);
	}

	// AC-5: lọc căn ngoài phạm vi trả 404
	@Test
	void danhSachLocCanNgoaiPhamViTra404() {
		PhamViTruyCap phamVi = new PhamViTruyCap("ND00000007", Set.of(VaiTro.CU_DAN), List.of(), List.of("A-0101"));

		assertThatThrownBy(() -> this.service.danhSach(phamVi, "B-0101", null, null, null)).isInstanceOfSatisfying(
				ApiException.class, (ex) -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
		verifyNoInteractions(this.query);
	}

	// AC-5a
	@Test
	void canCuaToiTraDungDanhSachCan() {
		PhamViTruyCap phamVi = new PhamViTruyCap("ND00000007", Set.of(VaiTro.CU_DAN), List.of(),
				List.of("A-0101", "B-0202"));

		assertThat(this.service.canCuaToi(phamVi)).containsExactly("A-0101", "B-0202");
	}

	private static ChiTietPhieuHoTro chiTiet() {
		return new ChiTietPhieuHoTro("TK00000001", "A-0101", "A", "Kỹ thuật", "Hỏng bóng đèn", "mô tả dài đủ", null,
				"Chờ tiếp nhận", "Trung bình", LUC, "Cư dân", null, null, null, null, null, null, List.of(), List.of());
	}

}
