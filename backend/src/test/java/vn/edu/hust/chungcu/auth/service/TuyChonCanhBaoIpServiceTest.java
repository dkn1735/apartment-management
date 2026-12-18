package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.auth.dto.DoiTuyChonCanhBaoIpRequest;
import vn.edu.hust.chungcu.auth.dto.TuyChonCanhBaoIpResponse;
import vn.edu.hust.chungcu.auth.repository.TuyChonCanhBaoIp;
import vn.edu.hust.chungcu.auth.repository.TuyChonCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.TuyChonCanhBaoIpRepository.TongHopNguoiNhan;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/** Unit test cho {@link TuyChonCanhBaoIpService} (spec 0036, 0040). */
@ExtendWith(OutputCaptureExtension.class)
class TuyChonCanhBaoIpServiceTest {

	private final TuyChonCanhBaoIpRepository repository = mock(TuyChonCanhBaoIpRepository.class);

	private final NhatKyService nhatKy = mock(NhatKyService.class);

	private final TuyChonCanhBaoIpService service = new TuyChonCanhBaoIpService(this.repository, this.nhatKy);

	// AC-4, AC-12: mất vai trò quản trị thì trả 403 FORBIDDEN khi xem
	@Test
	void xemKhiKhongConQuyenTraForbidden() {
		when(this.repository.doc("ND00000001")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> this.service.xem("ND00000001")).isInstanceOf(ApiException.class).satisfies((ex) -> {
			ApiException api = (ApiException) ex;
			assertThat(api.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
			assertThat(api.getErrorCode()).isEqualTo(ErrorCodes.FORBIDDEN);
		});
	}

	// AC-5, AC-12: mất vai trò quản trị thì trả 403 FORBIDDEN khi đổi
	@Test
	void doiKhiKhongConQuyenTraForbidden() {
		when(this.repository.khoaVaDoc("ND00000001")).thenReturn(Optional.empty());

		assertThatThrownBy(() -> this.service.doi("ND00000001", new DoiTuyChonCanhBaoIpRequest(true, false, true)))
			.isInstanceOf(ApiException.class)
			.satisfies((ex) -> {
				ApiException api = (ApiException) ex;
				assertThat(api.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
				assertThat(api.getErrorCode()).isEqualTo(ErrorCodes.FORBIDDEN);
			});
		verifyNoInteractions(this.nhatKy);
	}

	// AC-5, AC-6: gửi lại đúng ba giá trị đang có thì không cập nhật và không ghi nhật ký
	@Test
	void doiGiongHetHienTaiKhongCapNhatKhongGhiNhatKy(CapturedOutput output) {
		TuyChonCanhBaoIp hienTai = new TuyChonCanhBaoIp(true, false, true);
		when(this.repository.khoaVaDoc("ND00000001")).thenReturn(Optional.of(hienTai));
		when(this.repository.tongHop("ND00000001")).thenReturn(new TongHopNguoiNhan(true, false, true, 1, 0, 1));

		TuyChonCanhBaoIpResponse ketQua = this.service.doi("ND00000001",
				new DoiTuyChonCanhBaoIpRequest(true, false, true));

		assertThat(ketQua.nhanTomTat()).isTrue();
		assertThat(ketQua.toiLaNguoiNhanTomTat()).isTrue();
		assertThat(ketQua.soNguoiKhacNhanTomTat()).isEqualTo(1);
		verify(this.repository, never()).capNhat(any(), any());
		verifyNoInteractions(this.nhatKy);
		assertThat(output.getAll()).doesNotContain("Đổi tùy chọn cảnh báo IP:");
	}

	// AC-6, AC-7: tắt tóm tắt khi còn người khác nhận thì ghi nhật ký, log INFO, không
	// WARN
	@Test
	void tatTomTatKhiConNguoiKhacNhanKhongLogWarn(CapturedOutput output) {
		TuyChonCanhBaoIp truoc = new TuyChonCanhBaoIp(true, false, true);
		when(this.repository.khoaVaDoc("ND00000001")).thenReturn(Optional.of(truoc));
		when(this.repository.tongHop("ND00000001")).thenReturn(new TongHopNguoiNhan(true, false, false, 1, 0, 1));

		TuyChonCanhBaoIpResponse ketQua = this.service.doi("ND00000001",
				new DoiTuyChonCanhBaoIpRequest(true, false, false));

		assertThat(ketQua.nhanTomTat()).isFalse();
		verify(this.repository).capNhat("ND00000001", new TuyChonCanhBaoIp(true, false, false));
		org.mockito.ArgumentCaptor<SuKienNhatKy> suKien = org.mockito.ArgumentCaptor.forClass(SuKienNhatKy.class);
		verify(this.nhatKy).ghi(suKien.capture());
		assertThat(suKien.getValue().loai()).isEqualTo(LoaiThaoTac.AUTH_DOI_TUY_CHON_CANH_BAO_IP);
		assertThat(suKien.getValue().chiTiet())
			.isEqualTo(new ChiTietTuyChonCanhBaoIp(truoc, new TuyChonCanhBaoIp(true, false, false)));
		assertThat(output.getAll()).contains(
				"Đổi tùy chọn cảnh báo IP: maNguoiDung=ND00000001, nhanSapChan=true, nhanDaChan=false, nhanTomTat=false")
			.doesNotContain("Không còn Quản trị viên nào nhận thư tóm tắt cảnh báo IP");
	}

	// AC-7: tắt tóm tắt cùng lúc với công tắc mức khi không còn người khác nhận thì log
	// WARN
	@Test
	void tatTomTatCungLucVoiCongTacMucKhiKhongConAiNhanThiLogWarn(CapturedOutput output) {
		when(this.repository.khoaVaDoc("ND00000001")).thenReturn(Optional.of(new TuyChonCanhBaoIp(true, false, true)));
		when(this.repository.tongHop("ND00000001")).thenReturn(new TongHopNguoiNhan(false, false, false, 1, 0, 0));

		this.service.doi("ND00000001", new DoiTuyChonCanhBaoIpRequest(false, false, false));

		assertThat(output.getAll())
			.contains("Không còn Quản trị viên nào nhận thư tóm tắt cảnh báo IP sau khi ND00000001 tắt")
			.doesNotContain("cảnh báo IP sắp bị chặn sau khi ND00000001 tắt");
	}

	// AC-7: tắt công tắc mức làm soKhacNhanTomTat = 0 nhưng nhanTomTat đã tắt sẵn thì
	// không log WARN tóm tắt
	@Test
	void tatCongTacMucKhiTomTatDaTatSanKhongLogWarnTomTat(CapturedOutput output) {
		when(this.repository.khoaVaDoc("ND00000001")).thenReturn(Optional.of(new TuyChonCanhBaoIp(true, false, false)));
		when(this.repository.tongHop("ND00000001")).thenReturn(new TongHopNguoiNhan(false, false, false, 0, 0, 0));

		this.service.doi("ND00000001", new DoiTuyChonCanhBaoIpRequest(false, false, false));

		assertThat(output.getAll())
			.contains("Không còn Quản trị viên nào nhận cảnh báo IP sắp bị chặn sau khi ND00000001 tắt")
			.doesNotContain("Không còn Quản trị viên nào nhận thư tóm tắt cảnh báo IP");
	}

}
