package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Ghi nhật ký kiểm toán kèm log của luồng đăng nhập thất bại (spec 0004, 0007, 0009,
 * 0030). Không log và không ghi định danh, hash của định danh hay mật khẩu.
 */
@Component
class NhatKyDangNhap {

	private static final Logger log = LoggerFactory.getLogger(NhatKyDangNhap.class);

	private final NhatKyService nhatKy;

	NhatKyDangNhap(NhatKyService nhatKy) {
		this.nhatKy = nhatKy;
	}

	/** {@code maNguoiDung} null khi không xác định được tài khoản (spec 0007, AC-3). */
	void ghiThatBai(String maNguoiDung, String lyDo) {
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.AUTH_DANG_NHAP_THAT_BAI, maNguoiDung,
				DoiTuongTacDong.nguoiDung(maNguoiDung), new ChiTietDangNhapThatBai(lyDo)));
	}

	/** Lượt sai thứ N của tài khoản có thật vừa đặt khóa (spec 0009, AC-11, AC-17). */
	void ghiKhoaTam(String maNguoiDung, Instant khoaDen) {
		log.info("Khóa tạm đăng nhập: maNguoiDung={}", maNguoiDung);
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.AUTH_KHOA_TAM_DANG_NHAP, maNguoiDung,
				DoiTuongTacDong.nguoiDung(maNguoiDung), new ChiTietKhoaTam(khoaDen)));
	}

	/**
	 * Lượt thứ 20 của một IP vừa đặt chặn và kết thúc bằng lỗi (spec 0030, AC-10, AC-11).
	 */
	void ghiChanIp(String khoaIp, Instant chanDen) {
		log.info("Chặn IP đăng nhập: khoaIp={}, chanDen={}", khoaIp, chanDen);
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.AUTH_CHAN_IP_DANG_NHAP, null, DoiTuongTacDong.diaChiIp(),
				new ChiTietChanIp(khoaIp, chanDen)));
	}

}
