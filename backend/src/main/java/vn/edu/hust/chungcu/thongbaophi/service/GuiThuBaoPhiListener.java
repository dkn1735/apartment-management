package vn.edu.hust.chungcu.thongbaophi.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Bắt đầu gửi thư báo phí ngay sau khi phát hành hay gửi lại đã commit (spec 0026,
 * AC-11). Rollback thì không bao giờ gửi.
 */
@Component
class GuiThuBaoPhiListener {

	private final GuiThuBaoPhi guiThu;

	GuiThuBaoPhiListener(GuiThuBaoPhi guiThu) {
		this.guiThu = guiThu;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = false)
	void khiCoThuMoi(ThuBaoPhiCanGui suKien) {
		this.guiThu.kich();
	}

}
