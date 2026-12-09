package vn.edu.hust.chungcu.auth.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import vn.edu.hust.chungcu.common.error.ApiException;

/**
 * Ngưỡng và thời gian của giới hạn yêu cầu đặt lại mật khẩu theo IP (spec 0031). Frontend
 * không cần giá trị này: câu báo lấy số phút từ {@code Retry-After}.
 */
public final class GioiHanIpQuenMatKhau {

	/** Lượt thứ {@code N} trong cửa sổ thì chặn. */
	public static final int SO_YEU_CAU_TOI_DA = 10;

	/** Thời gian chặn, cũng là cửa sổ đếm. */
	public static final Duration THOI_GIAN_CHAN = Duration.ofMinutes(60);

	private GioiHanIpQuenMatKhau() {
	}

	/** Lỗi 429 kèm {@code Retry-After}; cùng response cho mọi email (AC-3). */
	public static ApiException biChan(Instant now, Instant chanDen) {
		HttpHeaders headers = new HttpHeaders();
		headers.set(HttpHeaders.RETRY_AFTER, Long.toString(KhoaTamDangNhap.retryAfter(now, chanDen)));
		return new ApiException(HttpStatus.TOO_MANY_REQUESTS, AuthErrorCodes.AUTH_RESET_IP_RATE_LIMITED,
				AuthErrorCodes.AUTH_RESET_IP_RATE_LIMITED_MESSAGE, List.of(), headers);
	}

}
