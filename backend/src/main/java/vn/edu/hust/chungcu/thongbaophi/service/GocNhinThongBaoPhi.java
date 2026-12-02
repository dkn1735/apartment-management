package vn.edu.hust.chungcu.thongbaophi.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;

/**
 * Chọn góc nhìn nhân viên hay cư dân và tập căn xem được (spec 0025, thuật ngữ). Góc nhìn
 * cư dân: {@code cuaToi} và có {@code CU_DAN}, hoặc có {@code CU_DAN} mà không có
 * {@code KE_TOAN}, {@code BAN_QUAN_TRI}. {@code cuaToi} mà không có {@code CU_DAN} thì
 * không xem được căn nào.
 */
@Component
class GocNhinThongBaoPhi {

	/**
	 * Tập căn xem được; {@code cuDan} quyết định có ẩn bản nháp và trường nội bộ không.
	 */
	record TapXem(boolean cuDan, Set<String> maCanHo) {
	}

	private final CanHoCuTruService canHo;

	private final ViTriLapService viTriLap;

	GocNhinThongBaoPhi(CanHoCuTruService canHo, ViTriLapService viTriLap) {
		this.canHo = canHo;
		this.viTriLap = viTriLap;
	}

	/** Danh sách và số tổng: tập căn đã thu hẹp theo {@code maToaNha}. */
	TapXem tap(PhamViTruyCap phamVi, boolean cuaToi, String maToaNha) {
		boolean coCuDan = phamVi.coVaiTro(VaiTro.CU_DAN);
		if (cuaToi && !coCuDan) {
			return new TapXem(false, Set.of());
		}
		if (laCuDan(phamVi, cuaToi)) {
			return new TapXem(true, canCuDan(phamVi, maToaNha));
		}
		boolean nhanVien = phamVi.coVaiTro(VaiTro.KE_TOAN) || phamVi.coVaiTro(VaiTro.BAN_QUAN_TRI);
		return new TapXem(false, nhanVien ? this.canHo.maCanHoThuocBoLoc(phamVi.maToaNha(), maToaNha, null) : Set.of());
	}

	/** Góc nhìn cư dân (ẩn trường nội bộ); chỉ đúng khi người gọi có {@code CU_DAN}. */
	boolean cuDan(PhamViTruyCap phamVi, boolean cuaToi) {
		return laCuDan(phamVi, cuaToi);
	}

	/**
	 * Chi tiết có xem được không: cư dân cần căn đang cư trú và thông báo đã phát hành
	 * rộng; nhân viên cần tòa trong phạm vi.
	 */
	boolean xemDuoc(PhamViTruyCap phamVi, boolean cuaToi, String maCanHo, String maToaNha, String trangThaiPhatHanh) {
		if (cuaToi && !phamVi.coVaiTro(VaiTro.CU_DAN)) {
			return false;
		}
		if (laCuDan(phamVi, cuaToi)) {
			return phamVi.maCanHo().contains(maCanHo) && !"Bản nháp".equals(trangThaiPhatHanh);
		}
		return maToaNha != null && phamVi.maToaNha().contains(maToaNha);
	}

	private static boolean laCuDan(PhamViTruyCap phamVi, boolean cuaToi) {
		boolean nhanVien = phamVi.coVaiTro(VaiTro.KE_TOAN) || phamVi.coVaiTro(VaiTro.BAN_QUAN_TRI);
		return phamVi.coVaiTro(VaiTro.CU_DAN) && (cuaToi || !nhanVien);
	}

	private Set<String> canCuDan(PhamViTruyCap phamVi, String maToaNha) {
		List<String> can = phamVi.maCanHo();
		if (maToaNha == null || can.isEmpty()) {
			return Set.copyOf(can);
		}
		Map<String, String> toa = this.viTriLap.toaNhaCuaCanHo(can);
		return can.stream().filter(c -> maToaNha.equals(toa.get(c))).collect(Collectors.toSet());
	}

}
