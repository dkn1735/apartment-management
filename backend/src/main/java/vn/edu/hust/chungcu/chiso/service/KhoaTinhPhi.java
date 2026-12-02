package vn.edu.hust.chungcu.chiso.service;

import java.time.YearMonth;
import java.util.Collection;

/**
 * Cổng khóa sau tính phí (spec 0024, AC-18; hợp đồng mục 4 của spec 0020). {@code chiso}
 * khai, {@code thongbaophi} cài, để {@code chiso} không đọc bảng của phân hệ khác và
 * không có vòng bean.
 */
public interface KhoaTinhPhi {

	/**
	 * Lấy khóa advisory chia sẻ tới hết transaction, chờ khi đang tính phí. Gọi đầu
	 * transaction, trước {@code KhoaDongHo.khoa}.
	 */
	void giuKhoaChung();

	/** Có bản ghi chỉ số nào đã được dùng để lập thông báo phí. */
	boolean banGhiDaTinhPhi(Collection<String> maBanGhi);

	/** Đoạn ngừng của đồng hồ đã được dùng để lập thông báo phí. */
	boolean doanNgungDaTinhPhi(String maDongHo);

	/** Căn đã có thông báo (kể cả bản nháp) của kỳ. */
	boolean canHoDaCoThongBao(String maCanHo, YearMonth ky);

}
