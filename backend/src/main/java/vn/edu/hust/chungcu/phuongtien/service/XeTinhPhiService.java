package vn.edu.hust.chungcu.phuongtien.service;

import java.time.YearMonth;
import java.util.Collection;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.phuongtien.repository.XeTinhPhiQuery;

/**
 * Số xe tính phí của một kỳ cho tính năng tính phí (spec 0024, AC-17). Đọc bằng một câu
 * SQL; tập căn rỗng thì không truy vấn. Người gọi tự giới hạn phạm vi.
 */
@Service
public class XeTinhPhiService {

	private final XeTinhPhiQuery query;

	public XeTinhPhiService(XeTinhPhiQuery query) {
		this.query = query;
	}

	/**
	 * @return mã căn sang số xe tính phí theo {@code loai_phuong_tien}; căn không có xe
	 * vắng khỏi map
	 */
	@Transactional(readOnly = true)
	public Map<String, Map<String, Integer>> theoKy(YearMonth ky, Collection<String> maCanHo) {
		if (maCanHo.isEmpty()) {
			return Map.of();
		}
		return this.query.theoKy(ky.atDay(1), ky.atEndOfMonth(), maCanHo.toArray(String[]::new));
	}

}
