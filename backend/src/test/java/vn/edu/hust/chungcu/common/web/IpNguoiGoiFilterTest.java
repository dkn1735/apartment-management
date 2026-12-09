package vn.edu.hust.chungcu.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.ServletException;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.chungcu.common.config.AppProperties;

/** Lọc IP người gọi (spec 0030, AC-13, AC-14). */
class IpNguoiGoiFilterTest {

	@Test
	void tatThiGiuIpKetNoi() throws Exception {
		assertThat(chay(false, "9.9.9.9", "10.0.0.5")).isEqualTo("10.0.0.5");
	}

	@Test
	void batThiLayPhanTuPhaiNhat() throws Exception {
		assertThat(chay(true, "9.9.9.9, 203.0.113.7", "172.18.0.5")).isEqualTo("203.0.113.7");
		assertThat(chay(true, " 9.9.9.9 , 203.0.113.7 , ", "172.18.0.5")).isEqualTo("203.0.113.7");
	}

	@Test
	void nhieuDongHeaderGopTheoThuTu() throws Exception {
		assertThat(chay(true, new String[] { "9.9.9.9", "203.0.113.7" }, "172.18.0.5")).isEqualTo("203.0.113.7");
	}

	@Test
	void headerRacHoacThieuThiDungIpKetNoi() throws Exception {
		assertThat(chay(true, "abc", "172.18.0.5")).isEqualTo("172.18.0.5");
		assertThat(chay(true, new String[0], "172.18.0.5")).isEqualTo("172.18.0.5");
	}

	private static String chay(boolean tin, String header, String remote) throws Exception {
		return chay(tin, new String[] { header }, remote);
	}

	private static String chay(boolean tin, String[] header, String remote) throws ServletException, IOException {
		IpNguoiGoiFilter filter = new IpNguoiGoiFilter(
				new AppProperties(null, null, null, null, null, new AppProperties.Proxy(tin)));
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setRemoteAddr(remote);
		for (String h : header) {
			request.addHeader("X-Forwarded-For", h);
		}
		AtomicReference<String> ip = new AtomicReference<>();
		filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain() {
			@Override
			public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
				ip.set(req.getRemoteAddr());
			}
		});
		return ip.get();
	}

}
