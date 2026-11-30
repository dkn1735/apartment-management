package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.dto.GhiChiSoRequest;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoGhi;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoQuery;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.TepService;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/** Ghi chỉ số của kỳ hiện tại (spec 0018, AC-3 đến AC-5, AC-11, AC-12). */
@Service
public class GhiChiSoService {

	private final NguoiGhiChiSo nguoiGhi;

	private final KhoaDongHo khoaDongHo;

	private final BanGhiChiSoQuery query;

	private final BanGhiChiSoGhi ghi;

	private final HienThiBanGhi hienThi;

	private final NhatKyService nhatKy;

	private final TepService tep;

	private final TransactionTemplate giaoDich;

	GhiChiSoService(NguoiGhiChiSo nguoiGhi, KhoaDongHo khoaDongHo, BanGhiChiSoQuery query, BanGhiChiSoGhi ghi,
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

	public BanGhiChiSoResponse ghi(PhamViTruyCap phamVi, GhiChiSoRequest request) {
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, request));
		}
		catch (DataIntegrityViolationException ex) {
			throw BanGhiLoi.dich(ex);
		}
	}

	private BanGhiChiSoResponse trongGiaoDich(PhamViTruyCap phamVi, GhiChiSoRequest request) {
		NguoiGhiChiSo.Phien phien = this.nguoiGhi.ghiMoi(phamVi);
		NhapLieuChiSo.Ghi moi = NhapLieuChiSo.ghi(request);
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
		BigDecimal mucSoSanh = this.query.mucSoSanh(ma, phien.ky()).orElse(null);
		PhanLoaiChiSo.KetQua ketQua = PhanLoaiChiSo.cua(moi.chiSoHienTai(), kyTruoc, mucSoSanh);
		BanGhiLoi.yeuCauXacNhan(ketQua, moi.xacNhanBatThuong(), kyTruoc, mucSoSanh);
		BanGhiLoi.yeuCauAnh(ketQua.trangThaiGhi(), moi.maTepAnh());
		// Gắn trước câu INSERT để dòng tệp bị khóa trước khi khóa ngoại được kiểm
		if (moi.maTepAnh() != null) {
			this.tep.gan(moi.maTepAnh(), MucDichTep.ANH_CHI_SO, phien.maNguoiDung());
		}
		String maBanGhi = this.ghi.them(ma, phien.ky(), phien.maNvKyThuat(), kyTruoc,
				new BanGhiChiSoGhi.GiaTri(moi.chiSoHienTai(), ketQua.luongTieuThu(), ketQua.trangThaiGhi(),
						ketQua.tangBatThuong(), moi.ghiChu(), moi.maTepAnh()),
				phien.bayGio());
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.CHISO_GHI_CHI_SO, phien.maNguoiDung(),
				DoiTuongTacDong.banGhiChiSo(maBanGhi),
				new ChiTietGhiChiSo(ma, phien.ky(), kyTruoc, moi.chiSoHienTai(), ketQua.luongTieuThu(),
						ketQua.trangThaiGhi(), ketQua.tangBatThuong(), moi.ghiChu(), moi.maTepAnh())));
		return this.hienThi.dung(this.query.theoMa(maBanGhi).orElseThrow());
	}

}
