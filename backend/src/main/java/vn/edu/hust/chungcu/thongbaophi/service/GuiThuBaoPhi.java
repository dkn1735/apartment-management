package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.common.config.AsyncConfig;
import vn.edu.hust.chungcu.common.email.EmailSender;
import vn.edu.hust.chungcu.thongbaophi.repository.PhatHanhGhi;
import vn.edu.hust.chungcu.thongbaophi.repository.PhatHanhQuery;
import vn.edu.hust.chungcu.thongbaophi.repository.ThuBaoPhiRepository;

/**
 * Tác vụ gửi các thư đang chờ của bảng hàng đợi {@code thu_bao_phi} (spec 0026, AC-11,
 * AC-12, AC-13). Chạy trên {@code emailExecutor}, ngoài mọi transaction; một cờ bảo đảm
 * chỉ một tác vụ tại một lúc nên chỉ chiếm tối đa một luồng của executor. Giao hàng ít
 * nhất một lần: backend tắt giữa lúc gửi xong và lúc ghi kết quả thì thư được gửi lại ở
 * lần chạy sau. Log chỉ có mã thư, mã thông báo và tên lớp lỗi, không có email, họ tên
 * hay số tiền.
 */
@Component
public class GuiThuBaoPhi {

	private static final Logger log = LoggerFactory.getLogger(GuiThuBaoPhi.class);

	static final int LOI_TOI_DA = 200;

	private final AtomicBoolean dangChay = new AtomicBoolean();

	private final ThuBaoPhiRepository thu;

	private final PhatHanhQuery query;

	private final PhatHanhGhi ghi;

	private final CuTruDinhDanhService dinhDanh;

	private final EmailThongBaoPhi mau;

	private final EmailSender sender;

	private final TaskExecutor executor;

	private final ThongBaoPhiProperties cauHinh;

	private final Clock clock;

	GuiThuBaoPhi(ThuBaoPhiRepository thu, PhatHanhQuery query, PhatHanhGhi ghi, CuTruDinhDanhService dinhDanh,
			EmailThongBaoPhi mau, EmailSender sender, @Qualifier(AsyncConfig.EMAIL_EXECUTOR) TaskExecutor executor,
			ThongBaoPhiProperties cauHinh, Clock clock) {
		this.thu = thu;
		this.query = query;
		this.ghi = ghi;
		this.dinhDanh = dinhDanh;
		this.mau = mau;
		this.sender = sender;
		this.executor = executor;
		this.cauHinh = cauHinh;
		this.clock = clock;
	}

	/**
	 * Đẩy một tác vụ gửi vào {@code emailExecutor} nếu chưa có tác vụ nào chạy hay đang
	 * chờ. Lần kích đúng lúc tác vụ cũ sắp dừng không bị mất: tác vụ kiểm lại sau khi tắt
	 * cờ.
	 */
	void kich() {
		if (!this.dangChay.compareAndSet(false, true)) {
			return;
		}
		try {
			this.executor.execute(this::chay);
		}
		catch (TaskRejectedException ex) {
			this.dangChay.set(false);
			log.warn("Hàng đợi gửi email đã đầy, thư báo phí vẫn chờ gửi và sẽ được gửi ở lần chạy sau");
		}
	}

	void chay() {
		boolean ketThucBinhThuong = false;
		try {
			ketThucBinhThuong = lap();
		}
		catch (RuntimeException ex) {
			log.error("Tác vụ gửi thư báo phí dừng vì lỗi: loi={}", ex.getClass().getName());
		}
		finally {
			this.dangChay.set(false);
		}
		if (ketThucBinhThuong && kiemLai()) {
			kich();
		}
	}

	private boolean kiemLai() {
		try {
			return this.thu.coThuCho();
		}
		catch (DataAccessException ex) {
			log.error("Không kiểm lại được thư đang chờ: loi={}", ex.getClass().getName());
			return false;
		}
	}

	/**
	 * @return {@code true} khi dừng vì hết thư đang chờ
	 */
	private boolean lap() {
		while (true) {
			if (Thread.currentThread().isInterrupted()) {
				return false;
			}
			List<ThuBaoPhiRepository.ThuCho> dot = this.thu.layDotCho(this.cauHinh.lo());
			if (dot.isEmpty()) {
				return true;
			}
			if (!xuLyDot(dot)) {
				return false;
			}
		}
	}

	/**
	 * @return {@code false} khi phải dừng cả tác vụ (lỗi ghi database hay bị ngắt)
	 */
	private boolean xuLyDot(List<ThuBaoPhiRepository.ThuCho> dot) {
		Map<String, ThongTinCuDan> cuDan = this.dinhDanh
			.chiTietCuDanTheoMa(dot.stream().map(ThuBaoPhiRepository.ThuCho::maCuDan).distinct().toList());
		Map<String, PhatHanhQuery.DuLieuEmail> duLieu = this.query
			.duLieuEmail(dot.stream().map(ThuBaoPhiRepository.ThuCho::maThongBaoPhi).distinct().toList());
		Set<String> daXuLy = new LinkedHashSet<>();
		try {
			for (ThuBaoPhiRepository.ThuCho t : dot) {
				if (Thread.currentThread().isInterrupted()) {
					return false;
				}
				if (!xuLyMot(t, cuDan.get(t.maCuDan()), duLieu.get(t.maThongBaoPhi()))) {
					return false;
				}
				daXuLy.add(t.maThongBaoPhi());
				if (!nghi()) {
					return false;
				}
			}
			return true;
		}
		finally {
			capNhatTrangThai(daXuLy);
		}
	}

	private boolean xuLyMot(ThuBaoPhiRepository.ThuCho t, ThongTinCuDan cuDan, PhatHanhQuery.DuLieuEmail duLieu) {
		String trangThai;
		String loi = null;
		if (cuDan == null || !NguoiNhanThongBao.TAI_KHOAN_HOAT_DONG.equals(cuDan.trangThaiTaiKhoan())) {
			trangThai = "Bỏ qua";
		}
		else {
			try {
				if (duLieu == null) {
					throw new IllegalStateException("Thiếu dữ liệu thông báo");
				}
				this.sender.gui(this.mau.dung(cuDan, duLieu));
				trangThai = "Đã gửi";
			}
			catch (Exception ex) {
				trangThai = "Thất bại";
				loi = cat(ex.getClass().getName());
			}
		}
		try {
			this.thu.ghiKetQua(t.maThu(), trangThai, ThoiDiem.cua(this.clock).bayGio(), loi);
		}
		catch (DataAccessException ex) {
			log.error("Không ghi được kết quả gửi thư, dừng tác vụ: maThu={}, loi={}", t.maThu(),
					ex.getClass().getName());
			return false;
		}
		log.info("Xử lý thư báo phí: maThu={}, maThongBaoPhi={}, trangThai={}", t.maThu(), t.maThongBaoPhi(),
				trangThai);
		return true;
	}

	private boolean nghi() {
		long ms = this.cauHinh.nghiGiuaThu().toMillis();
		if (ms <= 0) {
			return true;
		}
		try {
			Thread.sleep(ms);
			return true;
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private void capNhatTrangThai(Set<String> maThongBaoPhi) {
		try {
			this.ghi.suyTrangThaiSauGui(new ArrayList<>(maThongBaoPhi));
		}
		catch (DataAccessException ex) {
			log.error("Không cập nhật được trạng thái sau gửi: loi={}", ex.getClass().getName());
		}
	}

	private static String cat(String ten) {
		return (ten.length() <= LOI_TOI_DA) ? ten : ten.substring(0, LOI_TOI_DA);
	}

}
