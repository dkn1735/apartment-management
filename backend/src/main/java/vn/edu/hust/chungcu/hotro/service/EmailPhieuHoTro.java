package vn.edu.hust.chungcu.hotro.service;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;

/**
 * Dựng email báo phiếu mới cho BQL (spec 0038, AC-4). Không chứa mô tả chi tiết; link chỉ
 * dựng từ {@code app.public-url}.
 */
@Component
public class EmailPhieuHoTro {

	static final String DUONG_DAN = "/phieu-ho-tro/";

	private static final DateTimeFormatter GIO = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

	private static final Logger log = LoggerFactory.getLogger(EmailPhieuHoTro.class);

	private final String publicUrl;

	private final ZoneId timezone;

	public EmailPhieuHoTro(AppProperties properties) {
		this.publicUrl = properties.publicUrl();
		this.timezone = properties.timezone();
		if (this.publicUrl == null || this.publicUrl.isBlank()) {
			log.warn("Email phiếu hỗ trợ không có link vì app.public-url rỗng");
		}
	}

	public EmailGui dung(PhieuHoTroDaGui suKien, String nguoiNhan) {
		String tieuDe = "Phiếu hỗ trợ mới %s: %s".formatted(suKien.maTicket(), suKien.tieuDe());
		String gui = GIO.withZone(this.timezone).format(suKien.thoiGianGui());
		String link = (this.publicUrl != null && !this.publicUrl.isBlank())
				? this.publicUrl + DUONG_DAN + suKien.maTicket() : null;
		String chuThuong = """
				Có một phiếu yêu cầu hỗ trợ mới ở tòa bạn phụ trách.

				Mã phiếu: %s
				Căn hộ: %s
				Phân loại: %s
				Tiêu đề: %s
				Thời gian gửi: %s
				""".formatted(suKien.maTicket(), suKien.maCanHo(), suKien.phanLoaiSuCo(), suKien.tieuDe(), gui)
				+ ((link != null) ? "\nXem chi tiết phiếu:\n" + link + "\n" : "");
		String html = """
				<!doctype html>
				<html lang="vi">
				<body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.5;">
				<p>Có một phiếu yêu cầu hỗ trợ mới ở tòa bạn phụ trách.</p>
				<ul>
				<li>Mã phiếu: <strong>%s</strong></li>
				<li>Căn hộ: %s</li>
				<li>Phân loại: %s</li>
				<li>Tiêu đề: %s</li>
				<li>Thời gian gửi: %s</li>
				</ul>
				%s</body>
				</html>
				""".formatted(HtmlUtils.htmlEscape(suKien.maTicket()), HtmlUtils.htmlEscape(suKien.maCanHo()),
				HtmlUtils.htmlEscape(suKien.phanLoaiSuCo()), HtmlUtils.htmlEscape(suKien.tieuDe()),
				HtmlUtils.htmlEscape(gui), nutHtml(link));
		return new EmailGui(nguoiNhan, tieuDe, chuThuong, html);
	}

	private static String nutHtml(String link) {
		if (link == null) {
			return "";
		}
		String an = HtmlUtils.htmlEscape(link);
		return """
				<p><a href="%s" style="display: inline-block; padding: 10px 16px; background: #1d4ed8; color: #ffffff; \
				text-decoration: none; border-radius: 6px;">Xem chi tiết phiếu</a></p>
				<p>Nếu nút không bấm được, hãy mở link này:<br><a href="%s">%s</a></p>
				""".formatted(an, an, an);
	}

}
