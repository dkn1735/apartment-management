package vn.edu.hust.chungcu.bieuphi.service;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.bieuphi.dto.BacGia;
import vn.edu.hust.chungcu.bieuphi.dto.BangGiaThang;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanApDung;
import vn.edu.hust.chungcu.bieuphi.repository.BacGiaDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiQuery;

/**
 * Cổng công khai duy nhất để lấy giá áp dụng cho một tháng (spec 0023, AC-10); tính năng
 * tính phí gọi vào đây, không đọc bảng biểu phí trực tiếp. Giá chung cả khu nên không có
 * phạm vi truy cập.
 */
@Service
public class BieuPhiApDungService {

	private final BieuPhiQuery query;

	public BieuPhiApDungService(BieuPhiQuery query) {
		this.query = query;
	}

	/**
	 * Giá áp dụng cho {@code thang}: bản {@code 'Đã ban hành'} mới nhất có ngày hiệu lực
	 * không muộn hơn ngày 1 của tháng. Khoản chưa cấu hình vắng khỏi map. Tối đa hai câu
	 * SQL.
	 */
	@Transactional(readOnly = true)
	public BangGiaThang choThang(YearMonth thang) {
		List<BieuPhiDong> dong = this.query.apDungTai(thang.atDay(1));
		Map<String, List<BacGiaDong>> bac = this.query.bacTheoMa(HienThiBieuPhi.maCoBac(dong));
		Map<KhoanBieuPhi, PhienBanApDung> gia = new EnumMap<>(KhoanBieuPhi.class);
		for (BieuPhiDong d : dong) {
			KhoanBieuPhi khoan = HienThiBieuPhi.khoanCua(d);
			gia.put(khoan, new PhienBanApDung(d.maBieuPhi(), khoan, d.tenBieuPhi(), d.donViTinh(), d.ngayHieuLuc(),
					d.donGia(), bacGia(bac.getOrDefault(d.maBieuPhi(), List.of()))));
		}
		return new BangGiaThang(thang, Collections.unmodifiableMap(gia));
	}

	/** {@code tuMuc} của bậc là {@code denMuc} của bậc liền trước, 0 ở bậc 1. */
	static List<BacGia> bacGia(List<BacGiaDong> bac) {
		List<BacGia> ketQua = new ArrayList<>();
		long tuMuc = 0;
		for (BacGiaDong b : bac) {
			ketQua.add(new BacGia(b.thuTu(), tuMuc, b.denMuc(), b.donGia()));
			if (b.denMuc() != null) {
				tuMuc = b.denMuc();
			}
		}
		return ketQua;
	}

}
