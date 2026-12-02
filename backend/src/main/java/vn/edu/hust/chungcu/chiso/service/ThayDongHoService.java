package vn.edu.hust.chungcu.chiso.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.dto.ThayDongHoRequest;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.chiso.repository.DongHoGhi;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Thay đồng hồ trong một transaction (spec 0017, AC-12): ngừng dòng cũ trước rồi mới thêm
 * dòng mới, vì index một phần không hoãn được.
 */
@Service
public class ThayDongHoService {

	private final NguoiGhi nguoiGhi;

	private final KhoaTinhPhi khoaTinhPhi;

	private final KhoaDongHo khoaDongHo;

	private final NgungDongHo ngungDongHo;

	private final DongHoGhi ghi;

	private final DocDongHo doc;

	private final NhatKyService nhatKy;

	private final TransactionTemplate giaoDich;

	ThayDongHoService(NguoiGhi nguoiGhi, KhoaTinhPhi khoaTinhPhi, KhoaDongHo khoaDongHo, NgungDongHo ngungDongHo,
			DongHoGhi ghi, DocDongHo doc, NhatKyService nhatKy, PlatformTransactionManager transactionManager) {
		this.nguoiGhi = nguoiGhi;
		this.khoaTinhPhi = khoaTinhPhi;
		this.khoaDongHo = khoaDongHo;
		this.ngungDongHo = ngungDongHo;
		this.ghi = ghi;
		this.doc = doc;
		this.nhatKy = nhatKy;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public DongHoResponse thay(PhamViTruyCap phamVi, String meterId, ThayDongHoRequest request) {
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, meterId, request));
		}
		catch (DataIntegrityViolationException ex) {
			throw DongHoLoi.dich(ex);
		}
	}

	private DongHoResponse trongGiaoDich(PhamViTruyCap phamVi, String meterId, ThayDongHoRequest request) {
		this.khoaTinhPhi.giuKhoaChung();
		NguoiGhi.PhienGhi phien = this.nguoiGhi.cua(phamVi);
		NhapLieuDongHo.Thay moi = NhapLieuDongHo.thay(request, phien.homNay());
		KhoaDongHo.DaKhoa daKhoa = this.khoaDongHo.khoa(phamVi, meterId, phien.ky());
		DongHoDong cu = daKhoa.dong();
		NhapLieuDongHo.Ngung ngung = moi.ngung();
		this.ngungDongHo.ngung(cu, ngung, phien, "ngayThay");
		String viTri = (moi.viTriLapDat() != null) ? moi.viTriLapDat() : cu.viTriLapDat();
		String maMoi = this.ghi.them(new DongHoGhi.Moi(cu.maCanHo(), cu.maKhuVuc(), cu.loaiDongHo(), viTri,
				moi.soSeri(), moi.chiSoBanDau(), ngung.ngayNgung(), cu.maDongHo()), phien.maNvbql(), phien.bayGio());
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.CHISO_THAY_DONG_HO, phien.maNguoiDung(),
				DoiTuongTacDong.dongHo(cu.maDongHo()), new ChiTietThayDongHo(ngung.ngayNgung(), ngung.chiSoCuoi(),
						ngung.khongDocDuoc(), ngung.lyDo(), maMoi, moi.soSeri(), moi.chiSoBanDau())));
		return this.doc.sauKhiGhi(maMoi, daKhoa.noiLap(), phien.ky());
	}

}
