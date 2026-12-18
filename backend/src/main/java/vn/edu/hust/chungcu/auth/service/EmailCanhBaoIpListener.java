package vn.edu.hust.chungcu.auth.service;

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
 * Gửi email cảnh báo IP sau khi cảnh báo đã commit, trên {@code emailExecutor} (spec
 * 0035, AC-8; spec 0036, AC-11). Không gửi lại; lỗi chỉ được log kèm tên lớp lỗi, không
 * kèm địa chỉ người nhận hay thông điệp SMTP. Một người nhận hỏng không chặn những người
 * còn lại.
 */
@Component
public class EmailCanhBaoIpListener {

	private static final Logger log = LoggerFactory.getLogger(EmailCanhBaoIpListener.class);

	private final EmailSender sender;

	private final EmailCanhBaoIp mau;

	private final EmailCanhBaoIpDaChan mauDaChan;

	private final EmailTomTatCanhBaoIp mauTomTat;

	private final EmailGopCanhBaoIp mauGop;

	private final TaskExecutor executor;

	public EmailCanhBaoIpListener(EmailSender sender, EmailCanhBaoIp mau, EmailCanhBaoIpDaChan mauDaChan,
			EmailTomTatCanhBaoIp mauTomTat, EmailGopCanhBaoIp mauGop,
			@Qualifier(AsyncConfig.EMAIL_EXECUTOR) TaskExecutor executor) {
		this.sender = sender;
		this.mau = mau;
		this.mauDaChan = mauDaChan;
		this.mauTomTat = mauTomTat;
		this.mauGop = mauGop;
		this.executor = executor;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
	public void khiXep(CanhBaoIpDaXep suKien) {
		try {
			this.executor.execute(() -> suKien.nguoiNhan().forEach((nguoiNhan) -> gui(suKien, nguoiNhan)));
		}
		catch (TaskRejectedException ex) {
			logThatBai(suKien, ex);
		}
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
	public void khiDaChan(CanhBaoIpDaChan suKien) {
		try {
			this.executor.execute(() -> suKien.nguoiNhan().forEach((nguoiNhan) -> guiDaChan(suKien, nguoiNhan)));
		}
		catch (TaskRejectedException ex) {
			logDaChanThatBai(suKien, ex);
		}
	}

	/** Gửi thư tóm tắt cảnh báo IP vượt trần (spec 0037, AC-9); không gửi lại khi lỗi. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
	public void khiTomTat(TomTatCanhBaoIpDaXep suKien) {
		try {
			this.executor.execute(() -> suKien.thu().forEach((thu) -> guiTomTat(suKien, thu)));
		}
		catch (TaskRejectedException ex) {
			logTomTatThatBai(suKien, ex);
		}
	}

	/** Gửi thư gộp của một đợt đã đóng (spec 0041, AC-10); không gửi lại khi lỗi. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
	public void khiGop(DotGopCanhBaoIpDaXep suKien) {
		try {
			this.executor.execute(() -> {
				suKien.nguoiNhan().forEach((nguoiNhan) -> guiGop(suKien, nguoiNhan));
				log.info("Đã gửi thư gộp cảnh báo IP: maDot={}", suKien.maDot());
			});
		}
		catch (TaskRejectedException ex) {
			logGopThatBai(suKien, ex);
		}
	}

	private void guiGop(DotGopCanhBaoIpDaXep suKien, String nguoiNhan) {
		try {
			this.sender.gui(this.mauGop.dung(suKien, nguoiNhan));
		}
		catch (RuntimeException ex) {
			logGopThatBai(suKien, ex);
		}
	}

	private static void logGopThatBai(DotGopCanhBaoIpDaXep suKien, RuntimeException ex) {
		log.error("Gửi thư gộp cảnh báo IP thất bại: maDot={}, loi={}", suKien.maDot(), ex.getClass().getName());
	}

	private void guiTomTat(TomTatCanhBaoIpDaXep suKien, ThuTomTat thu) {
		try {
			this.sender.gui(this.mauTomTat.dung(suKien, thu));
			log.info("Đã gửi tóm tắt cảnh báo IP: maTomTat={}", suKien.maTomTat());
		}
		catch (RuntimeException ex) {
			logTomTatThatBai(suKien, ex);
		}
	}

	private static void logTomTatThatBai(TomTatCanhBaoIpDaXep suKien, RuntimeException ex) {
		log.error("Gửi tóm tắt cảnh báo IP thất bại: maTomTat={}, loi={}", suKien.maTomTat(), ex.getClass().getName());
	}

	private void guiDaChan(CanhBaoIpDaChan suKien, String nguoiNhan) {
		try {
			this.sender.gui(this.mauDaChan.dung(suKien, nguoiNhan));
			log.info("Đã gửi cảnh báo IP đã bị chặn: loai={}, khoaIp={}", suKien.loai(), suKien.khoaIp());
		}
		catch (RuntimeException ex) {
			logDaChanThatBai(suKien, ex);
		}
	}

	private static void logDaChanThatBai(CanhBaoIpDaChan suKien, RuntimeException ex) {
		log.error("Gửi cảnh báo IP đã bị chặn thất bại: loai={}, khoaIp={}, loi={}", suKien.loai(), suKien.khoaIp(),
				ex.getClass().getName());
	}

	private void gui(CanhBaoIpDaXep suKien, String nguoiNhan) {
		try {
			this.sender.gui(this.mau.dung(suKien, nguoiNhan));
			log.info("Đã gửi cảnh báo IP sắp bị chặn: loai={}, khoaIp={}", suKien.loai(), suKien.khoaIp());
		}
		catch (RuntimeException ex) {
			logThatBai(suKien, ex);
		}
	}

	private static void logThatBai(CanhBaoIpDaXep suKien, RuntimeException ex) {
		log.error("Gửi cảnh báo IP sắp bị chặn thất bại: loai={}, khoaIp={}, loi={}", suKien.loai(), suKien.khoaIp(),
				ex.getClass().getName());
	}

}
