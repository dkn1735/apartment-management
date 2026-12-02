package vn.edu.hust.chungcu.thanhtoan.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.thanhtoan.dto.GiaoDichDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichQuery;

/** Dựng {@link GiaoDichDoiSoat} từ dòng đọc, tra họ tên theo lô (spec 0027, AC-13). */
@Component
class GiaoDichDoiSoatMapper {

	private final CuTruDinhDanhService dinhDanh;

	GiaoDichDoiSoatMapper(CuTruDinhDanhService dinhDanh) {
		this.dinhDanh = dinhDanh;
	}

	List<GiaoDichDoiSoat> dung(List<GiaoDichQuery.Dong> dong) {
		Map<String, ThongTinCuDan> nguoiNop = this.dinhDanh
			.chiTietCuDanTheoMa(dong.stream().map(GiaoDichQuery.Dong::maCuDan).distinct().toList());
		Set<String> maKeToan = dong.stream()
			.flatMap(d -> Stream.of(d.maKeToanThu(), d.maKeToanDoiSoat(), d.maKeToanHuy()))
			.filter(Objects::nonNull)
			.collect(Collectors.toSet());
		Map<String, String> tenKeToan = this.dinhDanh.hoTenKeToanTheoMa(maKeToan);
		return dong.stream().map(d -> {
			ThongTinCuDan nguoi = nguoiNop.get(d.maCuDan());
			boolean tienMat = "Tiền mặt".equals(d.phuongThuc());
			return new GiaoDichDoiSoat(d.maGiaoDich(), tienMat ? d.thamChieu() : null, d.thamChieu(), d.maThongBaoPhi(),
					d.ky(), d.maCanHo(), d.maToaNha(), d.phuongThuc(), TienNguyen.dong(d.soTien()), d.thoiGian(),
					d.trangThai(), d.ketQua(), d.phanLoaiLuc(), TienNguyen.dong(d.duNo()), d.maCuDan(),
					(nguoi == null) ? null : nguoi.hoTen(), d.maKeToanThu(), ten(tenKeToan, d.maKeToanThu()),
					d.maKeToanDoiSoat(), ten(tenKeToan, d.maKeToanDoiSoat()), d.thoiGianDoiSoat(), d.ghiChu(),
					d.lyDoHuy(), ten(tenKeToan, d.maKeToanHuy()), d.huyLuc());
		}).toList();
	}

	/** Map của {@code hoTenKeToanTheoMa} có thể bất biến, không nhận khóa null. */
	private static String ten(Map<String, String> tenKeToan, String ma) {
		return (ma == null) ? null : tenKeToan.get(ma);
	}

}
