package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.email.EmailGui;

/**
 * Dựng email tóm tắt cảnh báo IP vượt trần (spec 0037, AC-7, AC-8). Thư không chứa tài
 * khoản hay email bị dò; link chỉ dựng từ {@code app.public-url}, rỗng thì bỏ link.
 */
@Component
public class EmailTomTatCanhBaoIp {

	static final String DUONG_DAN_SAP_CHAN = "/chan-ip?che-do=dang-dem";

	static final String DUONG_DAN_DA_CHAN = "/chan-ip";

	private static final String HUONG_DAN_SAP_CHAN = "Các IP này đã chạm 3/4 ngưỡng nhưng không có thư riêng "
			+ "vì trần cảnh báo đã đầy. Nếu có mạng tin cậy, bạn có thể xóa bộ đếm trên trang IP bị chặn.";

	private static final String HUONG_DAN_DA_CHAN = "Các IP này đã bị chặn nhưng không có thư riêng "
			+ "vì trần cảnh báo đã đầy. Nếu có mạng tin cậy, bạn có thể gỡ chặn sớm trên trang IP bị chặn.";

	private static final DateTimeFormatter GIO = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

	private final String publicUrl;

	private final ZoneId timezone;

	private final ChanThuCanhBaoIp chanThu;

	public EmailTomTatCanhBaoIp(AppProperties properties, ChanThuCanhBaoIp chanThu) {
		this.chanThu = chanThu;
		this.publicUrl = properties.publicUrl();
		this.timezone = properties.timezone();
	}

	public EmailGui dung(TomTatCanhBaoIpDaXep suKien, ThuTomTat thu) {
		List<PhanTomTatIp> phan = new ArrayList<>();
		if (thu.coSapChan()) {
			phan.add(suKien.sapChan());
		}
		if (thu.coDaChan()) {
			phan.add(suKien.daChan());
		}
		Set<MucCanhBaoIp> muc = EnumSet.noneOf(MucCanhBaoIp.class);
		phan.forEach((p) -> muc.add(p.muc()));
		int soIp = phan.stream().mapToInt(PhanTomTatIp::tongSoIp).sum();
		String tieuDe = "Cảnh báo: đang bị dò từ nhiều IP (%d IP chưa được báo)".formatted(soIp);
		String chuThuong = String.join("\n", phan.stream().map(this::phanChuThuong).toList())
				+ this.chanThu.chuThuongTomTat(muc);
		String html = """
				<!doctype html>
				<html lang="vi">
				<body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.5;">
				%s%s</body>
				</html>
				""".formatted(String.join("", phan.stream().map(this::phanHtml).toList()),
				this.chanThu.htmlTomTat(muc));
		return new EmailGui(thu.email(), tieuDe, chuThuong, html);
	}

	private String phanChuThuong(PhanTomTatIp phan) {
		StringBuilder sb = new StringBuilder(tieuDePhan(phan.muc())).append('\n');
		soLieu(phan).forEach((dong) -> sb.append(dong).append('\n'));
		dongIp(phan).forEach((dong) -> sb.append("• ").append(dong).append('\n'));
		sb.append(huongDan(phan.muc())).append('\n');
		String link = link(phan.muc());
		if (link != null) {
			sb.append("Xem trên trang IP bị chặn:\n").append(link).append('\n');
		}
		return sb.toString();
	}

	private String phanHtml(PhanTomTatIp phan) {
		StringBuilder sb = new StringBuilder("<h3>").append(escape(tieuDePhan(phan.muc()))).append("</h3>\n");
		soLieu(phan).forEach((dong) -> sb.append("<p>").append(escape(dong)).append("</p>\n"));
		sb.append("<ul>\n");
		dongIp(phan).forEach((dong) -> sb.append("<li>").append(escape(dong)).append("</li>\n"));
		sb.append("</ul>\n<p>").append(escape(huongDan(phan.muc()))).append("</p>\n");
		String link = link(phan.muc());
		if (link != null) {
			String an = escape(link);
			sb.append("<p>Xem trên trang IP bị chặn: <a href=\"%s\">%s</a></p>\n".formatted(an, an));
		}
		return sb.toString();
	}

	private List<String> soLieu(PhanTomTatIp phan) {
		List<String> dong = new ArrayList<>();
		if (phan.soIpDangNhap() > 0) {
			dong.add("Đăng nhập sai: %d IP".formatted(phan.soIpDangNhap()));
		}
		if (phan.soIpQuenMatKhau() > 0) {
			dong.add("Quên mật khẩu: %d IP".formatted(phan.soIpQuenMatKhau()));
		}
		dong.add("Tổng số lần cảnh báo bị bỏ: %d".formatted(phan.tongLanBo()));
		dong.add(khoangThoiGian(phan.tu(), phan.den()));
		return dong;
	}

	private String khoangThoiGian(Instant tu, Instant den) {
		DateTimeFormatter dinhDang = GIO.withZone(this.timezone);
		if (tu.truncatedTo(ChronoUnit.MINUTES).equals(den.truncatedTo(ChronoUnit.MINUTES))) {
			return "Lúc " + dinhDang.format(tu);
		}
		return "Từ " + dinhDang.format(tu) + " tới " + dinhDang.format(den);
	}

	private static List<String> dongIp(PhanTomTatIp phan) {
		List<String> dong = new ArrayList<>();
		phan.tieuBieu()
			.forEach((ip) -> dong.add(
					"%s (%s, bị bỏ %d lần)".formatted(KhoaIp.hienThi(ip.khoaIp()), nhanLoai(ip.loai()), ip.soLanBo())));
		if (phan.soIpKhac() > 0) {
			dong.add("... và %d IP khác".formatted(phan.soIpKhac()));
		}
		return dong;
	}

	private static String nhanLoai(LoaiChanIp loai) {
		return (loai == LoaiChanIp.DANG_NHAP) ? "Đăng nhập sai" : "Quên mật khẩu";
	}

	private static String tieuDePhan(MucCanhBaoIp muc) {
		return (muc == MucCanhBaoIp.SAP_CHAN) ? "IP sắp bị chặn chưa được báo" : "IP đã bị chặn chưa được báo";
	}

	private static String huongDan(MucCanhBaoIp muc) {
		return (muc == MucCanhBaoIp.SAP_CHAN) ? HUONG_DAN_SAP_CHAN : HUONG_DAN_DA_CHAN;
	}

	private String link(MucCanhBaoIp muc) {
		if (this.publicUrl == null || this.publicUrl.isBlank()) {
			return null;
		}
		return this.publicUrl + ((muc == MucCanhBaoIp.SAP_CHAN) ? DUONG_DAN_SAP_CHAN : DUONG_DAN_DA_CHAN);
	}

	private static String escape(String chuoi) {
		return HtmlUtils.htmlEscape(chuoi, "UTF-8");
	}

}
