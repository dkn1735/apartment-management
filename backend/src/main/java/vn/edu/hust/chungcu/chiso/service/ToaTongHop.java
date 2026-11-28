package vn.edu.hust.chungcu.chiso.service;

import java.util.List;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;

/** Các tòa được tính: tòa đã chọn (404 khi ngoài phạm vi) hoặc cả phạm vi. */
final class ToaTongHop {

	private ToaTongHop() {
	}

	static List<String> cua(PhamViTruyCap phamVi, String maToaNha) {
		if (maToaNha == null) {
			return phamVi.maToaNha();
		}
		phamVi.yeuCauToaNha(maToaNha);
		return List.of(maToaNha);
	}

}
