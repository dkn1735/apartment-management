package vn.edu.hust.chungcu.thanhtoan.service;

import java.util.List;
import vn.edu.hust.chungcu.nhatky.dto.ChiTietNhatKy;

/**
 * Các record chi tiết nhật ký của thanh toán (spec 0027, AC-17; spec 0028, AC-16); không
 * có thông tin cá nhân.
 */
final class ChiTietNhatKyThanhToan {

	private ChiTietNhatKyThanhToan() {
	}

	/** Một dòng của phiếu. */
	record DongNhatKy(String maGiaoDich, String maThongBaoPhi, long soTien) {
	}

	record ThuTienMat(String soPhieu, String maCanHo, String maCuDan, List<DongNhatKy> dong) implements ChiTietNhatKy {
	}

	record ChayDoiSoat(String kyTinhPhi, String maToaNha, String soPhieu, int soGiaoDich, int khop, int chenhLech,
			int khongTimThay) implements ChiTietNhatKy {
	}

	record XacNhan(String maThongBaoPhi, String ketQuaDaXem, String ketQuaThat, long soTien, long daThuTruoc,
			long daThuSau, String ghiChu, String maBienNhan) implements ChiTietNhatKy {
	}

	/** Tạo yêu cầu cổng mới (spec 0028, AC-16). */
	record TaoYeuCau(String maThongBaoPhi, long soTien, String hetHanLuc) implements ChiTietNhatKy {
	}

	/**
	 * Kết quả xử lý một IPN đúng chữ ký (spec 0028, AC-16); {@code ketQua} là
	 * {@code THANH_CONG}, {@code THAT_BAI} hoặc {@code SAI_SO_TIEN}.
	 */
	record NhanIpn(String ketQua, String rspCode, String maGiaoDich, String maGiaoDichCong,
			String vnpResponseCode) implements ChiTietNhatKy {
	}

	record Huy(String maThongBaoPhi, String lyDo, boolean sauGachNo, long daThuTruoc,
			long daThuSau) implements ChiTietNhatKy {
	}

}
