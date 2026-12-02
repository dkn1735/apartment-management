package vn.edu.hust.chungcu.thongbaophi.service;

import java.text.Normalizer;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;
import vn.edu.hust.chungcu.chiso.service.TraCuuDongHoService;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.thongbaophi.dto.ThongBaoPhiChiTiet;
import vn.edu.hust.chungcu.thongbaophi.dto.ThongBaoPhiTomTat;
import vn.edu.hust.chungcu.thongbaophi.repository.ThongBaoPhiQuery;

/**
 * Xem danh sách và chi tiết thông báo phí cho kế toán (spec 0024, AC-15, AC-16). Chỉ
 * thông báo của căn thuộc phạm vi tòa; ngoài phạm vi trả 404 như không tồn tại.
 */
@Service
public class TraCuuThongBaoPhiService {

	private static final Pattern MA = Pattern.compile("^TBP[0-9]{8}$");

	private static final Comparator<ThongBaoPhiChiTiet.DoanDaTinh> THU_TU_DOAN = Comparator
		.comparing((ThongBaoPhiChiTiet.DoanDaTinh d) -> !"Điện".equals(d.loaiDongHo()))
		.thenComparing(ThongBaoPhiChiTiet.DoanDaTinh::maDongHo)
		.thenComparing(ThongBaoPhiChiTiet.DoanDaTinh::nguon);

	private final ThongBaoPhiQuery query;

	private final CanHoCuTruService canHo;

	private final ViTriLapService viTriLap;

	private final CuTruDinhDanhService dinhDanh;

	private final TraCuuDongHoService dongHo;

	TraCuuThongBaoPhiService(ThongBaoPhiQuery query, CanHoCuTruService canHo, ViTriLapService viTriLap,
			CuTruDinhDanhService dinhDanh, TraCuuDongHoService dongHo) {
		this.query = query;
		this.canHo = canHo;
		this.viTriLap = viTriLap;
		this.dinhDanh = dinhDanh;
		this.dongHo = dongHo;
	}

	@Transactional(readOnly = true)
	public PageResponse<ThongBaoPhiTomTat> danhSach(PhamViTruyCap phamVi, String kyTinhPhi, String page, String size) {
		List<FieldError> loi = new ArrayList<>();
		YearMonth ky = NhapLieuTinhPhi.ky(kyTinhPhi, false, loi);
		TrangYeuCau trang = TrangYeuCau.tu(page, size, null, Set.of("kyTinhPhi"), "kyTinhPhi,desc", loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		Set<String> maCanHo = this.canHo.maCanHoThuocBoLoc(phamVi.maToaNha(), null, null);
		if (maCanHo.isEmpty()) {
			return PageResponse.of(List.of(), trang, 0);
		}
		String[] mang = maCanHo.toArray(String[]::new);
		String kyChuoi = (ky == null) ? null : ky.toString();
		long tong = this.query.dem(mang, kyChuoi);
		List<ThongBaoPhiQuery.Dong> dong = this.query.danhSach(mang, kyChuoi, trang);
		Map<String, String> toa = this.viTriLap
			.toaNhaCuaCanHo(dong.stream().map(ThongBaoPhiQuery.Dong::maCanHo).toList());
		return PageResponse.of(dong.stream().map(d -> tomTat(d, toa.get(d.maCanHo()))).toList(), trang, tong);
	}

	@Transactional(readOnly = true)
	public ThongBaoPhiChiTiet chiTiet(PhamViTruyCap phamVi, String maRaw) {
		String ma = Normalizer.normalize(maRaw, Normalizer.Form.NFC).strip().toUpperCase(Locale.ROOT);
		if (!MA.matcher(ma).matches()) {
			throw ThongBaoPhiLoi.khongThay();
		}
		ThongBaoPhiQuery.Dong tbp = this.query.cua(ma).orElseThrow(ThongBaoPhiLoi::khongThay);
		String maToaNha = this.viTriLap.toaNhaCuaCanHo(List.of(tbp.maCanHo())).get(tbp.maCanHo());
		if (maToaNha == null || !phamVi.maToaNha().contains(maToaNha)) {
			throw ThongBaoPhiLoi.khongThay();
		}
		List<ThongBaoPhiChiTiet.DongChiTiet> dong = this.query.dongChiTiet(ma)
			.stream()
			.map(d -> new ThongBaoPhiChiTiet.DongChiTiet(d.thuTu(), KhoanBieuPhi.valueOf(d.khoanPhi()), d.bac(),
					d.tenKhoanMuc(), d.soLuong(), KhoanBieuPhi.valueOf(d.khoanPhi()).donViTinh(), d.donGia(),
					d.thanhTien(), d.ghiChu()))
			.toList();
		List<ThongBaoPhiQuery.DoanDong> doanDong = this.query.doan(ma);
		Map<String, String> loai = this.dongHo
			.loaiDongHoTheoMa(doanDong.stream().map(ThongBaoPhiQuery.DoanDong::maDongHo).distinct().toList());
		List<ThongBaoPhiChiTiet.DoanDaTinh> doan = doanDong.stream()
			.map(d -> new ThongBaoPhiChiTiet.DoanDaTinh(d.maDongHo(), loai.get(d.maDongHo()), d.nguon(), d.maBanGhi(),
					d.luong()))
			.sorted(THU_TU_DOAN)
			.toList();
		String hoTen = this.dinhDanh.hoTenKeToanTheoMa(List.of(tbp.maKeToan())).get(tbp.maKeToan());
		return new ThongBaoPhiChiTiet(tbp.maThongBaoPhi(), tbp.maCanHo(), maToaNha, tbp.kyTinhPhi(), tbp.tong(),
				tbp.han(), tbp.trangThaiPhatHanh(), tbp.trangThaiThanhToan(), tbp.coGhiChu(), tbp.tinhLuc(), hoTen,
				dong, doan);
	}

	private static ThongBaoPhiTomTat tomTat(ThongBaoPhiQuery.Dong d, String maToaNha) {
		return new ThongBaoPhiTomTat(d.maThongBaoPhi(), d.maCanHo(), maToaNha, d.kyTinhPhi(), d.tong(), d.han(),
				d.trangThaiPhatHanh(), d.trangThaiThanhToan(), d.coGhiChu(), d.tinhLuc());
	}

}
