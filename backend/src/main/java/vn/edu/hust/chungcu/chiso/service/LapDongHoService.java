package vn.edu.hust.chungcu.chiso.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.dto.LapDongHoRequest;
import vn.edu.hust.chungcu.chiso.repository.DongHoGhi;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/** Lắp đồng hồ mới (spec 0017, AC-7 đến AC-9). Trùng do index chặn lúc ghi. */
@Service
public class LapDongHoService {

	private final NguoiGhi nguoiGhi;

	private final TraNoiLap traNoiLap;

	private final DongHoGhi ghi;

	private final DocDongHo doc;

	private final NhatKyService nhatKy;

	private final TransactionTemplate giaoDich;

	LapDongHoService(NguoiGhi nguoiGhi, TraNoiLap traNoiLap, DongHoGhi ghi, DocDongHo doc, NhatKyService nhatKy,
			PlatformTransactionManager transactionManager) {
		this.nguoiGhi = nguoiGhi;
		this.traNoiLap = traNoiLap;
		this.ghi = ghi;
		this.doc = doc;
		this.nhatKy = nhatKy;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public DongHoResponse lap(PhamViTruyCap phamVi, LapDongHoRequest request) {
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, request));
		}
		catch (DataIntegrityViolationException ex) {
			throw DongHoLoi.dich(ex);
		}
	}

	private DongHoResponse trongGiaoDich(PhamViTruyCap phamVi, LapDongHoRequest request) {
		NguoiGhi.PhienGhi phien = this.nguoiGhi.cua(phamVi);
		NhapLieuDongHo.Lap moi = NhapLieuDongHo.lap(request, phien.homNay());
		NoiLap noiLap = this.traNoiLap.trongPhamVi(phamVi, moi.maCanHo(), moi.maKhuVuc());
		this.traNoiLap.khoaCanHo(moi.maCanHo());
		String ma = this.ghi.them(new DongHoGhi.Moi(moi.maCanHo(), moi.maKhuVuc(), moi.loaiDongHo(), moi.viTriLapDat(),
				moi.soSeri(), moi.chiSoBanDau(), moi.ngayLapDat(), null), phien.maNvbql(), phien.bayGio());
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.CHISO_LAP_DONG_HO, phien.maNguoiDung(), DoiTuongTacDong.dongHo(ma),
				new ChiTietLapDongHo(moi.maCanHo(), moi.maKhuVuc(), moi.loaiDongHo(), moi.soSeri(), moi.chiSoBanDau(),
						moi.ngayLapDat())));
		return this.doc.sauKhiGhi(ma, noiLap, phien.ky());
	}

}
