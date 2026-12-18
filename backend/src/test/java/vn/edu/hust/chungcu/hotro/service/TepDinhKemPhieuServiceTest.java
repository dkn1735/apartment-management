package vn.edu.hust.chungcu.hotro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.TepService;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroGhi;
import vn.edu.hust.chungcu.hotro.repository.TepPhieuHoTroQuery;

/** Thứ tự gắn, gom mã hỏng và thứ tự nối bảng (spec 0039, AC-8, AC-9). */
class TepDinhKemPhieuServiceTest {

	private final TepService tep = mock(TepService.class);

	private final PhieuHoTroGhi ghi = mock(PhieuHoTroGhi.class);

	private final TepDinhKemPhieuService service = new TepDinhKemPhieuService(this.tep, this.ghi,
			mock(TepPhieuHoTroQuery.class));

	// AC-8, AC-9: gắn theo mã tăng dần, nối theo thứ tự mảng gốc
	@Test
	void ganTangDanNoiTheoThuTuGoc() {
		when(this.tep.ganNeuDuoc(any(), eq(MucDichTep.MINH_CHUNG_SU_CO), eq("ND1"))).thenReturn(true);

		this.service.ganVaNoi("TK00000001", List.of("TLT00000009", "TLT00000002", "TLT00000005"), "ND1");

		InOrder thuTu = inOrder(this.tep, this.ghi);
		thuTu.verify(this.tep).ganNeuDuoc("TLT00000002", MucDichTep.MINH_CHUNG_SU_CO, "ND1");
		thuTu.verify(this.tep).ganNeuDuoc("TLT00000005", MucDichTep.MINH_CHUNG_SU_CO, "ND1");
		thuTu.verify(this.tep).ganNeuDuoc("TLT00000009", MucDichTep.MINH_CHUNG_SU_CO, "ND1");
		thuTu.verify(this.ghi).themTepDinhKem("TK00000001", "TLT00000009", "Ảnh hiện trạng sự cố");
		thuTu.verify(this.ghi).themTepDinhKem("TK00000001", "TLT00000002", "Ảnh hiện trạng sự cố");
		thuTu.verify(this.ghi).themTepDinhKem("TK00000001", "TLT00000005", "Ảnh hiện trạng sự cố");
	}

	// AC-8: gom mọi mã hỏng theo chỉ số gốc, không chèn gì
	@Test
	void maHongBaoTheoChiSoGocVaKhongNoi() {
		when(this.tep.ganNeuDuoc(any(), any(), any())).thenReturn(true);
		when(this.tep.ganNeuDuoc(eq("TLT00000009"), any(), any())).thenReturn(false);
		when(this.tep.ganNeuDuoc(eq("TLT00000002"), any(), any())).thenReturn(false);

		assertThatThrownBy(
				() -> this.service.ganVaNoi("TK00000001", List.of("TLT00000009", "TLT00000005", "TLT00000002"), "ND1"))
			.isInstanceOfSatisfying(ApiException.class, ex -> {
				assertThat(ex.getStatus().value()).isEqualTo(422);
				assertThat(ex.getErrorCode()).isEqualTo("TEP_KHONG_GAN_DUOC");
				assertThat(ex.getErrors()).extracting(e -> e.field())
					.containsExactly("maTepDinhKem[0]", "maTepDinhKem[2]");
			});
		verify(this.ghi, never()).themTepDinhKem(any(), any(), any());
	}

	// AC-7: không có tệp thì không đụng tới kho
	@Test
	void khongCoMaThiKhongLamGi() {
		this.service.ganVaNoi("TK00000001", List.of(), "ND1");

		verify(this.tep, never()).ganNeuDuoc(any(), any(), any());
	}

}
