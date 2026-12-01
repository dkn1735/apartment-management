package vn.edu.hust.chungcu.chiso.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.dto.SuaDongHoRequest;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.chiso.repository.DongHoGhi;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/** Sửa thông tin đồng hồ đang dùng (spec 0017, AC-10). Không đổi gì thì không ghi. */
@Service
public class SuaDongHoService {

	private final NguoiGhi nguoiGhi;

	private final KhoaDongHo khoaDongHo;

	private final DongHoQuery query;

	private final DongHoGhi ghi;

	private final DocDongHo doc;

	private final NhatKyService nhatKy;

	private final TransactionTemplate giaoDich;

	SuaDongHoService(NguoiGhi nguoiGhi, KhoaDongHo khoaDongHo, DongHoQuery query, DongHoGhi ghi, DocDongHo doc,
			NhatKyService nhatKy, PlatformTransactionManager transactionManager) {
		this.nguoiGhi = nguoiGhi;
		this.khoaDongHo = khoaDongHo;
		this.query = query;
		this.ghi = ghi;
		this.doc = doc;
		this.nhatKy = nhatKy;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public DongHoResponse sua(PhamViTruyCap phamVi, String meterId, SuaDongHoRequest request) {
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, meterId, request));
		}
		catch (DataIntegrityViolationException ex) {
			throw DongHoLoi.dich(ex);
		}
	}

	private DongHoResponse trongGiaoDich(PhamViTruyCap phamVi, String meterId, SuaDongHoRequest request) {
		NguoiGhi.PhienGhi phien = this.nguoiGhi.cua(phamVi);
		NhapLieuDongHo.Sua moi = NhapLieuDongHo.sua(request, phien.homNay());
		KhoaDongHo.DaKhoa daKhoa = this.khoaDongHo.khoa(phamVi, meterId, phien.ky());
		DongHoDong cu = daKhoa.dong();
		if (!GiaTriDongHo.DANG_HOAT_DONG.equals(cu.trangThai())) {
			throw DongHoLoi.daNgung();
		}
		String ma = cu.maDongHo();
		ChiTietSuaDongHo doi = ChiTietSuaDongHo.giua(cu, moi);
		if (!doi.khongDoi()) {
			kiemChiSoVaNgay(cu, doi, moi, phien.ky());
			this.ghi.sua(ma, moi.viTriLapDat(), moi.soSeri(), moi.chiSoBanDau(), moi.ngayLapDat(), phien.maNvbql(),
					phien.bayGio());
			this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.CHISO_SUA_DONG_HO, phien.maNguoiDung(),
					DoiTuongTacDong.dongHo(ma), doi));
		}
		return this.doc.sauKhiGhi(ma, daKhoa.noiLap(), phien.ky());
	}

	private void kiemChiSoVaNgay(DongHoDong cu, ChiTietSuaDongHo doi, NhapLieuDongHo.Sua moi, String ky) {
		if ((doi.chiSoBanDau() != null || doi.ngayLapDat() != null)
				&& this.query.kyLonNhat(cu.maDongHo()).isPresent()) {
			throw DongHoLoi.daCoBanGhi();
		}
		if (cu.maDongHoThayCho() != null
				&& moi.ngayLapDat().isBefore(this.query.cua(cu.maDongHoThayCho(), ky).orElseThrow().ngayNgung())) {
			throw DongHoLoi.ngayKhongHopLe("Ngày lắp đặt không được trước ngày ngừng của đồng hồ được thay");
		}
	}

}
