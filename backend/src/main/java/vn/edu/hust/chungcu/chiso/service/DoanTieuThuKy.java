package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import vn.edu.hust.chungcu.chiso.dto.DoanTieuThu;
import vn.edu.hust.chungcu.chiso.repository.BanGhiKy;
import vn.edu.hust.chungcu.chiso.repository.DongHoKyDong;

/**
 * Các đoạn tiêu thụ của một đồng hồ trong kỳ, bản ghi trước đoạn ngừng (spec 0020, AC-2,
 * AC-3). Hàm thuần.
 */
final class DoanTieuThuKy {

	private static final String TU_CHOI = "Từ chối";

	private DoanTieuThuKy() {
	}

	/** {@code dongHo} phải là đồng hồ của kỳ {@code ky}. */
	static List<DoanTieuThu> cua(DongHoKyDong dongHo, YearMonth ky) {
		LocalDate ngayNgung = dongHo.ngayNgung();
		boolean conChay = ngayNgung == null || ngayNgung.isAfter(ky.atEndOfMonth());
		List<DoanTieuThu> doan = new ArrayList<>(2);
		if (dongHo.banGhi() != null) {
			doan.add(banGhi(dongHo, dongHo.banGhi()));
		}
		else if (conChay) {
			doan.add(chuaGhi(dongHo));
		}
		// Đồng hồ của kỳ đã ngừng thì ngày ngừng không trước đầu kỳ
		if (!conChay) {
			doan.add(doanNgung(dongHo));
		}
		return doan;
	}

	private static DoanTieuThu banGhi(DongHoKyDong d, BanGhiKy b) {
		String tinhTrang = switch (b.trangThaiGhi()) {
			case PhanLoaiChiSo.DA_GHI_NHAN -> GiaTriTongHop.HOP_LE;
			case PhanLoaiChiSo.CHO_XAC_MINH -> GiaTriTongHop.CHO_XAC_MINH;
			case PhanLoaiChiSo.DONG_HO_LOI -> GiaTriTongHop.KHONG_GHI_DUOC;
			default -> throw new IllegalStateException("Trạng thái ghi lạ: " + b.trangThaiGhi());
		};
		boolean hopLe = GiaTriTongHop.HOP_LE.equals(tinhTrang);
		boolean biTuChoi = TU_CHOI.equals(b.ketQuaXacMinh());
		return new DoanTieuThu(GiaTriTongHop.BAN_GHI, d.maDongHo(), d.soSeri(), b.maBanGhi(), tinhTrang,
				b.chiSoKyTruoc(), b.chiSoHienTai(), hopLe ? b.luongTieuThu() : null, null, b.tangBatThuong(), b.daSua(),
				biTuChoi, b.loaiNgoaiLe(), b.loaiSuCo(), biTuChoi ? b.ghiChuXacMinh() : null,
				hopLe ? d.kyChoTruoc() : null);
	}

	private static DoanTieuThu chuaGhi(DongHoKyDong d) {
		return new DoanTieuThu(GiaTriTongHop.BAN_GHI, d.maDongHo(), d.soSeri(), null, GiaTriTongHop.CHUA_GHI, null,
				null, null, null, false, false, false, null, null, null, null);
	}

	/** Lượng từ số ghi nhận gần nhất tới số cuối lúc ngừng; không lưu ở đâu cả. */
	private static DoanTieuThu doanNgung(DongHoKyDong d) {
		BigDecimal dau = (d.chiSoGhiNhan() != null) ? d.chiSoGhiNhan() : d.chiSoBanDau();
		BigDecimal cuoi = d.chiSoCuoi();
		String tinhTrang = GiaTriTongHop.HOP_LE;
		BigDecimal luong = null;
		String kyCho = null;
		if (cuoi == null) {
			tinhTrang = GiaTriTongHop.KHONG_DOC_DUOC;
		}
		else if (d.kyChoSauGhiNhan() != null) {
			tinhTrang = GiaTriTongHop.CHO_XAC_MINH;
			kyCho = d.kyChoSauGhiNhan();
		}
		else {
			luong = cuoi.subtract(dau);
		}
		return new DoanTieuThu(GiaTriTongHop.DOAN_NGUNG, d.maDongHo(), d.soSeri(), null, tinhTrang, dau, cuoi, luong,
				d.ngayNgung(), false, false, false, null, null, null, kyCho);
	}

}
