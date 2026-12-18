package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Chạy định kỳ để đóng đợt gộp cảnh báo IP đã tới hạn (spec 0041, AC-7). Lỗi được log ở
 * mức ERROR rồi bỏ qua; transaction đã rollback nên đợt vẫn chưa đóng và lần sau thử lại.
 */
@Component
public class GopCanhBaoIpJob {

	private static final Logger log = LoggerFactory.getLogger(GopCanhBaoIpJob.class);

	private final GopCanhBaoIpGhi ghi;

	private final Clock clock;

	public GopCanhBaoIpJob(GopCanhBaoIpGhi ghi, Clock clock) {
		this.ghi = ghi;
		this.clock = clock;
	}

	@Scheduled(cron = "${app.security.ip-alert-batch-cron}", zone = "${app.timezone}")
	public void chay() {
		try {
			this.ghi.dongDot(Instant.now(this.clock));
		}
		catch (RuntimeException ex) {
			log.error("Đóng đợt gộp cảnh báo IP thất bại: loi={}", ex.getClass().getName());
		}
	}

}
