package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.auth.repository.GioiHanIpQuenMatKhauRepository;
import vn.edu.hust.chungcu.auth.repository.KetQuaGiuLuot;

/**
 * Giới hạn yêu cầu quên mật khẩu theo IP (spec 0031): giữ lượt đầu luồng yêu cầu và dọn
 * dòng hết tác dụng. Mọi câu chạy ngoài transaction, tự commit; không hoàn lượt.
 */
@Service
public class GioiHanIpQuenMatKhauService {

	private final GioiHanIpQuenMatKhauRepository repository;

	private final Clock clock;

	public GioiHanIpQuenMatKhauService(GioiHanIpQuenMatKhauRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	public LuotIp giuLuot(String khoaIp, Instant now) {
		KetQuaGiuLuot ketQua = this.repository
			.giuLuot(khoaIp, now, GioiHanIpQuenMatKhau.SO_YEU_CAU_TOI_DA, GioiHanIpQuenMatKhau.THOI_GIAN_CHAN)
			.orElse(null);
		if (ketQua == null) {
			return new LuotIp(new LuotThu.LuotThuong(), null);
		}
		return LuotIp.tu(ketQua, now, GioiHanIpQuenMatKhau.THOI_GIAN_CHAN);
	}

	/** Xóa dòng đã hết tác dụng (AC-12); trả số dòng đã xóa. */
	public int donDep() {
		Instant now = Instant.now(this.clock);
		return this.repository.xoaHetTacDung(now.minus(GioiHanIpQuenMatKhau.THOI_GIAN_CHAN), now);
	}

}
