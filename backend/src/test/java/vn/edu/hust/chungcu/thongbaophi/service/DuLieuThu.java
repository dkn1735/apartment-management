package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import vn.edu.hust.chungcu.bieuphi.dto.BacGia;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanApDung;
import vn.edu.hust.chungcu.chiso.dto.DoanTieuThu;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;

/** Dữ liệu giả cho unit test của kế hoạch tính phí (spec 0024). */
final class DuLieuThu {

	private DuLieuThu() {
	}

	static PhienBanApDung donGia(KhoanBieuPhi khoan, long gia) {
		return new PhienBanApDung("BP" + khoan.ordinal(), khoan, khoan.tenKhoan(), khoan.donViTinh(),
				LocalDate.of(2026, 1, 1), gia, List.of());
	}

	/** Điện hai bậc: 50 đầu 1.000 đ, từ 51 trở đi 2.000 đ; ba bậc nếu {@code baBac}. */
	static PhienBanApDung dien(boolean nhieuBac) {
		List<BacGia> bac = nhieuBac
				? List.of(new BacGia(1, 0, 50, 1000), new BacGia(2, 50, 100, 2000), new BacGia(3, 100, null, 3000))
				: List.of(new BacGia(1, 0, null, 1500));
		return new PhienBanApDung("BPDIEN", KhoanBieuPhi.DIEN, "Điện sinh hoạt", "kWh", LocalDate.of(2026, 1, 1), null,
				bac);
	}

	static DongTongHop dong(String maCan, String loai, String tinhTrang, String luong, boolean coTheTinhLai,
			DoanTieuThu... doan) {
		return new DongTongHop(maCan, "A", loai, tinhTrang, new BigDecimal(luong), coTheTinhLai, List.of(doan));
	}

	static DoanTieuThu doan(String maDongHo, String nguon, String maBanGhi, String tinhTrang, String luong) {
		return new DoanTieuThu(nguon, maDongHo, null, maBanGhi, tinhTrang, null, null,
				(luong == null) ? null : new BigDecimal(luong), null, false, false, false, null, null, null, null);
	}

}
