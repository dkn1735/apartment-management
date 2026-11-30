package vn.edu.hust.chungcu.common.tep;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Vòng lặp của job dọn tệp chưa gắn (spec 0021, AC-9). */
class DonTepChuaGanTest {

	private static final Instant BAY_GIO = Instant.parse("2026-11-16T01:00:00Z");

	private static final Instant MOC = Instant.parse("2026-11-15T01:00:00Z");

	private final TepRepository repository = mock(TepRepository.class);

	private final LuuTruTepBoNho luuTru = new LuuTruTepBoNho();

	private final DonTepChuaGan job = new DonTepChuaGan(this.repository, this.luuTru,
			Clock.fixed(BAY_GIO, ZoneOffset.UTC));

	@BeforeEach
	void setUp() {
		this.luuTru.tep.put("a", new byte[] { 1 });
		this.luuTru.tep.put("b", new byte[] { 2 });
	}

	// covers: AC-9
	@Test
	void layToiDa500TepTaiTruocDay24Gio() {
		this.job.chay();

		verify(this.repository).chuaGanTaiTruoc(MOC, 500);
	}

	// covers: AC-9
	@Test
	void tepVuaDuocGanThiGiuNoiDung() {
		danhSach("TLT1", "TLT2");
		when(this.repository.xoaNeuChuaGan("TLT1")).thenReturn(Optional.empty());
		when(this.repository.xoaNeuChuaGan("TLT2")).thenReturn(Optional.of("b"));

		this.job.chay();

		assertThat(this.luuTru.daXoa).containsExactly("b");
	}

	// covers: AC-9
	@Test
	void loiCuaMotTepKhongDungCaLuot() {
		danhSach("TLT1", "TLT2");
		when(this.repository.xoaNeuChuaGan("TLT1")).thenThrow(new DataIntegrityViolationException("thử"));
		when(this.repository.xoaNeuChuaGan("TLT2")).thenReturn(Optional.of("b"));

		this.job.chay();

		assertThat(this.luuTru.tep).containsOnlyKeys("a");
	}

	// covers: AC-9
	@Test
	void xoaNoiDungLoiThiVanDiTiep() {
		danhSach("TLT1", "TLT2");
		when(this.repository.xoaNeuChuaGan("TLT1")).thenReturn(Optional.of("a"));
		when(this.repository.xoaNeuChuaGan("TLT2")).thenReturn(Optional.of("b"));
		this.luuTru.loiXoa.put("a", new IOException("đang bị khóa"));

		this.job.chay();

		assertThat(this.luuTru.tep).containsOnlyKeys("a");
	}

	private void danhSach(String... maTep) {
		when(this.repository.chuaGanTaiTruoc(MOC, 500)).thenReturn(List.of(maTep));
	}

}
