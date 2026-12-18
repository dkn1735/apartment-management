package vn.edu.hust.chungcu.hotro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.auth.service.NhanVienToaNhaService;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.hotro.dto.ChiTietPhieuHoTro;
import vn.edu.hust.chungcu.hotro.dto.GuiPhieuHoTroRequest;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroGhi;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroQuery;

/**
 * Thứ tự kiểm, giá trị ghi và việc phát sự kiện email khi gửi phiếu (spec 0038, AC-1 đến
 * AC-4).
 */
class GuiPhieuHoTroServiceTest {

	private static final Instant LUC = Instant.parse("2026-11-16T01:00:00.123456789Z");

	private static final JsonMapper JSON = JsonMapper.builder().build();

	private final CuTruDinhDanhService dinhDanh = mock(CuTruDinhDanhService.class);

	private final NhanVienToaNhaService nhanVienToaNha = mock(NhanVienToaNhaService.class);

	private final PhieuHoTroGhi ghi = mock(PhieuHoTroGhi.class);

	private final PhieuHoTroQuery query = mock(PhieuHoTroQuery.class);

	private final TepDinhKemPhieuService tepDinhKem = mock(TepDinhKemPhieuService.class);

	private final ApplicationEventPublisher suKien = mock(ApplicationEventPublisher.class);

	private final GuiPhieuHoTroService service = new GuiPhieuHoTroService(this.dinhDanh, this.nhanVienToaNha, this.ghi,
			this.query, this.tepDinhKem, this.suKien, Clock.fixed(LUC, ZoneId.of("Asia/Ho_Chi_Minh")));

	// AC-1, AC-4
	@Test
	void ghiGiaTriMacDinhCatVeMicroGiayVaPhatSuKien() {
		chuanBi(List.of("bql@chungcu.test"));
		ArgumentCaptor<PhieuHoTroGhi.Moi> moi = ArgumentCaptor.forClass(PhieuHoTroGhi.Moi.class);

		this.service.gui(phamVi(), yeuCau("A-0101", "  Hỏng bóng đèn  "));

		verify(this.ghi).them(moi.capture(), eq(Instant.parse("2026-11-16T01:00:00.123456Z")), eq("ND00000007"));
		assertThat(moi.getValue().maCuDan()).isEqualTo("CD00000007");
		assertThat(moi.getValue().tieuDe()).isEqualTo("Hỏng bóng đèn");
		assertThat(moi.getValue().trangThai()).isEqualTo("Chờ tiếp nhận");
		assertThat(moi.getValue().mucDoUuTien()).isEqualTo("Trung bình");
		ArgumentCaptor<PhieuHoTroDaGui> phat = ArgumentCaptor.forClass(PhieuHoTroDaGui.class);
		verify(this.suKien).publishEvent(phat.capture());
		assertThat(phat.getValue().emailNguoiNhan()).containsExactly("bql@chungcu.test");
		assertThat(phat.getValue().maTicket()).isEqualTo("TK00000001");
	}

	// AC-4: tòa chưa có BQL thì không phát sự kiện
	@Test
	void toaChuaCoBqlKhongPhatSuKien() {
		chuanBi(List.of());

		this.service.gui(phamVi(), yeuCau("A-0101", "Hỏng bóng đèn"));

		verify(this.ghi).them(any(), any(), any());
		verify(this.suKien, never()).publishEvent(any(Object.class));
	}

	// AC-2 trước AC-3: đầu vào sai thì không kiểm phạm vi, không ghi
	@Test
	void dauVaoSaiTra400TruocKhiKiemPhamVi() {
		assertThatThrownBy(() -> this.service.gui(phamVi(), yeuCau("KHAC-0101", "x"))).isInstanceOfSatisfying(
				ApiException.class, (ex) -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
		verifyNoInteractions(this.ghi, this.suKien);
	}

	// AC-3
	@Test
	void canNgoaiPhamViTra404KhongGhi() {
		assertThatThrownBy(() -> this.service.gui(phamVi(), yeuCau("KHAC-0101", "Hỏng bóng đèn")))
			.isInstanceOfSatisfying(ApiException.class,
					(ex) -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
		verifyNoInteractions(this.ghi, this.suKien);
	}

	// AC-3: người gọi có vai trò CU_DAN nhưng không có dòng cu_dan vẫn trả 404
	@Test
	void khongCoHoSoCuDanTra404KhongGhi() {
		when(this.dinhDanh.maCuDanCua("ND00000007")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> this.service.gui(phamVi(), yeuCau("A-0101", "Hỏng bóng đèn"))).isInstanceOfSatisfying(
				ApiException.class, (ex) -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
		verifyNoInteractions(this.ghi, this.suKien);
	}

	private void chuanBi(List<String> emailBql) {
		when(this.dinhDanh.maCuDanCua("ND00000007")).thenReturn(Optional.of("CD00000007"));
		when(this.ghi.them(any(), any(), any())).thenReturn("TK00000001");
		when(this.query.chiTiet(eq("TK00000001"), any())).thenReturn(Optional.of(chiTiet()));
		when(this.tepDinhKem.kemTep(any())).thenAnswer(lan -> lan.getArgument(0));
		when(this.nhanVienToaNha.emailBqlHoatDongCuaToa("A")).thenReturn(emailBql);
	}

	private static ChiTietPhieuHoTro chiTiet() {
		return new ChiTietPhieuHoTro("TK00000001", "A-0101", "A", "Kỹ thuật", "Hỏng bóng đèn", "mô tả dài đủ", null,
				"Chờ tiếp nhận", "Trung bình", LUC, "Cư dân", null, null, null, null, null, null, List.of(), List.of());
	}

	private static PhamViTruyCap phamVi() {
		return new PhamViTruyCap("ND00000007", Set.of(VaiTro.CU_DAN), List.of(), List.of("A-0101"));
	}

	private static GuiPhieuHoTroRequest yeuCau(String maCanHo, String tieuDe) {
		JsonNode body = JSON.createObjectNode()
			.put("maCanHo", maCanHo)
			.put("phanLoaiSuCo", "Kỹ thuật")
			.put("tieuDe", tieuDe)
			.put("moTaChiTiet", "bóng đèn hành lang bị hỏng");
		return new GuiPhieuHoTroRequest(body.get("maCanHo"), body.get("phanLoaiSuCo"), body.get("tieuDe"),
				body.get("moTaChiTiet"), null, null);
	}

}
