package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hust.chungcu.bieuphi.dto.BacGia;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanApDung;
import vn.edu.hust.chungcu.chiso.dto.DoanTieuThu;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;

/**
 * Chia lượng điện hoặc nước của một căn theo bậc lũy tiến, mỗi bậc một dòng (spec 0024,
 * AC-7). Hàm thuần, mọi phép tính bằng {@link BigDecimal}.
 */
final class DongPhiDienNuoc {

	static final String GHI_CHU_KHONG_DOC_DUOC = "Có đồng hồ đã tháo mà không đọc được chỉ số cuối, "
			+ "phần tiêu thụ đó không được tính.";

	static final String GHI_CHU_CHUA_DU = "Chưa có đủ chỉ số hợp lệ của kỳ này, "
			+ "phần tiêu thụ còn thiếu sẽ được tính vào kỳ ghi được tiếp theo.";

	private DongPhiDienNuoc() {
	}

	/**
	 * Bậc tính trên tổng lượng {@code L} của cả căn. {@code L = 0} cho đúng một dòng bậc
	 * 1 thành tiền 0.
	 */
	static List<DongPhi> chia(PhienBanApDung gia, DongTongHop dong) {
		List<BacGia> bac = gia.bacGia();
		if (bac.isEmpty()) {
			throw new IllegalStateException("Phiên bản giá điện, nước không có bậc: " + gia.maBieuPhi());
		}
		BigDecimal luong = dong.luongTieuThu();
		String ghiChu = ghiChu(dong);
		List<DongPhi> ketQua = new ArrayList<>();
		for (BacGia b : bac) {
			BigDecimal tuMuc = BigDecimal.valueOf(b.tuMuc());
			if (luong.compareTo(tuMuc) <= 0) {
				break;
			}
			BigDecimal tran = (b.denMuc() == null) ? luong : luong.min(BigDecimal.valueOf(b.denMuc()));
			ketQua.add(dongBac(gia, b, tran.subtract(tuMuc), bac.size() > 1, ketQua.isEmpty() ? ghiChu : null));
		}
		if (ketQua.isEmpty()) {
			ketQua.add(dongBac(gia, bac.get(0), BigDecimal.ZERO, bac.size() > 1, ghiChu));
		}
		return ketQua;
	}

	private static DongPhi dongBac(PhienBanApDung gia, BacGia bac, BigDecimal phan, boolean nhieuBac, String ghiChu) {
		BigDecimal donGia = BigDecimal.valueOf(bac.donGia());
		String ten = nhieuBac ? gia.tenBieuPhi() + " bậc " + bac.thuTu() : gia.tenBieuPhi();
		return new DongPhi(gia.khoan(), bac.thuTu(), ten, phan, donGia, lamTron(phan.multiply(donGia)), ghiChu,
				gia.maBieuPhi(), 0);
	}

	/** Nửa lên, tới đồng (spec 0024, thuật ngữ làm tròn tiền). */
	static BigDecimal lamTron(BigDecimal tien) {
		return tien.setScale(0, RoundingMode.HALF_UP);
	}

	private static String ghiChu(DongTongHop dong) {
		if (dong.doan().stream().map(DoanTieuThu::tinhTrang).anyMatch(GiaTriTinhPhi.KHONG_DOC_DUOC::equals)) {
			return GHI_CHU_KHONG_DOC_DUOC;
		}
		boolean thieu = GiaTriTinhPhi.CHUA_GHI.equals(dong.tinhTrang())
				|| GiaTriTinhPhi.KHONG_GHI_DUOC.equals(dong.tinhTrang());
		return thieu ? GHI_CHU_CHUA_DU : null;
	}

}
