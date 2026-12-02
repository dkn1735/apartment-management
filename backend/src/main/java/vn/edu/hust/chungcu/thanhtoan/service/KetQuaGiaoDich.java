package vn.edu.hust.chungcu.thanhtoan.service;

import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.thanhtoan.dto.KetQuaXacNhan;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichQuery;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;

/** Dựng {@link KetQuaXacNhan} từ ảnh chụp công nợ mới (spec 0027, AC-10, AC-12). */
@Component
class KetQuaGiaoDich {

	private final GiaoDichQuery query;

	private final GiaoDichDoiSoatMapper mapper;

	KetQuaGiaoDich(GiaoDichQuery query, GiaoDichDoiSoatMapper mapper) {
		this.query = query;
		this.mapper = mapper;
	}

	KetQuaXacNhan dung(String maGiaoDich, CongNo sau) {
		GiaoDichQuery.Dong dong = this.query.mot(maGiaoDich).orElseThrow(ThanhToanLoi::khongThay);
		return new KetQuaXacNhan(this.mapper.dung(java.util.List.of(dong)).get(0), TienNguyen.dong(sau.soTienDaThu()),
				TienNguyen.dong(sau.duNoConLai()), sau.trangThaiHienThi());
	}

}
