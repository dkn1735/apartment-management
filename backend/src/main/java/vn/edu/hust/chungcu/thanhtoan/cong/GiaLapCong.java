package vn.edu.hust.chungcu.thanhtoan.cong;

import java.util.Map;

/**
 * Cổng giả lập cho dev và demo (spec 0028, AC-5, AC-10): URL trỏ về trang giả lập của
 * frontend; chữ ký dùng khóa ngẫu nhiên sinh lúc khởi động.
 */
public class GiaLapCong implements CongThanhToan {

	public static final String MA_MERCHANT = "GIALAP01";

	private final KhoaGiaLap khoa;

	private final String publicUrl;

	public GiaLapCong(KhoaGiaLap khoa, String publicUrl) {
		this.khoa = khoa;
		this.publicUrl = publicUrl;
	}

	@Override
	public String dungUrl(YeuCauCong yc, String ipKhach) {
		return this.publicUrl + "/thanh-toan/gia-lap?maYeuCau=" + yc.maYeuCau();
	}

	@Override
	public boolean kiemChuKy(Map<String, String> thamSo) {
		return KyVnpay.kiem(thamSo, this.khoa.giaTri());
	}

	@Override
	public String maMerchant() {
		return MA_MERCHANT;
	}

}
