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
import vn.edu.hust.chungcu.auth.repository.HangChoCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery;

/**
 * Transaction xếp một cảnh báo (spec 0035, AC-3 tới AC-6, AC-11; spec 0036, AC-8): khóa
 * trần, đếm, đánh dấu đợt, đọc người nhận, ghi lịch sử, phát sự kiện. Khóa trần luôn lấy
 * trước dòng đếm nên không có vòng chờ khóa.
 */
@Component
public class CanhBaoIpGhi {

	/** Số cảnh báo tối đa của cả hệ thống trong {@link #CUA_SO_TRAN} (AC-5). */
	static final int TRAN_MOI_GIO = 10;

	/** Trần riêng của thư "đã bị chặn", không dùng chung với trần trên (spec 0036). */
	static final int TRAN_DA_CHAN_MOI_GIO = 10;

	static final Duration CUA_SO_TRAN = Duration.ofMinutes(60);

	private static final Logger log = LoggerFactory.getLogger(CanhBaoIpGhi.class);

	private final CanhBaoIpRepository repository;

	private final HangChoCanhBaoIpRepository hangCho;

	private final VaiTroQuery vaiTroQuery;

	private final ApplicationEventPublisher suKien;

	public CanhBaoIpGhi(CanhBaoIpRepository repository, HangChoCanhBaoIpRepository hangCho, VaiTroQuery vaiTroQuery,
			ApplicationEventPublisher suKien) {
		this.repository = repository;
		this.hangCho = hangCho;
		this.vaiTroQuery = vaiTroQuery;
		this.suKien = suKien;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void xepGui(LoaiChanIp loai, String khoaIp, Instant now) {
		this.repository.khoaTran();
		if (this.repository.demDaGuiTu(MucCanhBaoIp.SAP_CHAN, now.minus(CUA_SO_TRAN)) >= TRAN_MOI_GIO) {
			log.warn("Bỏ cảnh báo IP sắp bị chặn vì vượt trần: loai={}, khoaIp={}", loai, khoaIp);
			this.hangCho.ghiBiBo(MucCanhBaoIp.SAP_CHAN, loai, khoaIp, now);
			return;
		}
		GioiHanLoai gioiHan = new GioiHanLoai(GioiHanTheoLoai.nguong(loai), GioiHanTheoLoai.thoiGian(loai));
		this.repository.danhDau(loai, khoaIp, now, gioiHan).ifPresent((dong) -> {
			List<String> nguoiNhan = this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.SAP_CHAN);
			this.repository.ghiDaGui(MucCanhBaoIp.SAP_CHAN, loai, khoaIp, now);
			this.hangCho.rutKhoi(MucCanhBaoIp.SAP_CHAN, loai, khoaIp);
			this.suKien.publishEvent(new CanhBaoIpDaXep(loai, khoaIp, dong.soLan(), gioiHan.nguong(),
					dong.lanCuoi().plus(gioiHan.thoiGian()), nguoiNhan));
			if (nguoiNhan.isEmpty()) {
				log.warn("Cảnh báo IP sắp bị chặn không có người nhận: loai={}, khoaIp={}", loai, khoaIp);
			}
			log.info("Đã xếp cảnh báo IP sắp bị chặn: loai={}, khoaIp={}, soLan={}, soNguoiNhan={}", loai, khoaIp,
					dong.soLan(), nguoiNhan.size());
		});
	}

	/**
	 * Xếp cảnh báo "đã bị chặn" (spec 0036, AC-8). Không ai bật thì không ghi gì và không
	 * tính vào trần.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void xepGuiDaChan(LoaiChanIp loai, String khoaIp, Instant chanDen, Instant now) {
		List<String> nguoiNhan = this.vaiTroQuery.emailQuanTriVienNhan(MucCanhBaoIp.DA_CHAN);
		if (nguoiNhan.isEmpty()) {
			log.debug("Không ai nhận cảnh báo IP đã bị chặn: loai={}, khoaIp={}", loai, khoaIp);
			return;
		}
		this.repository.khoaTran();
		if (this.repository.demDaGuiTu(MucCanhBaoIp.DA_CHAN, now.minus(CUA_SO_TRAN)) >= TRAN_DA_CHAN_MOI_GIO) {
			log.warn("Bỏ cảnh báo IP đã bị chặn vì vượt trần: loai={}, khoaIp={}", loai, khoaIp);
			this.hangCho.ghiBiBo(MucCanhBaoIp.DA_CHAN, loai, khoaIp, now);
			return;
		}
		this.repository.ghiDaGui(MucCanhBaoIp.DA_CHAN, loai, khoaIp, now);
		this.suKien.publishEvent(new CanhBaoIpDaChan(loai, khoaIp, GioiHanTheoLoai.nguong(loai),
				GioiHanTheoLoai.thoiGian(loai), chanDen, nguoiNhan));
		log.info("Đã xếp cảnh báo IP đã bị chặn: loai={}, khoaIp={}, soNguoiNhan={}", loai, khoaIp, nguoiNhan.size());
	}

}
