package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.auth.repository.GioiHanIpRepository;
import vn.edu.hust.chungcu.auth.repository.KetQuaGiuLuot;

/**
 * Giới hạn đăng nhập theo IP (spec 0030): giữ lượt đầu luồng đăng nhập, hoàn lượt khi mật
 * khẩu khớp, dọn dòng hết tác dụng. Mọi câu chạy ngoài transaction, tự commit.
 */
@Service
public class GioiHanIpDangNhapService {

	private final GioiHanIpRepository repository;

	private final Clock clock;

	public GioiHanIpDangNhapService(GioiHanIpRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	/**
	 * Kết quả giữ lượt kèm mốc lần sai cuối trước lượt này, để hoàn lượt trả lại đúng mốc
	 * (AC-3).
	 */
	public record LuotIp(LuotThu luot, Instant lanSaiCu) {
	}

	public LuotIp giuLuot(String khoaIp, Instant now) {
		KetQuaGiuLuot ketQua = this.repository
			.giuLuot(khoaIp, now, GioiHanIpDangNhap.SO_LAN_SAI_TOI_DA, GioiHanIpDangNhap.THOI_GIAN_CHAN)
			.orElse(null);
		if (ketQua == null) {
			return new LuotIp(new LuotThu.LuotThuong(), null);
		}
		return new LuotIp(LuotThu.tu(ketQua, now, GioiHanIpDangNhap.THOI_GIAN_CHAN), ketQua.lanSaiCu());
	}

	/** Mật khẩu khớp: trả lại lượt vừa giữ (AC-3). */
	public void hoanLuot(String khoaIp, LuotIp luotIp, Instant now) {
		switch (luotIp.luot()) {
			case LuotThu.LuotCuoi cuoi -> this.repository.hoanLuotDatChan(khoaIp, GioiHanIpDangNhap.SO_LAN_SAI_TOI_DA,
					luotIp.lanSaiCu(), cuoi.khoaDen());
			case LuotThu.LuotThuong ignored -> this.repository.hoanLuotThuong(khoaIp, luotIp.lanSaiCu(), now);
			case LuotThu.DangKhoa ignored -> {
				// Lượt bị chặn không giữ gì nên không có gì để hoàn
			}
		}
	}

	/** Xóa dòng đã hết tác dụng (AC-12); trả số dòng đã xóa. */
	public int donDep() {
		Instant now = Instant.now(this.clock);
		return this.repository.xoaHetTacDung(now.minus(GioiHanIpDangNhap.THOI_GIAN_CHAN), now);
	}

}
