package vn.edu.hust.chungcu.chiso.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.dto.NgungDongHoRequest;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/** Ngừng sử dụng đồng hồ (spec 0017, AC-11, AC-13). */
@Service
public class NgungDongHoService {

	private final NguoiGhi nguoiGhi;

	private final KhoaTinhPhi khoaTinhPhi;

	private final KhoaDongHo khoaDongHo;

	private final NgungDongHo ngungDongHo;

	private final DocDongHo doc;

	private final NhatKyService nhatKy;

	NgungDongHoService(NguoiGhi nguoiGhi, KhoaTinhPhi khoaTinhPhi, KhoaDongHo khoaDongHo, NgungDongHo ngungDongHo,
			DocDongHo doc, NhatKyService nhatKy) {
		this.nguoiGhi = nguoiGhi;
		this.khoaTinhPhi = khoaTinhPhi;
		this.khoaDongHo = khoaDongHo;
		this.ngungDongHo = ngungDongHo;
		this.doc = doc;
		this.nhatKy = nhatKy;
	}

	@Transactional
	public DongHoResponse ngung(PhamViTruyCap phamVi, String meterId, NgungDongHoRequest request) {
		this.khoaTinhPhi.giuKhoaChung();
		NguoiGhi.PhienGhi phien = this.nguoiGhi.cua(phamVi);
		NhapLieuDongHo.Ngung moi = NhapLieuDongHo.ngung(request, phien.homNay());
		KhoaDongHo.DaKhoa daKhoa = this.khoaDongHo.khoa(phamVi, meterId, phien.ky());
		String ma = daKhoa.dong().maDongHo();
		this.ngungDongHo.ngung(daKhoa.dong(), moi, phien, "ngayNgung");
		this.nhatKy
			.ghi(new SuKienNhatKy(LoaiThaoTac.CHISO_NGUNG_DONG_HO, phien.maNguoiDung(), DoiTuongTacDong.dongHo(ma),
					new ChiTietNgungDongHo(moi.ngayNgung(), moi.chiSoCuoi(), moi.khongDocDuoc(), moi.lyDo())));
		return this.doc.sauKhiGhi(ma, daKhoa.noiLap(), phien.ky());
	}

}
