package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.auth.dto.PhamVi;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.repository.PhanCongToaNhaRepository;
import vn.edu.hust.chungcu.canho.service.ToaNhaService;
import vn.edu.hust.chungcu.cutru.service.CuTruService;

/** Quy tắc phạm vi tòa của {@link PhamViTinhToan} (spec 0022, AC-1, AC-2). */
class PhamViTinhToanTest {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-15T17:30:00Z"),
			ZoneId.of("Asia/Ho_Chi_Minh"));

	ToaNhaService toaNha = mock(ToaNhaService.class);

	PhanCongToaNhaRepository phanCong = mock(PhanCongToaNhaRepository.class);

	CuTruService cuTru = mock(CuTruService.class);

	PhamViTinhToan tinhToan = new PhamViTinhToan(this.toaNha, this.phanCong, this.cuTru, CLOCK);

	@BeforeEach
	void setUp() {
		when(this.toaNha.danhSachMaToaNha()).thenReturn(List.of("A", "B", "C"));
		when(this.phanCong.maToaNhaCua("ND1")).thenReturn(List.of("A", "B"));
		when(this.phanCong.maToaNhaCua("ND2")).thenReturn(List.of());
	}

	@Test
	void chiBqlCoHaiToaDuocGanThiCoHaiToa() {
		assertThat(tinh("ND1", VaiTro.BAN_QUAN_LY).maToaNha()).containsExactly("A", "B");
	}

	@Test
	void kyThuatChuaGanThiRong() {
		assertThat(tinh("ND2", VaiTro.KY_THUAT).maToaNha()).isEmpty();
	}

	@Test
	void baoVeLayTuBangPhanCong() {
		assertThat(tinh("ND1", VaiTro.BAO_VE).maToaNha()).containsExactly("A", "B");
	}

	@Test
	void banQuanTriVaKeToanThayMoiToaKhongDocBangPhanCong() {
		assertThat(tinh("ND1", VaiTro.BAN_QUAN_TRI).maToaNha()).containsExactly("A", "B", "C");
		assertThat(tinh("ND1", VaiTro.KE_TOAN).maToaNha()).containsExactly("A", "B", "C");
		verify(this.phanCong, never()).maToaNhaCua(any());
	}

	@Test
	void keToanCongKyThuatThayMoiToa() {
		assertThat(tinh("ND2", VaiTro.KE_TOAN, VaiTro.KY_THUAT).maToaNha()).containsExactly("A", "B", "C");
	}

	@Test
	void adminCuDanVaKhongVaiTroKhongCoToa() {
		assertThat(tinh("ND1", VaiTro.QUAN_TRI_VIEN).maToaNha()).isEmpty();
		assertThat(tinh("ND1", VaiTro.CU_DAN).maToaNha()).isEmpty();
		assertThat(this.tinhToan.tinh("ND1", Set.of(), null).maToaNha()).isEmpty();
		verify(this.phanCong, never()).maToaNhaCua(any());
		verify(this.toaNha, never()).danhSachMaToaNha();
	}

	private PhamVi tinh(String maNguoiDung, VaiTro... vaiTro) {
		Set<VaiTro> tap = EnumSet.noneOf(VaiTro.class);
		tap.addAll(List.of(vaiTro));
		return this.tinhToan.tinh(maNguoiDung, tap, null);
	}

}
