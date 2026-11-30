package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.dto.BaoSuCoRequest;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoGhi;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoQuery;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.TepService;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/** Kỹ thuật viên báo đồng hồ có sự cố trong kỳ hiện tại (spec 0019, AC-2 đến AC-4). */
@Service
public class BaoSuCoService {

	private final NguoiGhiChiSo nguoiGhi;

	private final KhoaDongHo khoaDongHo;

	private final BanGhiChiSoQuery query;

	private final BanGhiChiSoGhi ghi;

	private final HienThiBanGhi hienThi;

	private final NhatKyService nhatKy;

	private final TepService tep;

	private final TransactionTemplate giaoDich;

	BaoSuCoService(NguoiGhiChiSo nguoiGhi, KhoaDongHo khoaDongHo, BanGhiChiSoQuery query, BanGhiChiSoGhi ghi,
			HienThiBanGhi hienThi, NhatKyService nhatKy, TepService tep,
			PlatformTransactionManager transactionManager) {
		this.nguoiGhi = nguoiGhi;
		this.khoaDongHo = khoaDongHo;
		this.query = query;
		this.ghi = ghi;
		this.hienThi = hienThi;
		this.nhatKy = nhatKy;
		this.tep = tep;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public BanGhiChiSoResponse bao(PhamViTruyCap phamVi, BaoSuCoRequest request) {
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, request));
		}
		catch (DataIntegrityViolationException ex) {
			throw BanGhiLoi.dich(ex);
		}
	}

	private BanGhiChiSoResponse trongGiaoDich(PhamViTruyCap phamVi, BaoSuCoRequest request) {
		NguoiGhiChiSo.Phien phien = this.nguoiGhi.ghiMoi(phamVi);
		NhapLieuNgoaiLe.BaoSuCo moi = NhapLieuNgoaiLe.baoSuCo(request);
		DongHoDong dongHo = this.khoaDongHo.khoa(phamVi, moi.maDongHo(), phien.ky()).dong();
		String ma = dongHo.maDongHo();
		if (!GiaTriDongHo.DANG_HOAT_DONG.equals(dongHo.trangThai())) {
			throw DongHoLoi.daNgung();
		}
		if (!moi.kyGhiChiSo().equals(phien.ky())) {
			throw BanGhiLoi.saiKy(phien.ky());
		}
		if (this.query.cuaKy(ma, phien.ky()).isPresent()) {
			throw BanGhiLoi.daGhiKyNay();
		}
		BigDecimal kyTruoc = this.query.ghiNhanTruoc(ma, phien.ky())
			.map(BanGhiChiSoQuery.KyTruoc::chiSo)
			.orElse(dongHo.chiSoBanDau());
		// Chỉ đứt niêm phong có số đọc và cần BQL xác minh
		String trangThai = GiaTriNgoaiLe.DUT_NIEM_PHONG.equals(moi.loaiSuCo()) ? PhanLoaiChiSo.CHO_XAC_MINH
				: PhanLoaiChiSo.DONG_HO_LOI;
		BanGhiLoi.yeuCauAnh(trangThai, moi.maTepAnh());
		if (moi.maTepAnh() != null) {
			this.tep.gan(moi.maTepAnh(), MucDichTep.ANH_CHI_SO, phien.maNguoiDung());
		}
		String maBanGhi = this.ghi.baoSuCo(new BanGhiChiSoGhi.SuCo(ma, phien.ky(), phien.maNvKyThuat(), kyTruoc,
				moi.loaiSuCo(), moi.chiSoHienTai(), trangThai, moi.ghiChu(), moi.maTepAnh()), phien.bayGio());
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.CHISO_BAO_SU_CO, phien.maNguoiDung(),
				DoiTuongTacDong.banGhiChiSo(maBanGhi), new ChiTietBaoSuCo(ma, phien.ky(), moi.loaiSuCo(), kyTruoc,
						moi.chiSoHienTai(), trangThai, moi.ghiChu(), moi.maTepAnh())));
		return this.hienThi.dung(this.query.theoMa(maBanGhi).orElseThrow());
	}

}
