package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;

/**
 * Cảnh báo chủ động khi IP sắp bị chặn (spec 0035): lọc trước để lượt không cần cảnh báo
 * không tốn câu SQL nào (AC-10), và nuốt mọi lỗi để luồng đăng nhập hay quên mật khẩu
 * chạy như không có tính năng này (AC-9).
 */
@Service
public class CanhBaoIpService {

	private static final Logger log = LoggerFactory.getLogger(CanhBaoIpService.class);

	private final CanhBaoIpGhi ghi;

	public CanhBaoIpService(CanhBaoIpGhi ghi) {
		this.ghi = ghi;
	}

	/** Gọi sau một lượt thường của IP; không bao giờ ném lỗi. */
	public void xet(LoaiChanIp loai, String khoaIp, LuotIp luotIp, Instant now) {
		if (!(luotIp.luot() instanceof LuotThu.LuotThuong) || !luotIp.chuaCanhBao()
				|| !GioiHanTheoLoai.sapBiChan(luotIp.soLanMoi(), GioiHanTheoLoai.nguong(loai))
				|| KhoaIp.KHONG_RO.equals(khoaIp)) {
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

}
