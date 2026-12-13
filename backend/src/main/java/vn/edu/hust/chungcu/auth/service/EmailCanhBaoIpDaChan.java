package vn.edu.hust.chungcu.auth.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;

/**
 * Dựng email "IP đã bị chặn" (spec 0036, AC-9). Link mở tab "Đang chặn" của
 * {@code /chan-ip}, chỉ dựng từ {@code app.public-url}.
 */
@Component
public class EmailCanhBaoIpDaChan {

	static final String DUONG_DAN = "/chan-ip?q=";

	private static final String HUONG_DAN = "Nếu đây là mạng tin cậy, bạn có thể gỡ chặn sớm trên trang IP bị chặn.";

	private static final DateTimeFormatter GIO = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

	private final String publicUrl;

	private final ZoneId timezone;

	private final ChanThuCanhBaoIp chanThu;

	public EmailCanhBaoIpDaChan(AppProperties properties, ChanThuCanhBaoIp chanThu) {
		this.publicUrl = properties.publicUrl();
		this.timezone = properties.timezone();
		this.chanThu = chanThu;
	}

	public EmailGui dung(CanhBaoIpDaChan suKien, String nguoiNhan) {
		boolean dangNhap = suKien.loai() == LoaiChanIp.DANG_NHAP;
		String ip = KhoaIp.hienThi(suKien.khoaIp());
		String tieuDe = "Đã chặn: IP %s bị chặn %s".formatted(ip, dangNhap ? "đăng nhập" : "quên mật khẩu");
		String dongIp = ip.endsWith("/64") ? ip + " (cả dải /64)" : ip;
		String loai = dangNhap ? "Đăng nhập sai" : "Quên mật khẩu";
		String soLan = "Đã chạm %d lần trong %d phút".formatted(suKien.nguong(), suKien.thoiGian().toMinutes());
		String chanDen = GIO.withZone(this.timezone).format(suKien.chanDen());
		String link = (this.publicUrl != null && !this.publicUrl.isBlank())
				? this.publicUrl + DUONG_DAN + URLEncoder.encode(suKien.khoaIp(), StandardCharsets.UTF_8) : null;
		String chuThuong = """
				Một địa chỉ IP đã bị chặn.

				IP: %s
				Loại: %s
				%s
				Bị chặn đến %s

				%s
				""".formatted(dongIp, loai, soLan, chanDen, HUONG_DAN)
				+ ((link != null) ? "\nXem trên trang IP bị chặn:\n" + link + "\n" : "")
				+ this.chanThu.chuThuong(MucCanhBaoIp.DA_CHAN);
		String html = """
				<!doctype html>
				<html lang="vi">
				<body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.5;">
				<p>Một địa chỉ IP đã bị chặn.</p>
				<ul>
				<li>IP: <strong>%s</strong></li>
				<li>Loại: %s</li>
				<li>%s</li>
				<li>Bị chặn đến %s</li>
				</ul>
				<p>%s</p>
				%s%s</body>
				</html>
				""".formatted(HtmlUtils.htmlEscape(dongIp), HtmlUtils.htmlEscape(loai), HtmlUtils.htmlEscape(soLan),
				HtmlUtils.htmlEscape(chanDen), HtmlUtils.htmlEscape(HUONG_DAN), nutHtml(link),
				this.chanThu.html(MucCanhBaoIp.DA_CHAN));
		return new EmailGui(nguoiNhan, tieuDe, chuThuong, html);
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
