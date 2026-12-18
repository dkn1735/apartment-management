package vn.edu.hust.chungcu.auth.service;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.common.config.AppProperties;

/**
 * Chân thư của các thư cảnh báo IP (spec 0036 AC-10, spec 0040 AC-8): vì sao nhận và đổi
 * ở đâu. Link chỉ dựng từ {@code app.public-url}; rỗng thì bỏ link.
 */
@Component
public class ChanThuCanhBaoIp {

	static final String DUONG_DAN_HO_SO = "/ho-so#ho-so-canh-bao-ip";

	private final String publicUrl;

	public ChanThuCanhBaoIp(AppProperties properties) {
		this.publicUrl = properties.publicUrl();
	}

	/** Chân thư của thư từng IP; đầu ra giữ nguyên từng chữ so với spec 0036. */
	String chuThuong(MucCanhBaoIp muc) {
		return chuThuong(lyDo(muc));
	}

	String html(MucCanhBaoIp muc) {
		return html(lyDo(muc));
	}

	/** Chân thư của thư tóm tắt, nhắc công tắc tóm tắt (spec 0040, AC-8). */
	String chuThuongTomTat(Set<MucCanhBaoIp> muc) {
		return chuThuong(lyDoTomTat(muc));
	}

	String htmlTomTat(Set<MucCanhBaoIp> muc) {
		return html(lyDoTomTat(muc));
	}

	private String chuThuong(String lyDo) {
		String link = link();
		return "\n" + lyDo + ((link != null) ? " Đổi tùy chọn tại trang Hồ sơ: " + link : "") + "\n";
	}

	private String html(String lyDo) {
		String link = link();
		String doi = "";
		if (link != null) {
			String an = HtmlUtils.htmlEscape(link);
			doi = " Đổi tùy chọn tại trang Hồ sơ: <a href=\"%s\">%s</a>".formatted(an, an);
		}
		return "<p style=\"font-size: 12px; color: #6b7280;\">" + HtmlUtils.htmlEscape(lyDo, "UTF-8") + doi + "</p>\n";
	}

	private String link() {
		return (this.publicUrl != null && !this.publicUrl.isBlank()) ? this.publicUrl + DUONG_DAN_HO_SO : null;
	}

	private static String lyDo(MucCanhBaoIp muc) {
		return "Bạn nhận thư này vì đang bật cảnh báo IP " + tenMuc(muc) + ".";
	}

	private static String lyDoTomTat(Set<MucCanhBaoIp> muc) {
		List<String> ten = Stream
			.concat(Stream.of("cảnh báo vượt trần"), muc.stream().sorted().map((m) -> "cảnh báo IP " + tenMuc(m)))
			.toList();
		String dau = String.join(", ", ten.subList(0, ten.size() - 1));
		return "Bạn nhận thư này vì đang bật thư tóm tắt khi " + dau + " và " + ten.get(ten.size() - 1) + ".";
	}

	private static String tenMuc(MucCanhBaoIp muc) {
		return switch (muc) {
			case SAP_CHAN -> "sắp bị chặn";
			case DA_CHAN -> "đã bị chặn";
		};
	}

}
