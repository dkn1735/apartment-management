package vn.edu.hust.chungcu.hotro.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.edu.hust.chungcu.common.config.AsyncConfig;
import vn.edu.hust.chungcu.common.email.EmailSender;

/**
 * Gửi email báo phiếu mới sau khi phiếu đã commit, trên {@code emailExecutor} (spec 0038,
 * AC-4). Không gửi lại; lỗi chỉ được log kèm mã phiếu và tên lớp lỗi, không kèm địa chỉ
 * người nhận. Một người nhận hỏng không chặn những người còn lại.
 */
@Component
public class EmailPhieuHoTroListener {

	private static final Logger log = LoggerFactory.getLogger(EmailPhieuHoTroListener.class);

	private final EmailSender sender;

	private final EmailPhieuHoTro mau;

	private final TaskExecutor executor;

	public EmailPhieuHoTroListener(EmailSender sender, EmailPhieuHoTro mau,
			@Qualifier(AsyncConfig.EMAIL_EXECUTOR) TaskExecutor executor) {
		this.sender = sender;
		this.mau = mau;
		this.executor = executor;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
	public void khiGui(PhieuHoTroDaGui suKien) {
		try {
			this.executor.execute(() -> suKien.emailNguoiNhan().forEach((nguoiNhan) -> gui(suKien, nguoiNhan)));
		}
		catch (TaskRejectedException ex) {
			logThatBai(suKien, ex);
		}
	}

	private void gui(PhieuHoTroDaGui suKien, String nguoiNhan) {
		try {
			this.sender.gui(this.mau.dung(suKien, nguoiNhan));
			log.info("Đã gửi email phiếu hỗ trợ mới: maTicket={}", suKien.maTicket());
		}
		catch (RuntimeException ex) {
			logThatBai(suKien, ex);
		}
	}

	private static void logThatBai(PhieuHoTroDaGui suKien, RuntimeException ex) {
		log.error("Gửi email phiếu hỗ trợ mới thất bại: maTicket={}, loi={}", suKien.maTicket(),
				ex.getClass().getName());
	}

}
