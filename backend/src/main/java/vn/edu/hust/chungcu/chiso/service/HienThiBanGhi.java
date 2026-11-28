package vn.edu.hust.chungcu.chiso.service;

import java.util.List;
import java.util.Map;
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
		Map<String, String> nguoiGhi = this.dinhDanh.hoTenNvKyThuatTheoMa(List.of(d.maNvKyThuat()));
		String nguoiSua = (d.maNguoiSua() != null)
				? this.nguoiDung.hoTenTheoMa(List.of(d.maNguoiSua())).get(d.maNguoiSua()) : null;
		return new BanGhiChiSoResponse(d.maBanGhi(), d.maDongHo(), d.kyGhiChiSo(), d.chiSoKyTruoc(), d.chiSoHienTai(),
				d.luongTieuThu(), d.trangThaiGhi(), d.tangBatThuong(), d.ghiChu(), d.lyDoChinhSua(),
				nguoiGhi.get(d.maNvKyThuat()), d.thoiGianGhi(), nguoiSua, d.suaLuc());
	}

}
