package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import vn.edu.hust.chungcu.auth.dto.YeuCauDatLaiRequest;
import vn.edu.hust.chungcu.auth.repository.QuenMatKhauRepository;
import vn.edu.hust.chungcu.auth.service.CanhBaoIpService;
import vn.edu.hust.chungcu.auth.service.GhiYeuCauDatLaiService;
import vn.edu.hust.chungcu.auth.service.GioiHanIpQuenMatKhauService;
import vn.edu.hust.chungcu.auth.service.QuenMatKhauService;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/** Câu giữ lượt IP lỗi thì đi thẳng ra ngoài, không tra email (spec 0031, AC-11). */
class QuenMatKhauServiceIpTest {

	@Test
	void loiGiuLuotNemTiepVaKhongTraEmail() {
		QuenMatKhauRepository repository = mock(QuenMatKhauRepository.class);
		GhiYeuCauDatLaiService ghi = mock(GhiYeuCauDatLaiService.class);
		GioiHanIpQuenMatKhauService gioiHan = mock(GioiHanIpQuenMatKhauService.class);
		NhatKyService nhatKy = mock(NhatKyService.class);
		when(gioiHan.giuLuot(any(), any())).thenThrow(new DataAccessResourceFailureException("mất kết nối"));
		Clock clock = Clock.fixed(Instant.parse("2026-12-01T00:00:00Z"), ZoneOffset.UTC);
		QuenMatKhauService service = new QuenMatKhauService(repository, ghi, gioiHan, nhatKy, clock,
				mock(CanhBaoIpService.class));

		assertThatThrownBy(() -> service.yeuCau(new YeuCauDatLaiRequest("a@chungcu.test"), "203.0.113.7"))
			.isInstanceOf(DataAccessResourceFailureException.class);
		verifyNoInteractions(repository, ghi, nhatKy);
	}

}
