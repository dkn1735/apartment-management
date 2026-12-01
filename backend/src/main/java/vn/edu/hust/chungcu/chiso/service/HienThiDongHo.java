package vn.edu.hust.chungcu.chiso.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;

/** Dựng response từ dòng đồng hồ; số lần truy vấn không tăng theo số dòng (AC-4). */
@Component
class HienThiDongHo {

	private final ViTriLapService viTriLap;

	private final CuTruDinhDanhService dinhDanh;

	HienThiDongHo(ViTriLapService viTriLap, CuTruDinhDanhService dinhDanh) {
		this.viTriLap = viTriLap;
		this.dinhDanh = dinhDanh;
	}

	/**
	 * @param khuVuc mọi khu vực mà các dòng trỏ tới, theo mã
	 * @param ky kỳ hiện tại đã dùng để đọc các dòng
	 */
	List<DongHoResponse> dung(List<DongHoDong> dong, Map<String, KhuVucViTri> khuVuc, String ky,
			GocNhinDongHo gocNhin) {
		Map<String, String> toaCanHo = this.viTriLap
			.toaNhaCuaCanHo(dong.stream().map(DongHoDong::maCanHo).filter(Objects::nonNull).distinct().toList());
		boolean nhanVien = gocNhin == GocNhinDongHo.NHAN_VIEN;
		Map<String, String> hoTen = nhanVien
				? this.dinhDanh.hoTenNvbqlTheoMa(
						dong.stream().map(DongHoDong::maNvbqlCapNhat).filter(Objects::nonNull).distinct().toList())
				: Map.of();
		return dong.stream().map(d -> {
			KhuVucViTri khu = (d.maKhuVuc() != null) ? khuVuc.get(d.maKhuVuc()) : null;
			String toa = (khu != null) ? khu.maToaNha() : toaCanHo.get(d.maCanHo());
			if (!nhanVien) {
				return rutGon(d, toa);
			}
			String nguoiCapNhat = (d.maNvbqlCapNhat() != null) ? hoTen.get(d.maNvbqlCapNhat()) : null;
			return day(d, (khu != null) ? khu.tenKhuVuc() : null, toa, ky, nguoiCapNhat);
		}).toList();
	}

	private static DongHoResponse day(DongHoDong d, String tenKhuVuc, String toa, String ky, String nguoiCapNhat) {
		boolean dangDung = GiaTriDongHo.DANG_HOAT_DONG.equals(d.trangThai());
		return new DongHoResponse(d.maDongHo(), d.loaiDongHo(), d.maCanHo(), d.maKhuVuc(), tenKhuVuc, toa,
				d.viTriLapDat(), d.soSeri(), d.trangThai(), d.chiSoBanDau(), d.ngayLapDat(), d.chiSoCuoi(),
				d.ngayNgung(), d.lyDoNgung(), d.maDongHoThayCho(), d.maDongHoThayThe(), d.chiSoGanNhat(), ky,
				dangDung ? GiaTriDongHo.tinhTrangKy(d.trangThaiGhiKy()) : null, nguoiCapNhat, d.capNhatLuc());
	}

	/** Góc nhìn cư dân chỉ giữ các trường của AC-6. */
	private static DongHoResponse rutGon(DongHoDong d, String toa) {
		return new DongHoResponse(d.maDongHo(), d.loaiDongHo(), d.maCanHo(), null, null, toa, d.viTriLapDat(),
				d.soSeri(), d.trangThai(), d.chiSoBanDau(), d.ngayLapDat(), null, null, null, null, null, null, null,
				null, null, null);
	}

}
