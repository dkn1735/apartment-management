package vn.edu.hust.chungcu.bieuphi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiGhi;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiQuery;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Thứ tự kiểm của ban hành và hủy: 403 trước 400, lỗi thì không ghi gì (spec 0023, AC-5,
 * AC-8).
 */
class BanHanhBieuPhiServiceTest {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-15T03:00:00Z"),
			ZoneId.of("Asia/Ho_Chi_Minh"));

	private static final PhamViTruyCap KE_TOAN = new PhamViTruyCap("ND4", Set.of(VaiTro.KE_TOAN), List.of(), List.of());

	private final CuTruDinhDanhService dinhDanh = mock(CuTruDinhDanhService.class);

	private final BieuPhiQuery query = mock(BieuPhiQuery.class);

	private final BieuPhiGhi ghi = mock(BieuPhiGhi.class);

	private final NhatKyService nhatKy = mock(NhatKyService.class);

	private final PlatformTransactionManager tm = mock(PlatformTransactionManager.class);

	private final BanHanhBieuPhiService banHanh;

	private final HuyBieuPhiService huy;

	BanHanhBieuPhiServiceTest() {
		when(this.tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
		HienThiBieuPhi hienThi = new HienThiBieuPhi(this.dinhDanh);
		JsonMapper json = JsonMapper.builder().build();
		this.banHanh = new BanHanhBieuPhiService(this.dinhDanh, this.query, this.ghi, hienThi, this.nhatKy, json, CLOCK,
				this.tm);
		this.huy = new HuyBieuPhiService(this.dinhDanh, this.query, this.ghi, hienThi, this.nhatKy, json, CLOCK);
	}

	@Test
	void khongConDongKeToanLa403TruocKhiKiemBody() {
		when(this.dinhDanh.maKeToanCua("ND4")).thenReturn(Optional.empty());
		assertThatThrownBy(() -> this.banHanh.banHanh(KE_TOAN, "không phải JSON".getBytes()))
			.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus().value()).isEqualTo(403));
		assertThatThrownBy(() -> this.huy.huy(KE_TOAN, "bp-sai", new byte[0]))
			.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus().value()).isEqualTo(403));
		verifyNoInteractions(this.ghi, this.nhatKy, this.query);
	}

	@Test
	void banHanhThangDaQuaLa422KhongGhiGi() {
		when(this.dinhDanh.maKeToanCua("ND4")).thenReturn(Optional.of("KT00000001"));
		assertThatThrownBy(() -> this.banHanh.banHanh(KE_TOAN,
				"{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":\"2026-11\",\"donGia\":1}".getBytes()))
			.isInstanceOfSatisfying(ApiException.class, ex -> {
				assertThat(ex.getStatus().value()).isEqualTo(422);
				assertThat(ex.getErrorCode()).isEqualTo("BIEUPHI_THANG_DA_QUA");
				assertThat(ex.getMessage()).isEqualTo("Tháng hiệu lực phải từ tháng 12/2026 trở đi");
			});
		verifyNoInteractions(this.ghi, this.nhatKy);
	}

	@Test
	void banHanhTrungThangLa409KhongGhiGi() {
		when(this.dinhDanh.maKeToanCua("ND4")).thenReturn(Optional.of("KT00000001"));
		when(this.query.daCoBanHanh(any(), any())).thenReturn(true);
		assertThatThrownBy(() -> this.banHanh.banHanh(KE_TOAN,
				"{\"khoan\":\"PHI_QUAN_LY\",\"thangHieuLuc\":\"2027-01\",\"donGia\":1}".getBytes()))
			.isInstanceOfSatisfying(ApiException.class, ex -> {
				assertThat(ex.getStatus().value()).isEqualTo(409);
				assertThat(ex.getErrorCode()).isEqualTo("BIEUPHI_TRUNG_THANG");
				assertThat(ex.getMessage()).isEqualTo(
						"Khoản phí này đã có biểu phí bắt đầu từ tháng 01/2027. Hãy hủy bản đó trước nếu muốn thay");
			});
		verifyNoInteractions(this.ghi, this.nhatKy);
		verify(this.query).daCoBanHanh(any(), any());
	}

	@Test
	void huyMaSaiMauLa404KhongKhoaDong() {
		when(this.dinhDanh.maKeToanCua("ND4")).thenReturn(Optional.of("KT00000001"));
		assertThatThrownBy(() -> this.huy.huy(KE_TOAN, "XYZ", "{\"lyDo\":\"x\"}".getBytes()))
			.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus().value()).isEqualTo(404));
		verifyNoInteractions(this.ghi, this.nhatKy, this.query);
	}

	@Test
	void huyThieuLyDoLa400TruocKhiTimMa() {
		when(this.dinhDanh.maKeToanCua("ND4")).thenReturn(Optional.of("KT00000001"));
		assertThatThrownBy(() -> this.huy.huy(KE_TOAN, "XYZ", "{}".getBytes()))
			.isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getStatus().value()).isEqualTo(400));
	}

}
