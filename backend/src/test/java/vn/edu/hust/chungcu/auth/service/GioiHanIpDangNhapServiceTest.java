package vn.edu.hust.chungcu.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.auth.repository.GioiHanIpRepository;
import vn.edu.hust.chungcu.auth.repository.KetQuaGiuLuot;

/** Logic giữ và hoàn lượt đăng nhập theo IP (spec 0030, AC-1 đến AC-3). */
class GioiHanIpDangNhapServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-09T12:00:00Z");

	private final GioiHanIpRepository repository = mock(GioiHanIpRepository.class);

	private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

	private final GioiHanIpDangNhapService service = new GioiHanIpDangNhapService(this.repository, this.clock);

	@Test
	void chuaCoKetQuaThiTraLuotThuong() {
		when(this.repository.giuLuot(eq("203.0.113.7"), eq(NOW), eq(20), eq(Duration.ofMinutes(15))))
			.thenReturn(Optional.empty());

		GioiHanIpDangNhapService.LuotIp ketQua = this.service.giuLuot("203.0.113.7", NOW);

		assertThat(ketQua.luot()).isInstanceOf(LuotThu.LuotThuong.class);
		assertThat(ketQua.lanSaiCu()).isNull();
	}

	@Test
	void ketQuaDangKhoaThiTraMocKhoaCu() {
		Instant khoaCu = NOW.plus(Duration.ofMinutes(10));
		when(this.repository.giuLuot(eq("203.0.113.7"), eq(NOW), eq(20), eq(Duration.ofMinutes(15))))
			.thenReturn(Optional.of(new KetQuaGiuLuot(khoaCu, null, NOW.minusSeconds(30))));

		GioiHanIpDangNhapService.LuotIp ketQua = this.service.giuLuot("203.0.113.7", NOW);

		assertThat(ketQua.luot()).isEqualTo(new LuotThu.DangKhoa(khoaCu));
		assertThat(ketQua.lanSaiCu()).isEqualTo(NOW.minusSeconds(30));
	}

	@Test
	void luotCuoiThiTraLuotCanHoanKhiMatKhauKhop() {
		Instant lanSaiCu = NOW.minusSeconds(30);
		when(this.repository.giuLuot(eq("203.0.113.7"), eq(NOW), eq(20), eq(Duration.ofMinutes(15))))
			.thenReturn(Optional.of(new KetQuaGiuLuot(null, true, lanSaiCu)));

		GioiHanIpDangNhapService.LuotIp ketQua = this.service.giuLuot("203.0.113.7", NOW);

		assertThat(ketQua.luot()).isEqualTo(new LuotThu.LuotCuoi(NOW.plus(Duration.ofMinutes(15))));
		assertThat(ketQua.lanSaiCu()).isEqualTo(lanSaiCu);

		this.service.hoanLuot("203.0.113.7", ketQua, NOW);
		verify(this.repository).hoanLuotDatChan("203.0.113.7", 20, lanSaiCu, NOW.plus(Duration.ofMinutes(15)));
	}

	@Test
	void luotThuongHoanLuotBangLanSaiTruoc() {
		Instant lanSaiCu = NOW.minusSeconds(30);
		GioiHanIpDangNhapService.LuotIp luot = new GioiHanIpDangNhapService.LuotIp(new LuotThu.LuotThuong(), lanSaiCu);

		this.service.hoanLuot("203.0.113.7", luot, NOW);

		verify(this.repository).hoanLuotThuong("203.0.113.7", lanSaiCu, NOW);
	}

	@Test
	void luotDangKhoaKhongHoanGi() {
		GioiHanIpDangNhapService.LuotIp luot = new GioiHanIpDangNhapService.LuotIp(
				new LuotThu.DangKhoa(NOW.plus(Duration.ofMinutes(10))), NOW);

		verifyNoInteractions(this.repository);
		this.service.hoanLuot("203.0.113.7", luot, NOW);

		assertThat(luot.luot()).isInstanceOf(LuotThu.DangKhoa.class);
	}

	@Test
	void donDepDungMocHetHan() {
		when(this.repository.xoaHetTacDung(any(Instant.class), eq(NOW))).thenReturn(3);

		assertThat(this.service.donDep()).isEqualTo(3);
		verify(this.repository).xoaHetTacDung(NOW.minus(Duration.ofMinutes(15)), NOW);
	}

}
