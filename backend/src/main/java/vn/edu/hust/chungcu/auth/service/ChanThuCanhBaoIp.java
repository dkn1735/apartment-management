package vn.edu.hust.chungcu.auth.service;

import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.common.config.AppProperties;

/**
 * Chân thư của hai loại thư cảnh báo IP (spec 0036, AC-10): vì sao nhận và đổi ở đâu.
 * Link chỉ dựng từ {@code app.public-url}; rỗng thì bỏ link.
 */
@Component
public class ChanThuCanhBaoIp {

	static final String DUONG_DAN_HO_SO = "/ho-so#ho-so-canh-bao-ip";

	private final String publicUrl;

	public ChanThuCanhBaoIp(AppProperties properties) {
		this.publicUrl = properties.publicUrl();
	}

	String chuThuong(MucCanhBaoIp muc) {
		String link = link();
		return "\n" + lyDo(muc) + ((link != null) ? " Đổi tùy chọn tại trang Hồ sơ: " + link : "") + "\n";
	}

	String html(MucCanhBaoIp muc) {
		String link = link();
		String doi = "";
		if (link != null) {
			String an = HtmlUtils.htmlEscape(link);
			doi = " Đổi tùy chọn tại trang Hồ sơ: <a href=\"%s\">%s</a>".formatted(an, an);
		}
		return "<p style=\"font-size: 12px; color: #6b7280;\">" + HtmlUtils.htmlEscape(lyDo(muc), "UTF-8") + doi
				+ "</p>\n";
	}

	private String link() {
		return (this.publicUrl != null && !this.publicUrl.isBlank()) ? this.publicUrl + DUONG_DAN_HO_SO : null;
	}

	private static String lyDo(MucCanhBaoIp muc) {
		String ten = switch (muc) {
			case SAP_CHAN -> "cảnh báo IP sắp bị chặn";
			case DA_CHAN -> "cảnh báo IP đã bị chặn";
		};
		return "Bạn nhận thư này vì đang bật " + ten + ".";
	}

}
