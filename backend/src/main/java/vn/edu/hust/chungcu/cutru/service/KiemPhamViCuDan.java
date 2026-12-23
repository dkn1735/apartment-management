package vn.edu.hust.chungcu.cutru.service;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.SoDienThoaiChuanHoa;
import vn.edu.hust.chungcu.auth.service.TaiKhoanPhamViService;

/**
 * Cư dân ngoài phạm vi tòa của BQL chỉ thêm được hồ sơ khi BQL biết đúng số điện thoại
 * hoặc số CCCD của họ (spec 0042, AC-14). Không khớp thì lỗi như cư dân không tồn tại.
 */
@Component
class KiemPhamViCuDan {

	private final TaiKhoanPhamViService phamViTaiKhoan;

	KiemPhamViCuDan(TaiKhoanPhamViService phamViTaiKhoan) {
		this.phamViTaiKhoan = phamViTaiKhoan;
	}

	void kiem(PhamViTruyCap phamVi, ThongTinCuDan cuDan, JsonNode dinhDanhXacNhan) {
		if (this.phamViTaiKhoan.trongPhamViToa(phamVi, cuDan.maNguoiDung())) {
			return;
		}
		String nhap = (dinhDanhXacNhan != null && dinhDanhXacNhan.isString()) ? dinhDanhXacNhan.asString() : null;
		String chuan = SoDienThoaiChuanHoa.boPhanCach(nhap);
		boolean khop = !chuan.isEmpty() && (chuan.equals(cuDan.soDienThoai()) || chuan.equals(cuDan.soCccd()));
		if (!khop) {
			throw CuTruLoi.khongThayCuDan();
		}
	}

}
