package vn.edu.hust.chungcu.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.DotDenHan;
import vn.edu.hust.chungcu.auth.repository.DotGopCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.IpTrongDot;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery;

/**
 * Transaction đóng các đợt gộp đã tới hạn và xếp mỗi đợt có IP thành một thư gộp (spec
 * 0041, AC-7). Chạy dưới khóa trần của spec 0035, nên không bước nào đan xen với
 * {@link CanhBaoIpGhi} hay hàng chờ của spec 0037.
 */
@Component
public class GopCanhBaoIpGhi {

	/** Độ dài một đợt gộp; {@link CanhBaoIpGhi} dùng lại khi mở đợt. */
	static final Duration DO_DAI_DOT = Duration.ofMinutes(5);

	private static final Logger log = LoggerFactory.getLogger(GopCanhBaoIpGhi.class);

	private final CanhBaoIpRepository khoa;

	private final DotGopCanhBaoIpRepository dotRepository;

	private final VaiTroQuery vaiTroQuery;

	private final ApplicationEventPublisher suKien;

	private final boolean gopBat;

	public GopCanhBaoIpGhi(CanhBaoIpRepository khoa, DotGopCanhBaoIpRepository dotRepository, VaiTroQuery vaiTroQuery,
			ApplicationEventPublisher suKien, @Value("${app.security.ip-alert-batch-enabled:false}") boolean gopBat) {
		this.khoa = khoa;
		this.dotRepository = dotRepository;
		this.vaiTroQuery = vaiTroQuery;
		this.suKien = suKien;
		this.gopBat = gopBat;
	}

	@Transactional
	public void dongDot(Instant now) {
		this.khoa.khoaTran();
		for (DotDenHan dot : this.dotRepository.dotDenHan(now)) {
			dongMotDot(dot, now);
		}
	}

	private void dongMotDot(DotDenHan dot, Instant now) {
		List<IpTrongDot> ip = this.dotRepository.thanhVien(dot.ma());
		if (ip.isEmpty()) {
			this.dotRepository.dong(dot.ma(), now, 0, 0);
			return;
		}
		List<String> nguoiNhan = this.vaiTroQuery.emailQuanTriVienNhan(dot.muc());
		this.dotRepository.dong(dot.ma(), now, ip.size(), nguoiNhan.size());
		if (nguoiNhan.isEmpty()) {
			log.warn("Thư gộp cảnh báo IP không có người nhận: maDot={}, muc={}, soIp={}", dot.ma(), dot.muc(),
					ip.size());
		}
		else {
			this.suKien
				.publishEvent(new DotGopCanhBaoIpDaXep(dot.ma(), dot.muc(), dot.moLuc(), dot.hetLuc(), ip, nguoiNhan));
			log.info("Đã xếp thư gộp cảnh báo IP: maDot={}, muc={}, soIp={}, soNguoiNhan={}", dot.ma(), dot.muc(),
					ip.size(), nguoiNhan.size());
		}
		if (this.gopBat) {
			this.dotRepository.moDot(dot.muc(), now, now.plus(DO_DAI_DOT));
		}
	}

}
