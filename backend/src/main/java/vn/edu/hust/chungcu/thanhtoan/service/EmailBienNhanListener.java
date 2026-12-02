package vn.edu.hust.chungcu.thanhtoan.service;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.config.AsyncConfig;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.common.email.EmailSender;
import vn.edu.hust.chungcu.thanhtoan.dto.NoiDungBienNhan;
import vn.edu.hust.chungcu.thanhtoan.repository.BienNhanGhi;

/**
 * Gửi email biên nhận sau khi xác nhận đã commit, trên {@code emailExecutor} (spec 0028,
 * AC-14). Số tiền, kỳ, căn đọc từ nội dung biên nhận đã lưu. Người nộp không có email thì
 * bỏ qua; gửi lỗi chỉ log WARN, không thử lại, không ảnh hưởng gạch nợ.
 */
@Component
public class EmailBienNhanListener {

	private static final Logger log = LoggerFactory.getLogger(EmailBienNhanListener.class);

	private final EmailSender sender;

	private final BienNhanGhi bienNhan;

	private final MaHoaBienNhan maHoa;

	private final CuTruDinhDanhService dinhDanh;

	private final TaskExecutor executor;

	private final String publicUrl;

	EmailBienNhanListener(EmailSender sender, BienNhanGhi bienNhan, MaHoaBienNhan maHoa, CuTruDinhDanhService dinhDanh,
			@Qualifier(AsyncConfig.EMAIL_EXECUTOR) TaskExecutor executor, AppProperties app) {
		this.sender = sender;
		this.bienNhan = bienNhan;
		this.maHoa = maHoa;
		this.dinhDanh = dinhDanh;
		this.executor = executor;
		this.publicUrl = app.publicUrl();
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
	public void khiCap(BienNhanDaCap suKien) {
		try {
			this.executor.execute(() -> gui(suKien));
		}
		catch (TaskRejectedException ex) {
			log.warn("Bỏ email biên nhận vì hàng đợi gửi đã đầy: maGiaoDich={}", suKien.maGiaoDich());
		}
	}

	void gui(BienNhanDaCap suKien) {
		try {
			var bn = this.bienNhan.theoGiaoDich(suKien.maGiaoDich());
			if (bn.isEmpty()) {
				return;
			}
			NoiDungBienNhan nd = this.maHoa.doc(bn.get().noiDung());
			ThongTinCuDan cuDan = this.dinhDanh.chiTietCuDanTheoMa(List.of(nd.maCuDan())).get(nd.maCuDan());
			if (cuDan == null || cuDan.email() == null || cuDan.email().isBlank()) {
				return;
			}
			this.sender.gui(dung(nd, cuDan.email()));
			log.info("Đã gửi email biên nhận: maBienNhan={}", nd.maBienNhan());
		}
		catch (RuntimeException ex) {
			log.warn("Gửi email biên nhận thất bại: maGiaoDich={}, loi={}", suKien.maGiaoDich(),
					ex.getClass().getName());
		}
	}

	EmailGui dung(NoiDungBienNhan nd, String email) {
		String link = this.publicUrl + "/bien-nhan/" + nd.maGiaoDich();
		String tien = String.format("%,d", nd.soTien()).replace(',', '.') + " đ";
		String tieuDe = "Biên nhận thanh toán " + nd.maBienNhan();
		String chuThuong = """
				Ban quản lý chung cư đã xác nhận khoản thanh toán của bạn.

				Mã biên nhận: %s
				Căn hộ: %s
				Kỳ phí: %s
				Số tiền: %s

				Xem và in biên nhận: %s
				""".formatted(nd.maBienNhan(), nd.maCanHo(), nd.kyTinhPhi(), tien, link);
		String linkHtml = HtmlUtils.htmlEscape(link);
		String html = """
				<!doctype html>
				<html lang="vi">
				<body style="font-family: Arial, sans-serif; color: #1f2937; line-height: 1.5;">
				<p>Ban quản lý chung cư đã xác nhận khoản thanh toán của bạn.</p>
				<p>Mã biên nhận: <strong>%s</strong><br>Căn hộ: %s<br>Kỳ phí: %s<br>Số tiền: <strong>%s</strong></p>
				<p><a href="%s">Xem và in biên nhận</a></p>
				</body>
				</html>
				""".formatted(HtmlUtils.htmlEscape(nd.maBienNhan()), HtmlUtils.htmlEscape(String.valueOf(nd.maCanHo())),
				HtmlUtils.htmlEscape(String.valueOf(nd.kyTinhPhi())), HtmlUtils.htmlEscape(tien), linkHtml);
		return new EmailGui(email, tieuDe, chuThuong, html);
	}

}
