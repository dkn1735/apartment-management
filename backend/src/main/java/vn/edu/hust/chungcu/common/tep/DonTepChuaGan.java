package vn.edu.hust.chungcu.common.tep;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Xóa tệp tải lên mà không gắn vào đâu sau 24 giờ (spec 0021, AC-9). Tệp đã gắn không bao
 * giờ bị xóa.
 */
@Component
public class DonTepChuaGan {

	private static final Logger log = LoggerFactory.getLogger(DonTepChuaGan.class);

	private static final Duration THOI_GIAN_CHO = Duration.ofHours(24);

	private static final int MOI_LUOT = 500;

	private final TepRepository repository;

	private final LuuTruTep luuTru;

	private final Clock clock;

	DonTepChuaGan(TepRepository repository, LuuTruTep luuTru, Clock clock) {
		this.repository = repository;
		this.luuTru = luuTru;
		this.clock = clock;
	}

	@Scheduled(cron = "${app.tep.cron-don}", zone = "${app.timezone}")
	public void chay() {
		try {
			Instant moc = Instant.now(this.clock).minus(THOI_GIAN_CHO);
			long so = this.repository.chuaGanTaiTruoc(moc, MOI_LUOT).stream().filter(this::don).count();
			log.info("Dọn tệp chưa gắn: soTep={}", so);
		}
		catch (RuntimeException ex) {
			log.error("Dọn tệp chưa gắn thất bại: {}: {}", ex.getClass().getSimpleName(), ex.getMessage());
		}
	}

	/** Lỗi của một tệp không dừng cả lượt. */
	private boolean don(String maTep) {
		try {
			// Câu DELETE tự commit trước khi nội dung bị xóa
			String khoa = this.repository.xoaNeuChuaGan(maTep).orElse(null);
			if (khoa == null) {
				return false;
			}
			xoaNoiDung(maTep, khoa);
			return true;
		}
		catch (RuntimeException ex) {
			log.warn("Bỏ qua tệp maTep={}: {}: {}", maTep, ex.getClass().getSimpleName(), ex.getMessage());
			return false;
		}
	}

	private void xoaNoiDung(String maTep, String khoa) {
		try {
			this.luuTru.xoa(khoa);
		}
		catch (IOException ex) {
			log.warn("Không xóa được nội dung tệp maTep={} khoa={}", maTep, khoa, ex);
		}
	}

}
