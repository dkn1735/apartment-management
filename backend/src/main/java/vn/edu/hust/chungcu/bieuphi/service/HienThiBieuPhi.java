package vn.edu.hust.chungcu.bieuphi.service;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KE_TOAN;

import java.time.YearMonth;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.bieuphi.dto.BacGia;
import vn.edu.hust.chungcu.bieuphi.dto.BacGiaResponse;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.repository.BacGiaDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiDong;

/**
 * Dựng phiên bản biểu phí cho response (spec 0023, AC-3): nhãn trạng thái tính lúc đọc,
 * {@code coTheHuy} và lọc trường người thực hiện theo góc nhìn của người gọi.
 */
@Component
public class HienThiBieuPhi {

	/**
	 * Hoàn cảnh dựng một response; {@code hoTen} rỗng ngoài góc nhìn nhân viên tài chính.
	 */
	record NguCanh(ThoiDiem thoiDiem, boolean nhanVienTaiChinh, boolean keToan, Set<String> maDangApDung,
			Map<String, String> hoTen) {

		YearMonth thangHienTai() {
			return this.thoiDiem.thangHienTai();
		}
	}

	private final CuTruDinhDanhService dinhDanh;

	HienThiBieuPhi(CuTruDinhDanhService dinhDanh) {
		this.dinhDanh = dinhDanh;
	}

	/**
	 * @param maDangApDung mã các bản áp dụng cho tháng hiện tại (để gắn nhãn)
	 * @param dong các dòng sẽ dựng, để đọc họ tên người thực hiện bằng một câu SQL
	 */
	NguCanh nguCanh(PhamViTruyCap phamVi, ThoiDiem thoiDiem, Set<String> maDangApDung, Collection<BieuPhiDong> dong) {
		boolean keToan = phamVi.coVaiTro(KE_TOAN);
		boolean taiChinh = keToan || phamVi.coVaiTro(BAN_QUAN_LY);
		Set<String> maNguoi = new LinkedHashSet<>();
		if (taiChinh) {
			for (BieuPhiDong d : dong) {
				maNguoi.add(d.maKeToanBanHanh());
				if (d.maKeToanHuy() != null) {
					maNguoi.add(d.maKeToanHuy());
				}
			}
		}
		Map<String, String> hoTen = this.dinhDanh.hoTenKeToanTheoMa(maNguoi);
		return new NguCanh(thoiDiem, taiChinh, keToan, maDangApDung, hoTen);
	}

	/** Mã các bản cần đọc bậc giá: chỉ điện và nước có bậc. */
	static List<String> maCoBac(Collection<BieuPhiDong> dong) {
		return dong.stream().filter(d -> khoanCua(d).theoBacGia()).map(BieuPhiDong::maBieuPhi).toList();
	}

	static KhoanBieuPhi khoanCua(BieuPhiDong d) {
		return KhoanBieuPhi.tu(d.loaiDichVu(), d.loaiPhuongTien())
			.orElseThrow(() -> new IllegalStateException("Khoản phí lạ: " + d.maBieuPhi()));
	}

	PhienBanBieuPhiResponse dung(BieuPhiDong d, List<BacGiaDong> bac, NguCanh c) {
		boolean taiChinh = c.nhanVienTaiChinh();
		boolean huy = BieuPhiDong.DA_HUY.equals(d.trangThaiHieuLuc());
		boolean coTheHuy = c.keToan() && !huy && !d.ngayHieuLuc().isBefore(c.thangHienTai().atDay(1));
		return new PhienBanBieuPhiResponse(d.maBieuPhi(), khoanCua(d), d.tenBieuPhi(), d.donViTinh(),
				YearMonth.from(d.ngayHieuLuc()).toString(), d.ngayHieuLuc(), d.donGia(), bacGia(bac), d.canCu(),
				nhan(d, c), d.banHanhLuc(), coTheHuy, taiChinh ? d.maKeToanBanHanh() : null,
				taiChinh ? c.hoTen().get(d.maKeToanBanHanh()) : null, taiChinh ? d.lyDoHuy() : null,
				taiChinh ? d.huyLuc() : null,
				(taiChinh && d.maKeToanHuy() != null) ? c.hoTen().get(d.maKeToanHuy()) : null);
	}

	/** Nhãn tính lúc đọc: Đã hủy, Đang áp dụng, Sắp áp dụng, Hết hiệu lực. */
	static String nhan(BieuPhiDong d, NguCanh c) {
		if (BieuPhiDong.DA_HUY.equals(d.trangThaiHieuLuc())) {
			return "Đã hủy";
		}
		if (c.maDangApDung().contains(d.maBieuPhi())) {
			return "Đang áp dụng";
		}
		return d.ngayHieuLuc().isAfter(c.thoiDiem().homNay()) ? "Sắp áp dụng" : "Hết hiệu lực";
	}

	static List<BacGiaResponse> bacGia(List<BacGiaDong> bac) {
		return BieuPhiApDungService.bacGia(bac)
			.stream()
			.map((BacGia b) -> new BacGiaResponse(b.thuTu(), b.tuMuc(), b.denMuc(), b.donGia()))
			.toList();
	}

}
