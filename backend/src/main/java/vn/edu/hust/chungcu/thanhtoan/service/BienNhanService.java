package vn.edu.hust.chungcu.thanhtoan.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.thanhtoan.dto.BienNhan;
import vn.edu.hust.chungcu.thanhtoan.repository.BienNhanGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;

/**
 * Xem biên nhận điện tử (spec 0028, AC-13). Nội dung đọc lại từ chuỗi đã lưu, không dựng
 * lại từ dữ liệu hiện tại; {@code hopLe} là kết quả tính lại mã kiểm tra.
 */
@Service
public class BienNhanService {

	private final GiaoDichGhi ghi;

	private final BienNhanGhi bienNhan;

	private final PhamViGiaoDich phamViGiaoDich;

	private final MaHoaBienNhan maHoa;

	BienNhanService(GiaoDichGhi ghi, BienNhanGhi bienNhan, PhamViGiaoDich phamViGiaoDich, MaHoaBienNhan maHoa) {
		this.ghi = ghi;
		this.bienNhan = bienNhan;
		this.phamViGiaoDich = phamViGiaoDich;
		this.maHoa = maHoa;
	}

	@Transactional(readOnly = true)
	public BienNhan xem(PhamViTruyCap phamVi, String maGiaoDichTho) {
		String ma = NhapLieuThanhToan.maGiaoDich(maGiaoDichTho);
		GiaoDichGhi.DongGiaoDich gd = this.ghi.doc(ma).orElseThrow(ThanhToanLoi::khongThay);
		this.phamViGiaoDich.kiem(phamVi, gd.maThongBaoPhi());
		BienNhanGhi.DongBienNhan bn = this.bienNhan.theoGiaoDich(ma).orElseThrow(ThanhToanLoi::khongThay);
		return new BienNhan(bn.maBienNhan(), bn.ngayCap(), this.maHoa.doc(bn.noiDung()), bn.maKiemTra(),
				this.maHoa.hopLe(bn.noiDung(), bn.maKiemTra()), gd.trangThai());
	}

}
