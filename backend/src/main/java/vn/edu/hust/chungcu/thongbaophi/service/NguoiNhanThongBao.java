package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.cutru.service.CuTruService;

/**
 * Người nhận email của căn vào một ngày, dùng chung cho phát hành, kiểm tra và hai đường
 * gửi lại (spec 0026, AC-6): cư dân có hồ sơ cư trú hợp lệ còn hiệu lực và tài khoản
 * {@code 'Hoạt động'}. Gom từ {@code cutru} và {@code auth} bằng hai lần gọi theo lô, nên
 * số câu SQL không tăng theo số căn.
 */
@Component
class NguoiNhanThongBao {

	static final String TAI_KHOAN_HOAT_DONG = "Hoạt động";

	private final CuTruService cuTru;

	private final CuTruDinhDanhService dinhDanh;

	NguoiNhanThongBao(CuTruService cuTru, CuTruDinhDanhService dinhDanh) {
		this.cuTru = cuTru;
		this.dinhDanh = dinhDanh;
	}

	/**
	 * Mã cư dân nhận của từng căn; căn không có người nhận vắng khỏi map. Mỗi cư dân tính
	 * một lần cho mỗi căn.
	 */
	Map<String, List<String>> cua(Collection<String> maCanHo, LocalDate ngay) {
		Map<String, List<String>> theoCan = this.cuTru.maCuDanDangCuTruTheoCan(maCanHo, ngay);
		if (theoCan.isEmpty()) {
			return Map.of();
		}
		Set<String> tatCa = theoCan.values().stream().flatMap(List::stream).collect(Collectors.toSet());
		Map<String, ThongTinCuDan> taiKhoan = this.dinhDanh.chiTietCuDanTheoMa(tatCa);
		Map<String, List<String>> ketQua = new LinkedHashMap<>();
		theoCan.forEach((can, cuDan) -> {
			List<String> nhan = cuDan.stream().filter(ma -> hoatDong(taiKhoan.get(ma))).distinct().toList();
			if (!nhan.isEmpty()) {
				ketQua.put(can, nhan);
			}
		});
		return ketQua;
	}

	private static boolean hoatDong(ThongTinCuDan cuDan) {
		return cuDan != null && TAI_KHOAN_HOAT_DONG.equals(cuDan.trangThaiTaiKhoan());
	}

}
