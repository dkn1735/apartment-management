package vn.edu.hust.chungcu.hotro.service;

import static vn.edu.hust.chungcu.auth.dto.VaiTro.BAN_QUAN_LY;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.CU_DAN;
import static vn.edu.hust.chungcu.auth.dto.VaiTro.KY_THUAT;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.hotro.dto.ChiTietPhieuHoTro;
import vn.edu.hust.chungcu.hotro.dto.TomTatPhieuHoTro;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroQuery;
import vn.edu.hust.chungcu.hotro.repository.PhieuHoTroQuery.PhamViPhieu;

/**
 * Tra cứu phiếu hỗ trợ theo phạm vi của người gọi (spec 0038, AC-5 đến AC-9). Phiếu ngoài
 * phạm vi trả cùng 404 như phiếu không tồn tại.
 */
@Service
public class TraCuuPhieuHoTroService {

	private static final String SORT_MAC_DINH = "thoiGianGui,desc";

	private final PhieuHoTroQuery query;

	private final TepDinhKemPhieuService tepDinhKem;

	public TraCuuPhieuHoTroService(PhieuHoTroQuery query, TepDinhKemPhieuService tepDinhKem) {
		this.query = query;
		this.tepDinhKem = tepDinhKem;
	}

	@Transactional(readOnly = true)
	public ChiTietPhieuHoTro chiTiet(PhamViTruyCap phamVi, String maTicketTho) {
		String maTicket = NhapLieuPhieuHoTro.maTicket(maTicketTho);
		if (maTicket == null) {
			throw PhieuHoTroLoi.khongThay();
		}
		return this.query.chiTiet(maTicket, phamViPhieu(phamVi))
			.map(this.tepDinhKem::kemTep)
			.orElseThrow(PhieuHoTroLoi::khongThay);
	}

	/**
	 * Phiếu của các căn đang cư trú, mới nhất trước; sắp xếp cố định, không nhận
	 * {@code sort}.
	 */
	@Transactional(readOnly = true)
	public PageResponse<TomTatPhieuHoTro> danhSach(PhamViTruyCap phamVi, String maCanHoTho, String trangThaiTho,
			String page, String size) {
		List<FieldError> loi = new ArrayList<>();
		String trangThai = NhapLieuPhieuHoTro.thamSo(trangThaiTho);
		if (trangThai != null && !GiaTriPhieuHoTro.TRANG_THAI.contains(trangThai)) {
			loi.add(new FieldError("trangThai", "Trạng thái không hợp lệ"));
		}
		TrangYeuCau trang = TrangYeuCau.tu(page, size, null, Set.of("thoiGianGui"), SORT_MAC_DINH, loi);
		if (!loi.isEmpty()) {
			throw PhieuHoTroLoi.duLieuKhongHopLe(loi);
		}
		String maCanHo = NhapLieuPhieuHoTro.maCanHoLoc(maCanHoTho);
		List<String> canHo = phamVi.maCanHo();
		if (maCanHo != null) {
			phamVi.yeuCauCanHo(maCanHo);
			canHo = List.of(maCanHo);
		}
		long tong = this.query.dem(canHo, trangThai);
		return PageResponse.of(this.query.trang(canHo, trangThai, trang), trang, tong);
	}

	/** Các căn đang cư trú của người gọi, tăng dần (AC-5a). */
	public List<String> canCuaToi(PhamViTruyCap phamVi) {
		return phamVi.maCanHo();
	}

	static PhamViPhieu phamViPhieu(PhamViTruyCap phamVi) {
		List<String> canHo = phamVi.coVaiTro(CU_DAN) ? phamVi.maCanHo() : List.of();
		boolean nhanVienToa = phamVi.coVaiTro(BAN_QUAN_LY) || phamVi.coVaiTro(KY_THUAT);
		return new PhamViPhieu(canHo, nhanVienToa ? phamVi.maToaNha() : List.of());
	}

}
