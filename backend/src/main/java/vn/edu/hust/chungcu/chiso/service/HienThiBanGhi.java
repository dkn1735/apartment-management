package vn.edu.hust.chungcu.chiso.service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.auth.service.NguoiDungTraCuuService;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;

/** Dựng response của một bản ghi chỉ số (spec 0018, AC-6). */
@Component
class HienThiBanGhi {

	private final CuTruDinhDanhService dinhDanh;

	private final NguoiDungTraCuuService nguoiDung;

	HienThiBanGhi(CuTruDinhDanhService dinhDanh, NguoiDungTraCuuService nguoiDung) {
		this.dinhDanh = dinhDanh;
		this.nguoiDung = nguoiDung;
	}

	BanGhiChiSoResponse dung(BanGhiChiSoDong d) {
		return dung(List.of(d)).get(0);
	}

	/** Tên người lấy theo lô: số truy vấn không tăng theo số dòng (spec 0019, AC-5). */
	List<BanGhiChiSoResponse> dung(List<BanGhiChiSoDong> dong) {
		Map<String, String> nguoiGhi = this.dinhDanh.hoTenNvKyThuatTheoMa(ma(dong, BanGhiChiSoDong::maNvKyThuat));
		Map<String, String> nguoiSua = this.nguoiDung.hoTenTheoMa(ma(dong, BanGhiChiSoDong::maNguoiSua));
		Map<String, String> nguoiXacMinh = this.dinhDanh.hoTenNvbqlTheoMa(ma(dong, BanGhiChiSoDong::maNvbqlXacMinh));
		return dong.stream()
			.map(d -> new BanGhiChiSoResponse(d.maBanGhi(), d.maDongHo(), d.kyGhiChiSo(), d.chiSoKyTruoc(),
					d.chiSoHienTai(), d.luongTieuThu(), d.trangThaiGhi(), d.tangBatThuong(), d.ghiChu(),
					d.lyDoChinhSua(), nguoiGhi.get(d.maNvKyThuat()), d.thoiGianGhi(), ten(nguoiSua, d.maNguoiSua()),
					d.suaLuc(), d.loaiSuCo(), d.ketQuaXacMinh(), d.loaiNgoaiLe(), d.giaTriQuayVong(), d.chiSoCuoiCu(),
					d.chiSoDauMoi(), d.ghiChuXacMinh(), ten(nguoiXacMinh, d.maNvbqlXacMinh()), d.xacMinhLuc(),
					d.maTepAnh()))
			.toList();
	}

	private static List<String> ma(List<BanGhiChiSoDong> dong, Function<BanGhiChiSoDong, String> lay) {
		return dong.stream().map(lay).filter(Objects::nonNull).distinct().toList();
	}

	/** {@code Map.of()} ném lỗi khi tra khóa {@code null}. */
	private static String ten(Map<String, String> hoTen, String ma) {
		return (ma != null) ? hoTen.get(ma) : null;
	}

}
