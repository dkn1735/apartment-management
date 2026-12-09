package vn.edu.hust.chungcu.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.InetAddress;
import java.util.Enumeration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.hust.chungcu.common.config.AppProperties;

/**
 * Khi {@code app.proxy.tin-x-forwarded-for} bật (chỉ ở bản prod, sau Caddy), cho
 * {@code getRemoteAddr()} trả IP do proxy ghi: phần tử khác rỗng bên phải nhất của
 * {@code X-Forwarded-For} (spec 0030, AC-14). Đây là nơi duy nhất của backend đọc header
 * đó; các nơi khác vẫn chỉ gọi {@code getRemoteAddr()} (spec 0029). Tắt thì không làm gì.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class IpNguoiGoiFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(IpNguoiGoiFilter.class);

	private static final String HEADER = "X-Forwarded-For";

	private final boolean tin;

	public IpNguoiGoiFilter(AppProperties properties) {
		this.tin = properties.proxy().tinXForwardedFor();
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		if (!this.tin) {
			chain.doFilter(request, response);
			return;
		}
		String ip = phanTuPhaiNhat(request);
		if (ip == null) {
			chain.doFilter(request, response);
			return;
		}
		chain.doFilter(new HttpServletRequestWrapper(request) {
			@Override
			public String getRemoteAddr() {
				return ip;
			}
		}, response);
	}

	/** IP hợp lệ bên phải nhất của header, hoặc {@code null} để dùng IP kết nối. */
	private static String phanTuPhaiNhat(HttpServletRequest request) {
		Enumeration<String> dong = request.getHeaders(HEADER);
		String cuoi = null;
		boolean coHeader = false;
		while (dong != null && dong.hasMoreElements()) {
			coHeader = true;
			for (String phanTu : dong.nextElement().split(",")) {
				String gon = phanTu.strip();
				if (!gon.isEmpty()) {
					cuoi = gon;
				}
			}
		}
		if (!coHeader) {
			log.debug("Request không có X-Forwarded-For, dùng IP kết nối");
			return null;
		}
		if (cuoi != null && laIp(cuoi)) {
			return cuoi;
		}
		log.warn("X-Forwarded-For không hợp lệ, dùng IP kết nối");
		return null;
	}

	private static boolean laIp(String chuoi) {
		try {
			InetAddress.ofLiteral(chuoi);
			return true;
		}
		catch (IllegalArgumentException ex) {
			return false;
		}
	}

}
