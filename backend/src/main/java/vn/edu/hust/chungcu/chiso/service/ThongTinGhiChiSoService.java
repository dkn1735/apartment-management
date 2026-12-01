package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.dto.ThongTinGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoQuery;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;

/** Thông tin để ghi chỉ số một đồng hồ (spec 0018, AC-2). */
@Service
public class ThongTinGhiChiSoService {

	private final NguoiGhiChiSo nguoiGhi;

	private final DongHoQuery dongHoQuery;

	private final TraNoiLap traNoiLap;

	private final DocDongHo docDongHo;

	private final BanGhiChiSoQuery banGhi;

	private final HienThiBanGhi hienThi;

	ThongTinGhiChiSoService(NguoiGhiChiSo nguoiGhi, DongHoQuery dongHoQuery, TraNoiLap traNoiLap, DocDongHo docDongHo,
			BanGhiChiSoQuery banGhi, HienThiBanGhi hienThi) {
		this.nguoiGhi = nguoiGhi;
		this.dongHoQuery = dongHoQuery;
		this.traNoiLap = traNoiLap;
		this.docDongHo = docDongHo;
		this.banGhi = banGhi;
		this.hienThi = hienThi;
	}

	@Transactional(readOnly = true)
	public ThongTinGhiChiSoResponse xem(PhamViTruyCap phamVi, String meterId) {
		String ma = NhapLieuDongHo.maDongHo(meterId);
		if (ma == null) {
			throw DongHoLoi.khongThay();
		}
		String ky = this.nguoiGhi.kyHienTai();
		DongHoDong dong = this.dongHoQuery.cua(ma, ky).orElseThrow(DongHoLoi::khongThay);
		NoiLap noiLap = this.traNoiLap.trongPhamVi(phamVi, dong.maCanHo(), dong.maKhuVuc());
		Optional<BanGhiChiSoQuery.KyTruoc> truoc = this.banGhi.ghiNhanTruoc(ma, ky);
		BigDecimal chiSoKyTruoc = truoc.map(BanGhiChiSoQuery.KyTruoc::chiSo).orElse(dong.chiSoBanDau());
		BanGhiChiSoResponse kyNay = this.banGhi.cuaKy(ma, ky).map(this.hienThi::dung).orElse(null);
		return new ThongTinGhiChiSoResponse(this.docDongHo.sauKhiGhi(ma, noiLap, ky), ky, chiSoKyTruoc,
				truoc.map(BanGhiChiSoQuery.KyTruoc::ky).orElse(null), this.banGhi.mucSoSanh(ma, ky).orElse(null),
				kyNay);
	}

}
