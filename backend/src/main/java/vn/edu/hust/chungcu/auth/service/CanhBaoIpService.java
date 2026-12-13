package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Cảnh báo chủ động khi IP sắp bị chặn (spec 0035) hoặc đã bị chặn (spec 0036): lọc trước
 * để lượt không cần cảnh báo không tốn câu SQL nào (AC-10), và nuốt mọi lỗi để luồng đăng
 * nhập hay quên mật khẩu chạy như không có tính năng này (AC-9).
 */
@Service
public class CanhBaoIpService {

	private static final Logger log = LoggerFactory.getLogger(CanhBaoIpService.class);

	private final CanhBaoIpGhi ghi;

	public CanhBaoIpService(CanhBaoIpGhi ghi) {
		this.ghi = ghi;
	}

	/**
	 * Gọi sau một lượt không bị từ chối của IP; không bao giờ ném lỗi. Lượt đặt chặn đi
	 * đường "đã bị chặn" (spec 0036, AC-6), lượt thường xét "sắp bị chặn".
	 */
	public void xet(LoaiChanIp loai, String khoaIp, LuotIp luotIp, Instant now) {
		if (KhoaIp.KHONG_RO.equals(khoaIp)) {
			return;
		}
		if (luotIp.luot() instanceof LuotThu.LuotCuoi cuoi) {
			xetDaChan(loai, khoaIp, cuoi.khoaDen(), now);
			return;
		}
		if (!(luotIp.luot() instanceof LuotThu.LuotThuong) || !luotIp.chuaCanhBao()
				|| !GioiHanTheoLoai.sapBiChan(luotIp.soLanMoi(), GioiHanTheoLoai.nguong(loai))) {
			return;
		}
		try {
			this.ghi.xepGui(loai, khoaIp, now);
		}
		catch (RuntimeException ex) {
			log.error("Xét cảnh báo IP sắp bị chặn thất bại: loai={}, khoaIp={}, loi={}", loai, khoaIp,
					ex.getClass().getName());
		}
	}

	private void xetDaChan(LoaiChanIp loai, String khoaIp, Instant chanDen, Instant now) {
		try {
			this.ghi.xepGuiDaChan(loai, khoaIp, chanDen, now);
		}
		catch (RuntimeException ex) {
			log.error("Xét cảnh báo IP đã bị chặn thất bại: loai={}, khoaIp={}, loi={}", loai, khoaIp,
					ex.getClass().getName());
		}
	}

}
