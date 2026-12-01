package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.util.Objects;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.dto.SuaChiSoRequest;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoGhi;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoQuery;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.TepService;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Sửa bản ghi của kỳ hiện tại (spec 0018, AC-7 đến AC-9, AC-11, AC-12; spec 0019, AC-10;
 * spec 0021, AC-5, AC-6).
 */
@Service
public class SuaChiSoService {

	private final NguoiGhiChiSo nguoiGhi;

	private final KhoaDongHo khoaDongHo;

	private final BanGhiChiSoQuery query;

	private final BanGhiChiSoGhi ghi;

	private final HienThiBanGhi hienThi;

	private final NhatKyService nhatKy;

	private final TepService tep;

	private final TransactionTemplate giaoDich;

	SuaChiSoService(NguoiGhiChiSo nguoiGhi, KhoaDongHo khoaDongHo, BanGhiChiSoQuery query, BanGhiChiSoGhi ghi,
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

	public BanGhiChiSoResponse sua(PhamViTruyCap phamVi, String readingId, SuaChiSoRequest request) {
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, readingId, request));
		}
		catch (DataIntegrityViolationException ex) {
			throw BanGhiLoi.dich(ex);
		}
	}

	private BanGhiChiSoResponse trongGiaoDich(PhamViTruyCap phamVi, String readingId, SuaChiSoRequest request) {
		NguoiGhiChiSo.Phien phien = this.nguoiGhi.sua(phamVi);
		NhapLieuChiSo.Sua moi = NhapLieuChiSo.sua(request);
		String ma = NhapLieuChiSo.maBanGhi(readingId);
		if (ma == null) {
			throw DongHoLoi.khongThay();
		}
		// Đọc chưa khóa chỉ để biết đồng hồ; mã đồng hồ của bản ghi không bao giờ đổi
		String maDongHo = this.query.theoMa(ma).orElseThrow(DongHoLoi::khongThay).maDongHo();
		DongHoDong dongHo = this.khoaDongHo.khoa(phamVi, maDongHo, phien.ky()).dong();
		if (!this.query.khoaDong(ma)) {
			throw DongHoLoi.khongThay();
		}
		BanGhiChiSoDong cu = this.query.theoMa(ma).orElseThrow(DongHoLoi::khongThay);
		kiemSuaDuoc(dongHo, cu, phien.ky());
		// Ghi lại bản ghi lỗi luôn tính là có đổi
		if (!PhanLoaiChiSo.DONG_HO_LOI.equals(cu.trangThaiGhi())
				&& ChiTietSuaChiSo.cungSo(cu.chiSoHienTai(), moi.chiSoHienTai())
				&& Objects.equals(cu.ghiChu(), moi.ghiChu()) && Objects.equals(cu.maTepAnh(), moi.maTepAnh())) {
			// Bản ghi chờ cũ chưa có ảnh vẫn bị đòi ảnh dù không đổi gì
			BanGhiLoi.yeuCauAnh(cu.trangThaiGhi(), moi.maTepAnh());
			return this.hienThi.dung(cu);
		}
		BanGhiChiSoGhi.GiaTri giaTri = phanLoai(cu, moi, phien.ky());
		BanGhiLoi.yeuCauAnh(giaTri.trangThaiGhi(), giaTri.maTepAnh());
		// Cùng ảnh thì giữ nguyên; ảnh cũ đã thay vẫn ở trạng thái đã gắn
		if (moi.maTepAnh() != null && !moi.maTepAnh().equals(cu.maTepAnh())) {
			this.tep.gan(moi.maTepAnh(), MucDichTep.ANH_CHI_SO, phien.maNguoiDung());
		}
		this.ghi.sua(ma, giaTri, moi.lyDo(), phien.maNguoiDung(), phien.bayGio());
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.CHISO_SUA_CHI_SO, phien.maNguoiDung(),
				DoiTuongTacDong.banGhiChiSo(ma), ChiTietSuaChiSo.giua(cu, giaTri, moi.lyDo())));
		return this.hienThi.dung(this.query.theoMa(ma).orElseThrow());
	}

	private static void kiemSuaDuoc(DongHoDong dongHo, BanGhiChiSoDong banGhi, String ky) {
		if (!GiaTriDongHo.DANG_HOAT_DONG.equals(dongHo.trangThai())) {
			throw DongHoLoi.daNgung();
		}
		if (GiaTriNgoaiLe.DA_DUYET.equals(banGhi.ketQuaXacMinh())) {
			throw BanGhiLoi.daXacMinh();
		}
		if (!banGhi.kyGhiChiSo().equals(ky)) {
			throw BanGhiLoi.hetKySua();
		}
	}

	/**
	 * So với chỉ số kỳ trước đang lưu, không tính lại; mức so sánh tính lúc sửa. Đứt niêm
	 * phong luôn chờ BQL, không hỏi xác nhận (spec 0019, AC-10).
	 */
	private BanGhiChiSoGhi.GiaTri phanLoai(BanGhiChiSoDong cu, NhapLieuChiSo.Sua moi, String ky) {
		if (GiaTriNgoaiLe.DUT_NIEM_PHONG.equals(cu.loaiSuCo())) {
			if (moi.ghiChu() == null) {
				throw BanGhiLoi.canGhiChu();
			}
			return new BanGhiChiSoGhi.GiaTri(moi.chiSoHienTai(), null, PhanLoaiChiSo.CHO_XAC_MINH, false, moi.ghiChu(),
					moi.maTepAnh());
		}
		BigDecimal mucSoSanh = this.query.mucSoSanh(cu.maDongHo(), ky).orElse(null);
		PhanLoaiChiSo.KetQua ketQua = PhanLoaiChiSo.cua(moi.chiSoHienTai(), cu.chiSoKyTruoc(), mucSoSanh);
		BanGhiLoi.yeuCauXacNhan(ketQua, moi.xacNhanBatThuong(), cu.chiSoKyTruoc(), mucSoSanh);
		return new BanGhiChiSoGhi.GiaTri(moi.chiSoHienTai(), ketQua.luongTieuThu(), ketQua.trangThaiGhi(),
				ketQua.tangBatThuong(), moi.ghiChu(), moi.maTepAnh());
	}

}
