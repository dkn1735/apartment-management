package vn.edu.hust.chungcu.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.GioiHanLoai;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery;

/**
 * Transaction xếp một cảnh báo (spec 0035, AC-3 tới AC-6, AC-11): khóa trần, đếm, đánh
 * dấu đợt, đọc người nhận, ghi lịch sử, phát sự kiện. Khóa trần luôn lấy trước dòng đếm
 * nên không có vòng chờ khóa.
 */
@Component
public class CanhBaoIpGhi {

	/** Số cảnh báo tối đa của cả hệ thống trong {@link #CUA_SO_TRAN} (AC-5). */
	static final int TRAN_MOI_GIO = 10;

	static final Duration CUA_SO_TRAN = Duration.ofMinutes(60);

	private static final Logger log = LoggerFactory.getLogger(CanhBaoIpGhi.class);

	private final CanhBaoIpRepository repository;

	private final VaiTroQuery vaiTroQuery;

	private final ApplicationEventPublisher suKien;

	public CanhBaoIpGhi(CanhBaoIpRepository repository, VaiTroQuery vaiTroQuery, ApplicationEventPublisher suKien) {
		this.repository = repository;
		this.vaiTroQuery = vaiTroQuery;
		this.suKien = suKien;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void xepGui(LoaiChanIp loai, String khoaIp, Instant now) {
		this.repository.khoaTran();
		if (this.repository.demDaGuiTu(now.minus(CUA_SO_TRAN)) >= TRAN_MOI_GIO) {
			log.warn("Bỏ cảnh báo IP sắp bị chặn vì vượt trần: loai={}, khoaIp={}", loai, khoaIp);
			return;
		}
		GioiHanLoai gioiHan = new GioiHanLoai(GioiHanTheoLoai.nguong(loai), GioiHanTheoLoai.thoiGian(loai));
		this.repository.danhDau(loai, khoaIp, now, gioiHan).ifPresent((dong) -> {
			List<String> nguoiNhan = this.vaiTroQuery.emailQuanTriVienHoatDong();
			this.repository.ghiDaGui(loai, khoaIp, now);
			this.suKien.publishEvent(new CanhBaoIpDaXep(loai, khoaIp, dong.soLan(), gioiHan.nguong(),
					dong.lanCuoi().plus(gioiHan.thoiGian()), nguoiNhan));
			if (nguoiNhan.isEmpty()) {
				log.warn("Cảnh báo IP sắp bị chặn không có người nhận: loai={}, khoaIp={}", loai, khoaIp);
			}
			log.info("Đã xếp cảnh báo IP sắp bị chặn: loai={}, khoaIp={}, soLan={}, soNguoiNhan={}", loai, khoaIp,
					dong.soLan(), nguoiNhan.size());
		});
	}

}
