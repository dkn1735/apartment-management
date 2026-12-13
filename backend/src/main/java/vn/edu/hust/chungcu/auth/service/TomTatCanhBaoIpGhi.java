package vn.edu.hust.chungcu.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.repository.CanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.HangChoCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.HangChoCanhBaoIpRepository.DongCho;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery.NguoiNhanTomTat;

/**
 * Transaction gom hàng chờ cảnh báo IP bị bỏ thành một thư tóm tắt (spec 0037, AC-4 tới
 * AC-6). Chạy dưới khóa trần của spec 0035, nên không có dòng chờ nào được thêm hay rút
 * trong lúc gom.
 */
@Component
public class TomTatCanhBaoIpGhi {

	/** Khoảng cách tối thiểu giữa hai thư tóm tắt (AC-4). */
	static final Duration KHOANG_CACH_TOM_TAT = Duration.ofMinutes(60);

	private static final Logger log = LoggerFactory.getLogger(TomTatCanhBaoIpGhi.class);

	private final CanhBaoIpRepository khoa;

	private final HangChoCanhBaoIpRepository hangCho;

	private final VaiTroQuery vaiTroQuery;

	private final ApplicationEventPublisher suKien;

	public TomTatCanhBaoIpGhi(CanhBaoIpRepository khoa, HangChoCanhBaoIpRepository hangCho, VaiTroQuery vaiTroQuery,
			ApplicationEventPublisher suKien) {
		this.khoa = khoa;
		this.hangCho = hangCho;
		this.vaiTroQuery = vaiTroQuery;
		this.suKien = suKien;
	}

	@Transactional
	public void tomTat(Instant now) {
		this.khoa.khoaTran();
		if (this.hangCho.coTomTatSau(now.minus(KHOANG_CACH_TOM_TAT))) {
			log.debug("Chưa tới lượt tóm tắt cảnh báo IP: chưa đủ {} từ thư trước", KHOANG_CACH_TOM_TAT);
			return;
		}
		if (!this.hangCho.coDongCho()) {
			return;
		}
		String ma = this.hangCho.taoTomTat(now);
		List<DongCho> dong = this.hangCho.ganCho(ma);
		PhanTomTatIp sapChan = PhanTomTatIp.tu(MucCanhBaoIp.SAP_CHAN, dong);
		PhanTomTatIp daChan = PhanTomTatIp.tu(MucCanhBaoIp.DA_CHAN, dong);
		List<ThuTomTat> thu = chiaThu(this.vaiTroQuery.nguoiNhanTomTat(), sapChan, daChan);
		canhBaoKhongNguoiNhan(sapChan, thu.stream().anyMatch(ThuTomTat::coSapChan));
		canhBaoKhongNguoiNhan(daChan, thu.stream().anyMatch(ThuTomTat::coDaChan));
		int soIpSapChan = (sapChan != null) ? sapChan.tongSoIp() : 0;
		int soIpDaChan = (daChan != null) ? daChan.tongSoIp() : 0;
		this.hangCho.capNhatTomTat(ma, soIpSapChan, soIpDaChan, thu.size());
		if (!thu.isEmpty()) {
			this.suKien.publishEvent(new TomTatCanhBaoIpDaXep(ma, sapChan, daChan, thu));
		}
		log.info("Đã xếp tóm tắt cảnh báo IP: maTomTat={}, soIpSapChan={}, soIpDaChan={}, soNguoiNhan={}", ma,
				soIpSapChan, soIpDaChan, thu.size());
	}

	/** Mỗi người chỉ nhận phần của mức họ bật công tắc và phần đó có IP (AC-6). */
	private static List<ThuTomTat> chiaThu(List<NguoiNhanTomTat> nguoiNhan, PhanTomTatIp sapChan, PhanTomTatIp daChan) {
		List<ThuTomTat> thu = new ArrayList<>();
		for (NguoiNhanTomTat nguoi : nguoiNhan) {
			boolean coSapChan = nguoi.nhanSapChan() && sapChan != null;
			boolean coDaChan = nguoi.nhanDaChan() && daChan != null;
			if (coSapChan || coDaChan) {
				thu.add(new ThuTomTat(nguoi.email(), coSapChan, coDaChan));
			}
		}
		return thu;
	}

	private static void canhBaoKhongNguoiNhan(PhanTomTatIp phan, boolean coNguoiNhan) {
		if (phan != null && !coNguoiNhan) {
			log.warn("Tóm tắt cảnh báo IP không có người nhận: muc={}, soIp={}", phan.muc(), phan.tongSoIp());
		}
	}

}
