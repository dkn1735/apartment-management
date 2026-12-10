package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository.DongDanhDau;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery;

@ExtendWith(OutputCaptureExtension.class)
class CanhBaoIpGhiTest {

	private static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");

	private static final String IP = "203.0.113.7";

	private final CanhBaoIpRepository repository = mock(CanhBaoIpRepository.class);

	private final VaiTroQuery vaiTroQuery = mock(VaiTroQuery.class);

	private final ApplicationEventPublisher suKien = mock(ApplicationEventPublisher.class);

	private final CanhBaoIpGhi ghi = new CanhBaoIpGhi(this.repository, this.vaiTroQuery, this.suKien);

	@Test
	void khongCoNguoiNhanVanGhiLichSuVaPhatSuKien(CapturedOutput output) {
		when(this.repository.demDaGuiTu(NOW.minus(Duration.ofMinutes(60)))).thenReturn(0L);
		when(this.repository.danhDau(eq(LoaiChanIp.DANG_NHAP), eq(IP), eq(NOW), any()))
			.thenReturn(Optional.of(new DongDanhDau(15, NOW.minus(Duration.ofMinutes(1)))));
		when(this.vaiTroQuery.emailQuanTriVienHoatDong()).thenReturn(List.of());

		this.ghi.xepGui(LoaiChanIp.DANG_NHAP, IP, NOW);

		verify(this.repository).khoaTran();
		verify(this.repository).ghiDaGui(LoaiChanIp.DANG_NHAP, IP, NOW);
		ArgumentCaptor<CanhBaoIpDaXep> suKienCaptor = ArgumentCaptor.forClass(CanhBaoIpDaXep.class);
		verify(this.suKien).publishEvent(suKienCaptor.capture());
		assertThat(suKienCaptor.getValue().nguoiNhan()).isEmpty();
		assertThat(output.getAll()).contains("Cảnh báo IP sắp bị chặn không có người nhận",
				"Đã xếp cảnh báo IP sắp bị chặn: loai=DANG_NHAP, khoaIp=" + IP + ", soLan=15, soNguoiNhan=0");
	}

	@Test
	void tranDaDuThiKhongDanhDauHayPhatSuKien(CapturedOutput output) {
		when(this.repository.demDaGuiTu(NOW.minus(Duration.ofMinutes(60)))).thenReturn(10L);

		this.ghi.xepGui(LoaiChanIp.DANG_NHAP, IP, NOW);

		verify(this.repository).khoaTran();
		verify(this.repository).demDaGuiTu(NOW.minus(Duration.ofMinutes(60)));
		verify(this.repository, never()).danhDau(any(), any(), any(), any());
		verifyNoInteractions(this.vaiTroQuery, this.suKien);
		assertThat(output.getAll()).contains("Bỏ cảnh báo IP sắp bị chặn vì vượt trần");
	}

}
