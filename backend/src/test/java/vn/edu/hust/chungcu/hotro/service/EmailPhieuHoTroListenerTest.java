package vn.edu.hust.chungcu.hotro.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.common.email.EmailSender;

/**
 * Gửi từng BQL riêng biệt và không làm rơi ngoại lệ khi SMTP hoặc executor lỗi (spec
 * 0038, AC-4).
 */
class EmailPhieuHoTroListenerTest {

	private static final PhieuHoTroDaGui SU_KIEN = new PhieuHoTroDaGui("TK00000001", "A-0101", "Kỹ thuật",
			"Hỏng bóng đèn", Instant.parse("2026-11-16T01:00:00Z"), List.of("bql1@chungcu.test", "bql2@chungcu.test"));

	private final EmailSender sender = mock(EmailSender.class);

	private final EmailPhieuHoTro mau = new EmailPhieuHoTro(
			new AppProperties(ZoneId.of("Asia/Ho_Chi_Minh"), null, "https://chungcu.example", null, null, null));

	// AC-4: người nhận đầu lỗi không chặn người nhận sau
	@Test
	void motNguoiNhanLoiVanGuiChoNguoiConLai() {
		TaskExecutor dongBo = Runnable::run;
		EmailPhieuHoTroListener listener = new EmailPhieuHoTroListener(this.sender, this.mau, dongBo);
		doThrow(new IllegalStateException("SMTP down")).doNothing().when(this.sender).gui(any(EmailGui.class));

		assertThatCode(() -> listener.khiGui(SU_KIEN)).doesNotThrowAnyException();

		verify(this.sender, times(2)).gui(any(EmailGui.class));
	}

	// AC-4: executor đầy chỉ log, không ném lỗi
	@Test
	void executorTuChoiTaskKhongNemNgoaiLe() {
		TaskExecutor day = (task) -> {
			throw new TaskRejectedException("Queue full");
		};
		EmailPhieuHoTroListener listener = new EmailPhieuHoTroListener(this.sender, this.mau, day);

		assertThatCode(() -> listener.khiGui(SU_KIEN)).doesNotThrowAnyException();
	}

}
