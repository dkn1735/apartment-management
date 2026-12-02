package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.thongbaophi.repository.PhatHanhQuery;

/**
 * Dựng email thông báo phí từ text block, không template engine (spec 0026, AC-14). Kỳ in
 * {@code MM/yyyy}, ngày {@code dd/MM/yyyy}, tiền {@code 1.200.000 đ}. Link chỉ dựng từ
 * {@code app.public-url}. Mọi giá trị chèn vào HTML được escape. Số tiền và hạn đọc từ
 * {@code thong_bao_phi} lúc gửi.
 */
@Component
class EmailThongBaoPhi {

	static final String DUONG_DAN = "/phi-cua-toi/";

	private static final DateTimeFormatter THANG = DateTimeFormatter.ofPattern("MM/yyyy");

	private static final DateTimeFormatter NGAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private final String publicUrl;

	EmailThongBaoPhi(AppProperties properties) {
		this.publicUrl = properties.publicUrl();
	}

	EmailGui dung(ThongTinCuDan cuDan, PhatHanhQuery.DuLieuEmail d) {
		String ky = THANG.format(YearMonth.parse(d.kyTinhPhi()));
		String han = NGAY.format(d.han());
		String tien = tien(d.tong());
		String link = this.publicUrl + DUONG_DAN + d.maThongBaoPhi();
		String tieuDe = "Thông báo phí kỳ " + ky + " căn hộ " + d.maCanHo();
		String chuThuong = """
				Xin chào %s,

				Căn hộ %s có thông báo phí kỳ %s.
				Số tiền phải thu: %s
				Hạn thanh toán: %s

				Xem chi tiết tại link dưới đây (cần đăng nhập):

				%s
				""".formatted(cuDan.hoTen(), d.maCanHo(), ky, tien, han, link);
		String linkHtml = HtmlUtils.htmlEscape(link);
		String html = """
				<!doctype html>
				<html lang="vi">
				<body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.5;">
				<p>Xin chào %s,</p>
				<p>Căn hộ <strong>%s</strong> có thông báo phí kỳ <strong>%s</strong>.</p>
				<p>Số tiền phải thu: <strong>%s</strong><br>Hạn thanh toán: <strong>%s</strong></p>
				<p><a href="%s" style="display: inline-block; padding: 10px 16px; background: #1d4ed8; color: #ffffff; \
				text-decoration: none; border-radius: 6px;">Xem chi tiết</a></p>
				<p>Nếu nút không bấm được, hãy mở link này (cần đăng nhập):<br><a href="%s">%s</a></p>
				</body>
				</html>
				""".formatted(HtmlUtils.htmlEscape(cuDan.hoTen()), HtmlUtils.htmlEscape(d.maCanHo()),
				HtmlUtils.htmlEscape(ky), HtmlUtils.htmlEscape(tien), HtmlUtils.htmlEscape(han), linkHtml, linkHtml,
				linkHtml);
		return new EmailGui(cuDan.email(), tieuDe, chuThuong, html);
	}

	/** {@code 1.200.000 đ}: dấu chấm ngăn nhóm, không phụ thuộc locale máy. */
	static String tien(BigDecimal so) {
		DecimalFormatSymbols ky = DecimalFormatSymbols.getInstance(Locale.ROOT);
		ky.setGroupingSeparator('.');
		return new DecimalFormat("#,##0", ky).format(so) + " đ";
	}

}
