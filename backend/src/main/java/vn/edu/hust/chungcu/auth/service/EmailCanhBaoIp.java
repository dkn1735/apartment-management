package vn.edu.hust.chungcu.auth.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;

/**
 * Dựng email cảnh báo IP sắp bị chặn (spec 0035, AC-7). Link chỉ dựng từ
 * {@code app.public-url}, không đọc header của request.
 */
@Component
public class EmailCanhBaoIp {

	static final String DUONG_DAN = "/chan-ip?che-do=dang-dem&q=";

	private static final String HUONG_DAN = "Bộ đếm tự về 0 lúc này nếu IP không thử thêm; "
			+ "nếu đây là mạng tin cậy, bạn có thể xóa bộ đếm trên trang IP bị chặn.";

	private static final DateTimeFormatter GIO = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

	private static final Logger log = LoggerFactory.getLogger(EmailCanhBaoIp.class);

	private final String publicUrl;

	private final ZoneId timezone;

	private final ChanThuCanhBaoIp chanThu;

	public EmailCanhBaoIp(AppProperties properties, ChanThuCanhBaoIp chanThu) {
		this.chanThu = chanThu;
		this.publicUrl = properties.publicUrl();
		this.timezone = properties.timezone();
		if (!coPublicUrl()) {
			log.warn("Cảnh báo IP không có link vì app.public-url rỗng");
		}
	}

	public EmailGui dung(CanhBaoIpDaXep suKien, String nguoiNhan) {
		boolean dangNhap = suKien.loai() == LoaiChanIp.DANG_NHAP;
		String ip = KhoaIp.hienThi(suKien.khoaIp());
		String tieuDe = "Cảnh báo: IP %s sắp bị chặn %s".formatted(ip, dangNhap ? "đăng nhập" : "quên mật khẩu");
		String dongIp = ip.endsWith("/64") ? ip + " (cả dải /64)" : ip;
		String loai = dangNhap ? "Đăng nhập sai" : "Quên mật khẩu";
		String soLan = "%d / %d lần".formatted(suKien.soLan(), suKien.nguong());
		String hetDem = GIO.withZone(this.timezone).format(suKien.hetDemLuc());
		String link = coPublicUrl()
				? this.publicUrl + DUONG_DAN + URLEncoder.encode(suKien.khoaIp(), StandardCharsets.UTF_8) : null;
		String chuThuong = """
				Một địa chỉ IP sắp bị chặn.

				IP: %s
				Loại: %s
				Số lần: %s
				Bộ đếm tự về 0 lúc: %s

				%s
				""".formatted(dongIp, loai, soLan, hetDem, HUONG_DAN)
				+ ((link != null) ? "\nXem trên trang IP bị chặn:\n" + link + "\n" : "")
				+ this.chanThu.chuThuong(MucCanhBaoIp.SAP_CHAN);
		String html = """
				<!doctype html>
				<html lang="vi">
				<body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.5;">
				<p>Một địa chỉ IP sắp bị chặn.</p>
				<ul>
				<li>IP: <strong>%s</strong></li>
				<li>Loại: %s</li>
				<li>Số lần: %s</li>
				<li>Bộ đếm tự về 0 lúc: %s</li>
				</ul>
				<p>%s</p>
				%s%s</body>
				</html>
				""".formatted(HtmlUtils.htmlEscape(dongIp), HtmlUtils.htmlEscape(loai), HtmlUtils.htmlEscape(soLan),
				HtmlUtils.htmlEscape(hetDem), HtmlUtils.htmlEscape(HUONG_DAN), nutHtml(link),
				this.chanThu.html(MucCanhBaoIp.SAP_CHAN));
		return new EmailGui(nguoiNhan, tieuDe, chuThuong, html);
	}

	private boolean coPublicUrl() {
		return this.publicUrl != null && !this.publicUrl.isBlank();
	}

	private static String nutHtml(String link) {
		if (link == null) {
			return "";
		}
		String an = HtmlUtils.htmlEscape(link);
		return """
				<p><a href="%s" style="display: inline-block; padding: 10px 16px; background: #1d4ed8; color: #ffffff; \
				text-decoration: none; border-radius: 6px;">Xem trên trang IP bị chặn</a></p>
				<p>Nếu nút không bấm được, hãy mở link này:<br><a href="%s">%s</a></p>
				""".formatted(an, an, an);
	}

}
