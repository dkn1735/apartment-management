package vn.edu.hust.chungcu.chiso.service;

import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;

/** Đọc lại một đồng hồ sau khi ghi, theo góc nhìn nhân viên. */
@Component
class DocDongHo {

	private final DongHoQuery query;

	private final HienThiDongHo hienThi;

	DocDongHo(DongHoQuery query, HienThiDongHo hienThi) {
		this.query = query;
		this.hienThi = hienThi;
	}

	DongHoResponse sauKhiGhi(String maDongHo, NoiLap noiLap, String ky) {
		KhuVucViTri khu = noiLap.khuVuc();
		Map<String, KhuVucViTri> khuVuc = (khu != null) ? Map.of(khu.maKhuVuc(), khu) : Map.of();
		return this.hienThi
			.dung(List.of(this.query.cua(maDongHo, ky).orElseThrow()), khuVuc, ky, GocNhinDongHo.NHAN_VIEN)
			.get(0);
	}

}
