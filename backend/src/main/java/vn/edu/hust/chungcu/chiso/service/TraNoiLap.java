package vn.edu.hust.chungcu.chiso.service;

import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;

/**
 * Tra nơi lắp trong phạm vi tòa của người ghi (spec 0017, AC-14) và khóa dòng căn khi nơi
 * lắp là căn hộ.
 */
@Component
class TraNoiLap {

	private final CanHoCuTruService canHo;

	private final ViTriLapService viTriLap;

	TraNoiLap(CanHoCuTruService canHo, ViTriLapService viTriLap) {
		this.canHo = canHo;
		this.viTriLap = viTriLap;
	}

	/** Ném 404 khi nơi lắp không có hoặc ngoài tòa phạm vi. Gọi trong transaction. */
	NoiLap trongPhamVi(PhamViTruyCap phamVi, String maCanHo, String maKhuVuc) {
		NoiLap noiLap;
		if (maCanHo != null) {
			noiLap = new NoiLap(this.canHo.maToaNhaCua(maCanHo).orElseThrow(DongHoLoi::khongThay), null);
		}
		else {
			KhuVucViTri khuVuc = this.viTriLap.khuVuc(maKhuVuc).orElseThrow(DongHoLoi::khongThay);
			noiLap = new NoiLap(khuVuc.maToaNha(), khuVuc);
		}
		if (!phamVi.maToaNha().contains(noiLap.maToaNha())) {
			throw DongHoLoi.khongThay();
		}
		return noiLap;
	}

	/** Khóa dòng căn trước khi khóa dòng đồng hồ; khu vực chung không khóa gì. */
	void khoaCanHo(String maCanHo) {
		if (maCanHo != null) {
			this.canHo.khoaVaDocTrangThai(maCanHo).orElseThrow(DongHoLoi::khongThay);
		}
	}

}
