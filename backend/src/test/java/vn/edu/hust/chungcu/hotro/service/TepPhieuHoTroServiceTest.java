package vn.edu.hust.chungcu.hotro.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.NoiDungTep;
import vn.edu.hust.chungcu.common.tep.TepDaTaiLen;
import vn.edu.hust.chungcu.common.tep.TepService;
import vn.edu.hust.chungcu.hotro.repository.TepPhieuHoTroQuery;
import vn.edu.hust.chungcu.hotro.service.TepPhieuHoTroService.TepXem;

/**
 * Unit test cho {@link TepPhieuHoTroService}: kiểm chỗ trống, tải lên, bỏ tệp và xem tệp
 * theo phạm vi (spec 0039, AC-4, AC-5, AC-6a, AC-11).
 */
class TepPhieuHoTroServiceTest {

	private static final PhamViTruyCap CU_DAN = new PhamViTruyCap("ND00000007", Set.of(VaiTro.CU_DAN), List.of(),
			List.of("A-0101"));

	private final TepService tep = mock(TepService.class);

	private final TepPhieuHoTroQuery query = mock(TepPhieuHoTroQuery.class);

	private final PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);

	private final TepPhieuHoTroService service = new TepPhieuHoTroService(this.tep, this.query, this.txManager);

	// covers: AC-6a
	@Test
	void kiemConChoTaiGoiKhoTheoMucDichVaNguoiDung() {
		this.service.kiemConChoTai(CU_DAN);

		verify(this.tep).kiemConChoTai(MucDichTep.MINH_CHUNG_SU_CO, "ND00000007");
	}

	// covers: AC-5
	@Test
	void taiLenGoiKhoVoiMucDichMinhChungSuCo() {
		InputStream luong = new ByteArrayInputStream(new byte[] { 1, 2, 3 });
		TepDaTaiLen ketQua = new TepDaTaiLen("TLT00000001", "image/jpeg", 3, Instant.parse("2026-12-19T00:00:00Z"));
		when(this.tep.taiLen(MucDichTep.MINH_CHUNG_SU_CO, "anh.jpg", luong, "ND00000007")).thenReturn(ketQua);

		assertThat(this.service.taiLen(CU_DAN, "anh.jpg", luong)).isEqualTo(ketQua);
	}

	// covers: AC-4
	@Test
	void boTepChuaGanSaiDangTra404VaDungDangThiXoa() {
		assertThatThrownBy(() -> this.service.boTepChuaGan(CU_DAN, "TEP00000001")).isInstanceOfSatisfying(
				ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
		verifyNoInteractions(this.tep);

		this.service.boTepChuaGan(CU_DAN, "TLT00000001");
		verify(this.tep).xoaChuaGanCuaToi("TLT00000001", MucDichTep.MINH_CHUNG_SU_CO, "ND00000007");
	}

	// covers: AC-11
	@Test
	void xemSaiDangMaTra404KhongTruyVanDb() {
		assertThatThrownBy(() -> this.service.xem(CU_DAN, "SAI", "TEP00000001")).isInstanceOfSatisfying(
				ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
		assertThatThrownBy(() -> this.service.xem(CU_DAN, "TK00000001", "TLT00000001")).isInstanceOfSatisfying(
				ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
		verifyNoInteractions(this.query, this.tep);
	}

	// covers: AC-11
	@Test
	void xemNgoaiPhamViTra404() {
		when(this.txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
		when(this.query.maTepLuuTru(eq("TK00000001"), eq("TEP00000001"), any())).thenReturn(Optional.empty());

		assertThatThrownBy(() -> this.service.xem(CU_DAN, "TK00000001", "TEP00000001")).isInstanceOfSatisfying(
				ApiException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
		verifyNoInteractions(this.tep);
	}

	// covers: AC-10, AC-11
	@Test
	void xemHopLeMoNoiDungSauTransactionDoc() {
		when(this.txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
		when(this.query.maTepLuuTru(eq("TK00000001"), eq("TEP00000001"), any())).thenReturn(Optional.of("TLT00000009"));
		NoiDungTep noiDung = new NoiDungTep("TLT00000009", "video/mp4", 3L,
				new ByteArrayResource(new byte[] { 1, 2, 3 }));
		when(this.tep.moNoiDung("TLT00000009")).thenReturn(noiDung);

		TepXem ketQua = this.service.xem(CU_DAN, "TK00000001", "TEP00000001");

		assertThat(ketQua.maTep()).isEqualTo("TEP00000001");
		assertThat(ketQua.noiDung()).isEqualTo(noiDung);
	}

}
