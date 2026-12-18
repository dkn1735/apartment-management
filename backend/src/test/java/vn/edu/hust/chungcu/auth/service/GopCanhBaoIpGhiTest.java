package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.DotDenHan;
import vn.edu.hust.chungcu.auth.repository.DotGopCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.IpTrongDot;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery;

/** Đóng đợt gộp cảnh báo IP và nối đợt (spec 0041, AC-1, AC-7). */
@ExtendWith(OutputCaptureExtension.class)
class GopCanhBaoIpGhiTest {

	private static final Instant MO = Instant.parse("2026-12-09T01:00:00Z");

	private static final Instant HET = MO.plus(Duration.ofMinutes(5));

	private final CanhBaoIpRepository khoa = mock(CanhBaoIpRepository.class);

	private final DotGopCanhBaoIpRepository dotRepo = mock(DotGopCanhBaoIpRepository.class);

	private final VaiTroQuery vaiTroQuery = mock(VaiTroQuery.class);

	private final ApplicationEventPublisher suKien = mock(ApplicationEventPublisher.class);

	@Test
	void khongCoDotDenHanThiKhongDongGi() {
		when(this.dotRepo.dotDenHan(HET)).thenReturn(List.of());

		new GopCanhBaoIpGhi(this.khoa, this.dotRepo, this.vaiTroQuery, this.suKien, true).dongDot(HET);

		verify(this.khoa).khoaTran();
		verify(this.dotRepo, never()).thanhVien(any());
		verify(this.dotRepo, never()).dong(any(), any(), org.mockito.ArgumentMatchers.anyInt(),
				org.mockito.ArgumentMatchers.anyInt());
		verifyNoInteractions(this.vaiTroQuery, this.suKien);
	}

	@Test
	void dotTrongThiDongKhongNoiVaKhongDocNguoiNhan() {
		when(this.dotRepo.dotDenHan(HET))
			.thenReturn(List.of(new DotDenHan("DGIP00000001", MucCanhBaoIp.SAP_CHAN, MO, HET)));
		when(this.dotRepo.thanhVien("DGIP00000001")).thenReturn(List.of());

		new GopCanhBaoIpGhi(this.khoa, this.dotRepo, this.vaiTroQuery, this.suKien, true).dongDot(HET);

		verify(this.dotRepo).dong("DGIP00000001", HET, 0, 0);
		verify(this.dotRepo, never()).moDot(any(), any(), any());
		verifyNoInteractions(this.vaiTroQuery, this.suKien);
	}

	@Test
	void dotCoIpVaNguoiNhanKhiGopBatThiPhatSuKienVaNoiDot(CapturedOutput output) {
		List<IpTrongDot> thanhVien = List.of(new IpTrongDot(LoaiChanIp.DANG_NHAP, "198.51.100.1", 15, HET));
		when(this.dotRepo.dotDenHan(HET))
			.thenReturn(List.of(new DotDenHan("DGIP00000001", MucCanhBaoIp.SAP_CHAN, MO, HET)));
		when(this.dotRepo.thanhVien("DGIP00000001")).thenReturn(thanhVien);
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.SAP_CHAN)).thenReturn(List.of("a@chungcu.test"));

		new GopCanhBaoIpGhi(this.khoa, this.dotRepo, this.vaiTroQuery, this.suKien, true).dongDot(HET);

		verify(this.dotRepo).dong("DGIP00000001", HET, 1, 1);
		ArgumentCaptor<DotGopCanhBaoIpDaXep> captor = ArgumentCaptor.forClass(DotGopCanhBaoIpDaXep.class);
		verify(this.suKien).publishEvent(captor.capture());
		assertThat(captor.getValue().maDot()).isEqualTo("DGIP00000001");
		assertThat(captor.getValue().nguoiNhan()).containsExactly("a@chungcu.test");
		verify(this.dotRepo).moDot(MucCanhBaoIp.SAP_CHAN, HET, HET.plus(GopCanhBaoIpGhi.DO_DAI_DOT));
		assertThat(output.getAll())
			.contains("Đã xếp thư gộp cảnh báo IP: maDot=DGIP00000001, muc=SAP_CHAN, soIp=1, soNguoiNhan=1");
	}

	@Test
	void dotCoIpKhiGopTatThiDongVaGuiNhungKhongNoiDot() {
		List<IpTrongDot> thanhVien = List.of(new IpTrongDot(LoaiChanIp.DANG_NHAP, "198.51.100.1", 15, HET));
		when(this.dotRepo.dotDenHan(HET))
			.thenReturn(List.of(new DotDenHan("DGIP00000001", MucCanhBaoIp.SAP_CHAN, MO, HET)));
		when(this.dotRepo.thanhVien("DGIP00000001")).thenReturn(thanhVien);
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.SAP_CHAN)).thenReturn(List.of("a@chungcu.test"));

		new GopCanhBaoIpGhi(this.khoa, this.dotRepo, this.vaiTroQuery, this.suKien, false).dongDot(HET);

		verify(this.dotRepo).dong("DGIP00000001", HET, 1, 1);
		verify(this.suKien).publishEvent(any(DotGopCanhBaoIpDaXep.class));
		verify(this.dotRepo, never()).moDot(any(), any(), any());
	}

	@Test
	void dotCoIpNhungKhongCoNguoiNhanThiLogWarnVaVanNoiDot(CapturedOutput output) {
		List<IpTrongDot> thanhVien = List.of(new IpTrongDot(LoaiChanIp.DANG_NHAP, "198.51.100.1", 15, HET));
		when(this.dotRepo.dotDenHan(HET))
			.thenReturn(List.of(new DotDenHan("DGIP00000001", MucCanhBaoIp.SAP_CHAN, MO, HET)));
		when(this.dotRepo.thanhVien("DGIP00000001")).thenReturn(thanhVien);
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.SAP_CHAN)).thenReturn(List.of());

		new GopCanhBaoIpGhi(this.khoa, this.dotRepo, this.vaiTroQuery, this.suKien, true).dongDot(HET);

		verify(this.dotRepo).dong("DGIP00000001", HET, 1, 0);
		verifyNoInteractions(this.suKien);
		verify(this.dotRepo).moDot(MucCanhBaoIp.SAP_CHAN, HET, HET.plus(GopCanhBaoIpGhi.DO_DAI_DOT));
		assertThat(output.getAll())
			.contains("Thư gộp cảnh báo IP không có người nhận: maDot=DGIP00000001, muc=SAP_CHAN, soIp=1");
	}

}
