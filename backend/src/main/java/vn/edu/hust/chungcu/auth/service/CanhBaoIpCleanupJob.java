package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository;

/**
 * Xóa lịch sử cảnh báo IP cũ hơn 1 ngày, cùng lịch với job dọn phiên (spec 0035, AC-12).
 * Lỗi được log ở mức ERROR rồi bỏ qua; lần sau chạy lại.
 */
@Component
public class CanhBaoIpCleanupJob {

	static final Duration GIU_LAI = Duration.ofDays(1);

	private static final Logger log = LoggerFactory.getLogger(CanhBaoIpCleanupJob.class);

	private final CanhBaoIpRepository repository;

	private final Clock clock;

	public CanhBaoIpCleanupJob(CanhBaoIpRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	@Scheduled(cron = "${app.security.session-cleanup-cron}", zone = "${app.timezone}")
	public void chay() {
		try {
			log.info("Dọn lịch sử cảnh báo IP: daXoa={}",
					this.repository.xoaTruoc(Instant.now(this.clock).minus(GIU_LAI)));
		}
		catch (RuntimeException ex) {
			log.error("Dọn lịch sử cảnh báo IP thất bại: {}", ex.getClass().getName());
		}
	}

}
