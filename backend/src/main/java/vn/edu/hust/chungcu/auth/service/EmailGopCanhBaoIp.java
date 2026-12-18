package vn.edu.hust.chungcu.auth.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.IpTrongDot;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;

/**
 * Dựng thư gộp cảnh báo IP của một đợt (spec 0041, AC-8, AC-9). Link chỉ dựng từ
 * {@code app.public-url}, không đọc header của request. Mọi giá trị chèn vào HTML đều
 * được escape.
 */
@Component
public class EmailGopCanhBaoIp {

	/** Số IP tối đa liệt kê trong một thư; phần còn lại gộp thành một dòng. */
	static final int TOI_DA_IP = 20;

	private static final String DANH_SACH_SAP_CHAN = "/chan-ip?che-do=dang-dem";

	private static final String DANH_SACH_DA_CHAN = "/chan-ip";

	private static final String GIAI_THICH = "Các IP này được gộp vào một thư để hộp thư của bạn không bị dồn.";

	private static final DateTimeFormatter GIO = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

	private static final Logger log = LoggerFactory.getLogger(EmailGopCanhBaoIp.class);

	private final String publicUrl;

	private final ZoneId timezone;

	private final ChanThuCanhBaoIp chanThu;

	public EmailGopCanhBaoIp(AppProperties properties, ChanThuCanhBaoIp chanThu) {
		this.chanThu = chanThu;
		this.publicUrl = properties.publicUrl();
		this.timezone = properties.timezone();
		if (!coPublicUrl()) {
			log.warn("Thư gộp cảnh báo IP không có link vì app.public-url rỗng");
		}
	}

	public EmailGui dung(DotGopCanhBaoIpDaXep suKien, String nguoiNhan) {
		boolean sapChan = suKien.muc() == MucCanhBaoIp.SAP_CHAN;
		int n = suKien.ip().size();
		String tieuDe = "Cảnh báo: thêm %d IP %s".formatted(n, sapChan ? "sắp bị chặn" : "đã bị chặn");
		String moDau = "Từ %s tới %s, có thêm %d IP %s.".formatted(gio(suKien.moLuc()), gio(suKien.hetLuc()), n,
				sapChan ? "chạm mức sắp bị chặn" : "bị chặn");
		String huongDan = sapChan ? "Nếu đây là mạng tin cậy, bạn có thể xóa bộ đếm trên trang IP bị chặn."
				: "Nếu đây là mạng tin cậy, bạn có thể gỡ chặn sớm trên trang IP bị chặn.";
		List<IpTrongDot> hienThi = suKien.ip().subList(0, Math.min(n, TOI_DA_IP));
		StringBuilder chu = new StringBuilder(moDau).append("\n").append(GIAI_THICH).append("\n\n");
		StringBuilder html = new StringBuilder("""
				<!doctype html>
				<html lang="vi">
				<body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.5;">
				""");
		html.append("<p>")
			.append(HtmlUtils.htmlEscape(moDau))
			.append("</p>\n<p>")
			.append(HtmlUtils.htmlEscape(GIAI_THICH))
			.append("</p>\n<ul>\n");
		for (IpTrongDot ip : hienThi) {
			String dong = dongIp(ip, sapChan);
			String link = linkIp(suKien.muc(), ip.khoaIp());
			chu.append("• ").append(dong).append("\n");
			html.append("<li>").append(chuIpHtml(dong, KhoaIp.hienThi(ip.khoaIp()), link)).append("</li>\n");
			if (link != null) {
				chu.append("  ").append(link).append("\n");
			}
		}
		if (n > TOI_DA_IP) {
			String them = "... và %d IP khác".formatted(n - TOI_DA_IP);
			String link = linkDanhSach(suKien.muc());
			chu.append(them).append("\n");
			html.append("<li>").append(HtmlUtils.htmlEscape(them)).append("</li>\n");
			if (link != null) {
				chu.append("  Xem cả danh sách: ").append(link).append("\n");
				String an = HtmlUtils.htmlEscape(link);
				html.append("<li><a href=\"").append(an).append("\">Xem cả danh sách</a></li>\n");
			}
		}
		html.append("</ul>\n<p>").append(HtmlUtils.htmlEscape(huongDan)).append("</p>\n");
		chu.append("\n").append(huongDan).append("\n").append(this.chanThu.chuThuong(suKien.muc()));
		html.append(this.chanThu.html(suKien.muc())).append("</body>\n</html>\n");
		return new EmailGui(nguoiNhan, tieuDe, chu.toString(), html.toString());
	}

	/** Một dòng IP ở dạng chữ thường, IP đứng đầu rồi tới phần chú thích trong ngoặc. */
	private String dongIp(IpTrongDot ip, boolean sapChan) {
		String loai = (ip.loai() == LoaiChanIp.DANG_NHAP) ? "Đăng nhập sai" : "Quên mật khẩu";
		String moc = gio(ip.mocLuc());
		String chiTiet = sapChan ? "%s, %d/%d lần, bộ đếm tự về 0 lúc %s".formatted(loai, ip.soLan(),
				GioiHanTheoLoai.nguong(ip.loai()), moc) : "%s, bị chặn tới %s".formatted(loai, moc);
		return "%s (%s)".formatted(KhoaIp.hienThi(ip.khoaIp()), chiTiet);
	}

	/** Trong HTML, IP là chữ của thẻ {@code <a>} khi có link; phần chú thích đứng sau. */
	private static String chuIpHtml(String dong, String ip, String link) {
		String phanSau = dong.substring(ip.length());
		if (link == null) {
			return "<strong>" + HtmlUtils.htmlEscape(ip) + "</strong>" + HtmlUtils.htmlEscape(phanSau);
		}
		return "<a href=\"" + HtmlUtils.htmlEscape(link) + "\"><strong>" + HtmlUtils.htmlEscape(ip) + "</strong></a>"
				+ HtmlUtils.htmlEscape(phanSau);
	}

	private String linkIp(MucCanhBaoIp muc, String khoaIp) {
		if (!coPublicUrl()) {
			return null;
		}
		String duongDan = (muc == MucCanhBaoIp.SAP_CHAN) ? EmailCanhBaoIp.DUONG_DAN : EmailCanhBaoIpDaChan.DUONG_DAN;
		return this.publicUrl + duongDan + URLEncoder.encode(khoaIp, StandardCharsets.UTF_8);
	}

	private String linkDanhSach(MucCanhBaoIp muc) {
		if (!coPublicUrl()) {
			return null;
		}
		return this.publicUrl + ((muc == MucCanhBaoIp.SAP_CHAN) ? DANH_SACH_SAP_CHAN : DANH_SACH_DA_CHAN);
	}

	private String gio(Instant moc) {
		return GIO.withZone(this.timezone).format(moc);
	}

	private boolean coPublicUrl() {
		return this.publicUrl != null && !this.publicUrl.isBlank();
	}

}
