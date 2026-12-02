package vn.edu.hust.chungcu.thongbaophi.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Lưới an toàn của việc gửi thư báo phí (spec 0026, AC-11): gửi tiếp các thư còn chờ sau
 * khi khởi động lại hay khi hàng đợi {@code emailExecutor} từng đầy. Chỉ đẩy tác vụ, việc
 * gửi chạy trên {@code emailExecutor}.
 */
@Component
class GuiThuBaoPhiJob {

	private final GuiThuBaoPhi guiThu;

	GuiThuBaoPhiJob(GuiThuBaoPhi guiThu) {
		this.guiThu = guiThu;
	}

	@Scheduled(fixedDelayString = "${app.thongbaophi.gui-thu.chu-ky}")
	void chay() {
		this.guiThu.kich();
	}

}
