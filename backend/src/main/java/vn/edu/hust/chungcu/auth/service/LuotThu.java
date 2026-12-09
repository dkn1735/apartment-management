package vn.edu.hust.chungcu.auth.service;

import java.time.Duration;
import java.time.Instant;
import vn.edu.hust.chungcu.auth.repository.KetQuaGiuLuot;

/** Kết quả giữ lượt của một lần đăng nhập (spec 0009, mục Luồng đăng nhập mới). */
public sealed interface LuotThu {

	/** Đang khóa tới {@code khoaDen}: trả 429, không so mật khẩu, không ghi gì. */
	record DangKhoa(Instant khoaDen) implements LuotThu {
	}

	/** Lượt thứ N vừa đặt khóa tới {@code khoaDen}; vẫn so mật khẩu. */
	record LuotCuoi(Instant khoaDen) implements LuotThu {
	}

	/** Lượt thường, được so mật khẩu. */
	record LuotThuong() implements LuotThu {
	}

	/**
	 * Đọc kết quả câu giữ lượt (spec 0009): đang khóa, lượt đặt khóa, hoặc lượt thường.
	 * Dùng chung cho khóa theo tài khoản và khóa theo IP (spec 0030).
	 */
	static LuotThu tu(KetQuaGiuLuot ketQua, Instant now, Duration thoiGian) {
		if (ketQua.vuaKhoa() == null) {
			return (ketQua.khoaCu() != null) ? new DangKhoa(ketQua.khoaCu()) : new LuotThuong();
		}
		return ketQua.vuaKhoa() ? new LuotCuoi(now.plus(thoiGian)) : new LuotThuong();
	}

}
