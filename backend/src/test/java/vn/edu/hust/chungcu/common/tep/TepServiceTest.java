package vn.edu.hust.chungcu.common.tep;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.error.ApiException;

/** Tải lên, gắn và mở tệp với kho trong bộ nhớ (spec 0021, AC-2 đến AC-4, AC-8). */
class TepServiceTest {

	private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3, 4, 5 };

	private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

	/** 00:30 ngày 01/12 theo giờ Việt Nam. */
	private static final Instant BAY_GIO = Instant.parse("2026-11-30T17:30:00Z");

	private final LuuTruTepBoNho luuTru = new LuuTruTepBoNho();

	private final TepRepository repository = mock(TepRepository.class);

	private final TepService service = new TepService(this.luuTru, this.repository, Clock.fixed(BAY_GIO, VN),
			new AppProperties(VN, null, "http://x", null, new AppProperties.Tep("tep", "-"), null),
			mock(PlatformTransactionManager.class));

	// covers: AC-2
	@Test
	void taiLenGhiNoiDungVaChenDongDaBam() throws Exception {
		when(this.repository.them(any())).thenReturn("TLT00000001");

		TepDaTaiLen kq = tai("../../anh.jpg", PNG);

		ArgumentCaptor<TepRepository.TepMoi> dong = ArgumentCaptor.forClass(TepRepository.TepMoi.class);
		verify(this.repository).them(dong.capture());
		assertThat(kq).isEqualTo(new TepDaTaiLen("TLT00000001", "image/png", PNG.length, BAY_GIO));
		assertThat(dong.getValue().tenGoc()).isEqualTo("anh.jpg");
		assertThat(dong.getValue().sha256())
			.isEqualTo(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(PNG)));
		// Năm, tháng theo app.timezone, tên tệp là UUID do server sinh
		assertThat(dong.getValue().khoaLuuTru()).matches("2026/12/[0-9a-f-]{36}");
		assertThat(this.luuTru.tep.get(dong.getValue().khoaLuuTru())).isEqualTo(PNG);
	}

	// covers: AC-3
	@Test
	void tepRongLoaiLaVaQuaLonKhongDeLaiGi() {
		assertLoi(() -> tai("a", new byte[0]), "VALIDATION_FAILED");
		assertLoi(() -> tai("a.jpg", "<html></html>".getBytes()), "TEP_LOAI_KHONG_HO_TRO");
		byte[] quaLon = Arrays.copyOf(PNG, (int) MucDichTep.ANH_CHI_SO.gioiHanByte() + 1);
		assertLoi(() -> tai("a.png", quaLon), "PAYLOAD_TOO_LARGE");
		assertThat(this.luuTru.tep).isEmpty();
		verify(this.repository, never()).them(any());
	}

	// covers: AC-3
	@Test
	void khongGhiDuocDiaThiKhongCoDong() {
		this.luuTru.loiGhi = new IOException("đầy đĩa");

		assertThatThrownBy(() -> tai("a.png", PNG)).isInstanceOf(UncheckedIOException.class);

		verify(this.repository, never()).them(any());
	}

	// covers: AC-2, AC-3
	@Test
	void chenLoiThiXoaTepVuaGhi() {
		when(this.repository.them(any())).thenThrow(new IllegalStateException("database"));

		assertThatThrownBy(() -> tai("a.png", PNG)).hasMessage("database");

		assertThat(this.luuTru.tep).isEmpty();
	}

	// covers: AC-4
	@Test
	void ganKhacDungMotDongThiBaoLoi() {
		when(this.repository.gan("TLT00000001", "Ảnh chỉ số", "ND1", BAY_GIO)).thenReturn(1);

		this.service.gan("TLT00000001", MucDichTep.ANH_CHI_SO, "ND1");

		assertLoi(() -> this.service.gan("TLT00000001", MucDichTep.ANH_CHI_SO, "ND2"), "TEP_KHONG_GAN_DUOC");
	}

	// covers: AC-8
	@Test
	void matNoiDungTrenKhoThiBaoLoiHeThong() {
		when(this.repository.theoMa("TLT00000001"))
			.thenReturn(Optional.of(new TepRepository.TepDong("image/png", 3, "2026/11/x")));

		assertLoi(() -> this.service.moNoiDung("TLT00000001"), "INTERNAL_ERROR");
	}

	private TepDaTaiLen tai(String ten, byte[] noiDung) {
		return this.service.taiLen(MucDichTep.ANH_CHI_SO, ten, new ByteArrayInputStream(noiDung), "ND00000001");
	}

	private static void assertLoi(Runnable viec, String errorCode) {
		assertThatThrownBy(viec::run).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.getErrorCode()).isEqualTo(errorCode));
	}

}
