package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.DotGopCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.HangChoCanhBaoIpRepository;

/**
 * Xóa lịch sử cảnh báo IP, thư tóm tắt, dòng chờ và đợt gộp cũ hơn 1 ngày, cùng lịch với
 * job dọn phiên (spec 0035, AC-12; spec 0037, AC-11; spec 0041, AC-12). Lỗi được log ở
 * mức ERROR rồi bỏ qua; lần sau chạy lại.
 */
@Component
public class CanhBaoIpCleanupJob {

	static final Duration GIU_LAI = Duration.ofDays(1);

	private static final Logger log = LoggerFactory.getLogger(CanhBaoIpCleanupJob.class);

	private final CanhBaoIpRepository repository;

	private final HangChoCanhBaoIpRepository hangCho;

	private final DotGopCanhBaoIpRepository dotRepository;

	private final Clock clock;

	public CanhBaoIpCleanupJob(CanhBaoIpRepository repository, HangChoCanhBaoIpRepository hangCho,
			DotGopCanhBaoIpRepository dotRepository, Clock clock) {
		this.repository = repository;
		this.hangCho = hangCho;
		this.dotRepository = dotRepository;
		this.clock = clock;
	}

	@Scheduled(cron = "${app.security.session-cleanup-cron}", zone = "${app.timezone}")
	public void chay() {
		Instant moc = Instant.now(this.clock).minus(GIU_LAI);
		try {
			log.info("Dọn lịch sử cảnh báo IP: daXoa={}", this.repository.xoaTruoc(moc));
		}
		catch (RuntimeException ex) {
			log.error("Dọn lịch sử cảnh báo IP thất bại: {}", ex.getClass().getName());
		}
		try {
			log.info("Dọn thư tóm tắt cảnh báo IP: daXoa={}", this.hangCho.xoaTomTatTruoc(moc));
		}
		catch (RuntimeException ex) {
			log.error("Dọn thư tóm tắt cảnh báo IP thất bại: {}", ex.getClass().getName());
		}
		try {
			log.info("Dọn hàng chờ cảnh báo IP: daXoa={}", this.hangCho.xoaChoTruoc(moc));
		}
		catch (RuntimeException ex) {
			log.error("Dọn hàng chờ cảnh báo IP thất bại: {}", ex.getClass().getName());
		}
		try {
			log.info("Dọn đợt gộp cảnh báo IP: daXoa={}", this.dotRepository.xoaTruoc(moc));
		}
		catch (RuntimeException ex) {
			log.error("Dọn đợt gộp cảnh báo IP thất bại: {}", ex.getClass().getName());
		}
	}

}
