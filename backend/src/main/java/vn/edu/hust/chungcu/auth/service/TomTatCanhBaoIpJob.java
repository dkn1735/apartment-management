package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Chạy định kỳ để gom cảnh báo IP bị bỏ thành thư tóm tắt (spec 0037, AC-4). Lỗi được log
 * ở mức ERROR rồi bỏ qua; transaction đã rollback nên dòng chờ còn nguyên cho lần sau.
 */
@Component
public class TomTatCanhBaoIpJob {

	private static final Logger log = LoggerFactory.getLogger(TomTatCanhBaoIpJob.class);

	private final TomTatCanhBaoIpGhi ghi;

	private final Clock clock;

	public TomTatCanhBaoIpJob(TomTatCanhBaoIpGhi ghi, Clock clock) {
		this.ghi = ghi;
		this.clock = clock;
	}

	@Scheduled(cron = "${app.security.ip-alert-summary-cron}", zone = "${app.timezone}")
	public void chay() {
		try {
			// Cắt về đầu phút để độ lệch vài mili giây của cron không làm trượt mốc 60
			// phút
			this.ghi.tomTat(Instant.now(this.clock).truncatedTo(ChronoUnit.MINUTES));
		}
		catch (RuntimeException ex) {
			log.error("Tóm tắt cảnh báo IP thất bại: loi={}", ex.getClass().getName());
		}
	}

}
