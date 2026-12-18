package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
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
import vn.edu.hust.chungcu.auth.repository.DotGopCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.DotMo;
import vn.edu.hust.chungcu.auth.repository.HangChoCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery;

@ExtendWith(OutputCaptureExtension.class)
class CanhBaoIpGhiTest {

	private static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");

	private static final String IP = "203.0.113.7";

	private final CanhBaoIpRepository repository = mock(CanhBaoIpRepository.class);

	private final HangChoCanhBaoIpRepository hangCho = mock(HangChoCanhBaoIpRepository.class);

	private final VaiTroQuery vaiTroQuery = mock(VaiTroQuery.class);

	private final ApplicationEventPublisher suKien = mock(ApplicationEventPublisher.class);

	private final CanhBaoIpGhi ghi = new CanhBaoIpGhi(this.repository, this.hangCho,
			mock(DotGopCanhBaoIpRepository.class), this.vaiTroQuery, this.suKien, false);

	@Test
	void khongCoNguoiNhanVanGhiLichSuVaPhatSuKien(CapturedOutput output) {
		when(this.repository.demDaGuiTu(MucCanhBaoIp.SAP_CHAN, NOW.minus(Duration.ofMinutes(60)))).thenReturn(0L);
		when(this.repository.danhDau(eq(LoaiChanIp.DANG_NHAP), eq(IP), eq(NOW), any()))
			.thenReturn(Optional.of(new DongDanhDau(15, NOW.minus(Duration.ofMinutes(1)))));
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.SAP_CHAN)).thenReturn(List.of());

		this.ghi.xepGui(LoaiChanIp.DANG_NHAP, IP, NOW);

		verify(this.repository).khoaTran();
		verify(this.repository).ghiDaGui(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, IP, NOW);
		ArgumentCaptor<CanhBaoIpDaXep> suKienCaptor = ArgumentCaptor.forClass(CanhBaoIpDaXep.class);
		verify(this.suKien).publishEvent(suKienCaptor.capture());
		assertThat(suKienCaptor.getValue().nguoiNhan()).isEmpty();
		assertThat(output.getAll()).contains("Cảnh báo IP sắp bị chặn không có người nhận",
				"Đã xếp cảnh báo IP sắp bị chặn: loai=DANG_NHAP, khoaIp=" + IP + ", soLan=15, soNguoiNhan=0");
	}

	@Test
	void tranDaDuThiKhongDanhDauHayPhatSuKien(CapturedOutput output) {
		when(this.repository.demDaGuiTu(MucCanhBaoIp.SAP_CHAN, NOW.minus(Duration.ofMinutes(60)))).thenReturn(10L);

		this.ghi.xepGui(LoaiChanIp.DANG_NHAP, IP, NOW);

		verify(this.repository).khoaTran();
		verify(this.repository).demDaGuiTu(MucCanhBaoIp.SAP_CHAN, NOW.minus(Duration.ofMinutes(60)));
		verify(this.repository, never()).danhDau(any(), any(), any(), any());
		verify(this.hangCho).ghiBiBo(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, IP, NOW);
		verifyNoInteractions(this.vaiTroQuery, this.suKien);
		assertThat(output.getAll()).contains("Bỏ cảnh báo IP sắp bị chặn vì vượt trần");
	}

	@Test
	void loiGhiDongChoSapChanThiKhongPhatSuKien() {
		when(this.repository.demDaGuiTu(MucCanhBaoIp.SAP_CHAN, NOW.minus(Duration.ofMinutes(60)))).thenReturn(10L);
		doThrow(new IllegalStateException("db loi")).when(this.hangCho)
			.ghiBiBo(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, IP, NOW);

		assertThatThrownBy(() -> this.ghi.xepGui(LoaiChanIp.DANG_NHAP, IP, NOW))
			.isInstanceOf(IllegalStateException.class);

		verify(this.hangCho).ghiBiBo(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, IP, NOW);
		verifyNoInteractions(this.suKien);
	}

	@Test
	void daChanKhongCoNguoiNhanThiKhongGhiHayPhatSuKien() {
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.DA_CHAN)).thenReturn(List.of());

		this.ghi.xepGuiDaChan(LoaiChanIp.DANG_NHAP, IP, NOW.plusSeconds(900), NOW);

		verify(this.repository, never()).khoaTran();
		verify(this.repository, never()).demDaGuiTu(any(), any());
		verify(this.repository, never()).ghiDaGui(any(), any(), any(), any());
		verifyNoInteractions(this.suKien);
	}

	@Test
	void daChanVuotTranThiKhongGhiHayPhatSuKien(CapturedOutput output) {
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.DA_CHAN)).thenReturn(List.of("admin@chungcu.test"));
		when(this.repository.demDaGuiTu(MucCanhBaoIp.DA_CHAN, NOW.minus(Duration.ofMinutes(60)))).thenReturn(10L);

		this.ghi.xepGuiDaChan(LoaiChanIp.DANG_NHAP, IP, NOW.plusSeconds(900), NOW);

		verify(this.repository).khoaTran();
		verify(this.repository).demDaGuiTu(MucCanhBaoIp.DA_CHAN, NOW.minus(Duration.ofMinutes(60)));
		verify(this.repository, never()).ghiDaGui(any(), any(), any(), any());
		verify(this.hangCho).ghiBiBo(MucCanhBaoIp.DA_CHAN, LoaiChanIp.DANG_NHAP, IP, NOW);
		verifyNoInteractions(this.suKien);
		assertThat(output.getAll()).contains("Bỏ cảnh báo IP đã bị chặn vì vượt trần");
	}

	@Test
	void daChanCoNguoiNhanThiGhiLichSuVaPhatSuKien() {
		List<String> nguoiNhan = List.of("admin@chungcu.test");
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.DA_CHAN)).thenReturn(nguoiNhan);
		when(this.repository.demDaGuiTu(MucCanhBaoIp.DA_CHAN, NOW.minus(Duration.ofMinutes(60)))).thenReturn(9L);

		this.ghi.xepGuiDaChan(LoaiChanIp.DANG_NHAP, IP, NOW.plusSeconds(900), NOW);

		verify(this.repository).khoaTran();
		verify(this.repository).demDaGuiTu(MucCanhBaoIp.DA_CHAN, NOW.minus(Duration.ofMinutes(60)));
		verify(this.repository).ghiDaGui(MucCanhBaoIp.DA_CHAN, LoaiChanIp.DANG_NHAP, IP, NOW);
		ArgumentCaptor<CanhBaoIpDaChan> suKienCaptor = ArgumentCaptor.forClass(CanhBaoIpDaChan.class);
		verify(this.suKien).publishEvent(suKienCaptor.capture());
		CanhBaoIpDaChan suKien = suKienCaptor.getValue();
		assertThat(suKien.loai()).isEqualTo(LoaiChanIp.DANG_NHAP);
		assertThat(suKien.khoaIp()).isEqualTo(IP);
		assertThat(suKien.chanDen()).isEqualTo(NOW.plusSeconds(900));
		assertThat(suKien.nguoiNhan()).isEqualTo(nguoiNhan);
	}

	// spec 0041, AC-3: công tắc gộp bật và chưa có đợt thì thư riêng mở đợt mới
	@Test
	void gopBatChuaCoDotThiThuRiengMoDot() {
		DotGopCanhBaoIpRepository dotRepo = mock(DotGopCanhBaoIpRepository.class);
		CanhBaoIpGhi ghiGop = new CanhBaoIpGhi(this.repository, this.hangCho, dotRepo, this.vaiTroQuery, this.suKien,
				true);
		when(dotRepo.timDotMo(MucCanhBaoIp.SAP_CHAN, NOW)).thenReturn(Optional.empty());
		when(this.repository.demDaGuiTu(MucCanhBaoIp.SAP_CHAN, NOW.minus(Duration.ofMinutes(60)))).thenReturn(0L);
		when(this.repository.danhDau(eq(LoaiChanIp.DANG_NHAP), eq(IP), eq(NOW), any()))
			.thenReturn(Optional.of(new DongDanhDau(15, NOW)));
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.SAP_CHAN)).thenReturn(List.of("a@chungcu.test"));

		ghiGop.xepGui(LoaiChanIp.DANG_NHAP, IP, NOW);

		verify(this.suKien).publishEvent(any(CanhBaoIpDaXep.class));
		verify(dotRepo).moDot(MucCanhBaoIp.SAP_CHAN, NOW, NOW.plus(GopCanhBaoIpGhi.DO_DAI_DOT));
	}

	// spec 0041, AC-4: đợt đang mở đã có thành viên thì không kiểm trần, vào đợt và rút
	// khỏi hàng chờ
	@Test
	void gopBatDotDaCoThanhVienThiKhongKiemTranVaVaoDot(CapturedOutput output) {
		DotGopCanhBaoIpRepository dotRepo = mock(DotGopCanhBaoIpRepository.class);
		CanhBaoIpGhi ghiGop = new CanhBaoIpGhi(this.repository, this.hangCho, dotRepo, this.vaiTroQuery, this.suKien,
				true);
		when(dotRepo.timDotMo(MucCanhBaoIp.SAP_CHAN, NOW)).thenReturn(Optional.of(new DotMo("DGIP00000001", 1)));
		when(this.repository.danhDau(eq(LoaiChanIp.DANG_NHAP), eq(IP), eq(NOW), any()))
			.thenReturn(Optional.of(new DongDanhDau(15, NOW)));
		when(dotRepo.ghiThanhVien(eq("DGIP00000001"), eq(MucCanhBaoIp.SAP_CHAN), eq(LoaiChanIp.DANG_NHAP), eq(IP),
				eq(15), any(), eq(NOW)))
			.thenReturn(1);

		ghiGop.xepGui(LoaiChanIp.DANG_NHAP, IP, NOW);

		verify(this.repository, never()).demDaGuiTu(any(), any());
		verify(this.hangCho).rutKhoi(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, IP);
		verifyNoInteractions(this.vaiTroQuery, this.suKien);
		assertThat(output.getAll()).contains("Đã thêm IP vào đợt gộp cảnh báo IP: maDot=DGIP00000001");
	}

	// spec 0041, AC-4: đợt đang mở trống nhưng trần đầy thì vào hàng chờ
	@Test
	void gopBatDotTrongVaTranDayThiVaoHangCho() {
		DotGopCanhBaoIpRepository dotRepo = mock(DotGopCanhBaoIpRepository.class);
		CanhBaoIpGhi ghiGop = new CanhBaoIpGhi(this.repository, this.hangCho, dotRepo, this.vaiTroQuery, this.suKien,
				true);
		when(dotRepo.timDotMo(MucCanhBaoIp.SAP_CHAN, NOW)).thenReturn(Optional.of(new DotMo("DGIP00000001", 0)));
		when(this.repository.demDaGuiTu(MucCanhBaoIp.SAP_CHAN, NOW.minus(Duration.ofMinutes(60)))).thenReturn(10L);

		ghiGop.xepGui(LoaiChanIp.DANG_NHAP, IP, NOW);

		verify(this.repository, never()).danhDau(any(), any(), any(), any());
		verify(this.hangCho).ghiBiBo(MucCanhBaoIp.SAP_CHAN, LoaiChanIp.DANG_NHAP, IP, NOW);
		verify(dotRepo, never()).ghiThanhVien(any(), any(), any(), any(), any(), any(), any());
	}

	// spec 0041, AC-5: mức đã chặn khi trùng thành viên trong đợt thì không log INFO thêm
	// mới
	@Test
	void gopBatDaChanTrungThanhVienThiKhongLogThemMoi(CapturedOutput output) {
		DotGopCanhBaoIpRepository dotRepo = mock(DotGopCanhBaoIpRepository.class);
		CanhBaoIpGhi ghiGop = new CanhBaoIpGhi(this.repository, this.hangCho, dotRepo, this.vaiTroQuery, this.suKien,
				true);
		when(this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.DA_CHAN)).thenReturn(List.of("a@chungcu.test"));
		when(dotRepo.timDotMo(MucCanhBaoIp.DA_CHAN, NOW)).thenReturn(Optional.of(new DotMo("DGIP00000002", 1)));
		when(dotRepo.ghiThanhVien("DGIP00000002", MucCanhBaoIp.DA_CHAN, LoaiChanIp.DANG_NHAP, IP, null,
				NOW.plusSeconds(900), NOW))
			.thenReturn(0);

		ghiGop.xepGuiDaChan(LoaiChanIp.DANG_NHAP, IP, NOW.plusSeconds(900), NOW);

		verifyNoInteractions(this.suKien);
		assertThat(output.getAll()).doesNotContain("Đã thêm IP vào đợt gộp cảnh báo IP");
	}

}
