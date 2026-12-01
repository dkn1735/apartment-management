package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;

/**
 * Dây chuyền tính lại mốc kỳ trước khi duyệt một bản ghi (spec 0019, AC-7, AC-9). Hàm
 * thuần trên các bản ghi đã khóa.
 */
final class DayChuyenKyTruoc {

	/**
	 * Thay đổi của một bản ghi trong dây chuyền. Hai trường lượng chỉ khác {@code null} ở
	 * bản ghi đã ghi nhận cuối dây chuyền.
	 */
	record ThayDoi(String maBanGhi, String kyGhiChiSo, BigDecimal chiSoKyTruocCu, BigDecimal chiSoKyTruocMoi,
			BigDecimal luongCu, BigDecimal luongMoi) {
	}

	private DayChuyenKyTruoc() {
	}

	/**
	 * @param kySau mọi bản ghi sau bản ghi được duyệt, theo kỳ tăng dần
	 * @param chiSoDuyet số đang duyệt, mốc mới của dây chuyền
	 */
	static List<ThayDoi> tinh(List<BanGhiChiSoDong> kySau, BigDecimal chiSoDuyet) {
		List<ThayDoi> thayDoi = new ArrayList<>();
		for (BanGhiChiSoDong d : kySau) {
			if (GiaTriNgoaiLe.DA_DUYET.equals(d.ketQuaXacMinh())) {
				throw new IllegalStateException("Dây chuyền gặp bản ghi đã duyệt: " + d.maBanGhi());
			}
			if (!PhanLoaiChiSo.DA_GHI_NHAN.equals(d.trangThaiGhi())) {
				thayDoi.add(new ThayDoi(d.maBanGhi(), d.kyGhiChiSo(), d.chiSoKyTruoc(), chiSoDuyet, null, null));
				continue;
			}
			if (d.chiSoHienTai().compareTo(chiSoDuyet) < 0) {
				throw BanGhiLoi.tinhLaiAm(d.kyGhiChiSo(), d.chiSoHienTai(), chiSoDuyet);
			}
			thayDoi.add(new ThayDoi(d.maBanGhi(), d.kyGhiChiSo(), d.chiSoKyTruoc(), chiSoDuyet, d.luongTieuThu(),
					d.chiSoHienTai().subtract(chiSoDuyet)));
			break;
		}
		return thayDoi;
	}

}
