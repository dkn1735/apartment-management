package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;
import vn.edu.hust.chungcu.chiso.service.TraCuuDongHoService;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.thongbaophi.dto.BoLocThongBaoPhi;
import vn.edu.hust.chungcu.thongbaophi.dto.ThongBaoPhiChiTiet;
import vn.edu.hust.chungcu.thongbaophi.dto.ThongBaoPhiTomTat;
import vn.edu.hust.chungcu.thongbaophi.dto.TongHopThongBaoPhi;
import vn.edu.hust.chungcu.thongbaophi.repository.ThongBaoPhiQuery;

/**
 * Tra cứu danh sách, số tổng và chi tiết thông báo phí cho kế toán, BQT và cư dân (spec
 * 0024, AC-15, AC-16; spec 0025). Ngoài phạm vi trả 404 như không tồn tại. Nợ đọng suy ra
 * lúc đọc từ ngày hôm nay của {@link Clock}, không lưu.
 */
@Service
public class TraCuuThongBaoPhiService {

	private static final Pattern MA = Pattern.compile("^TBP[0-9]{8}$");

	private static final Comparator<ThongBaoPhiChiTiet.DoanDaTinh> THU_TU_DOAN = Comparator
		.comparing((ThongBaoPhiChiTiet.DoanDaTinh d) -> !"Điện".equals(d.loaiDongHo()))
		.thenComparing(ThongBaoPhiChiTiet.DoanDaTinh::maDongHo)
		.thenComparing(ThongBaoPhiChiTiet.DoanDaTinh::nguon);

	private static final TongHopThongBaoPhi KHONG = new TongHopThongBaoPhi(0, BigDecimal.ZERO, BigDecimal.ZERO,
			BigDecimal.ZERO);

	private final ThongBaoPhiQuery query;

	private final GocNhinThongBaoPhi gocNhin;

	private final ViTriLapService viTriLap;

	private final CuTruDinhDanhService dinhDanh;

	private final TraCuuDongHoService dongHo;

	private final LichSuNopThongBaoPhi lichSuNop;

	private final LichSuGuiThu guiThu;

	private final Clock clock;

	TraCuuThongBaoPhiService(ThongBaoPhiQuery query, GocNhinThongBaoPhi gocNhin, ViTriLapService viTriLap,
			CuTruDinhDanhService dinhDanh, TraCuuDongHoService dongHo, LichSuNopThongBaoPhi lichSuNop,
			LichSuGuiThu guiThu, Clock clock) {
		this.query = query;
		this.gocNhin = gocNhin;
		this.viTriLap = viTriLap;
		this.dinhDanh = dinhDanh;
		this.dongHo = dongHo;
		this.lichSuNop = lichSuNop;
		this.guiThu = guiThu;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResponse<ThongBaoPhiTomTat> danhSach(PhamViTruyCap phamVi, BoLocThongBaoPhi tho, String page,
			String size, String sort) {
		List<FieldError> loi = new ArrayList<>();
		TrangYeuCau trang = NhapLieuTraCuu.trang(page, size, sort, loi);
		NhapLieuTraCuu.BoLoc boLoc = NhapLieuTraCuu.boLoc(tho, loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		GocNhinThongBaoPhi.TapXem tap = this.gocNhin.tap(phamVi, boLoc.cuaToi(), boLoc.maToaNha());
		if (tap.maCanHo().isEmpty()) {
			return PageResponse.of(List.of(), trang, 0);
		}
		ThongBaoPhiQuery.DieuKien dieuKien = dieuKien(tap, boLoc);
		long tong = this.query.tong(dieuKien).soThongBao();
		List<ThongBaoPhiQuery.Dong> dong = this.query.danhSach(dieuKien, trang);
		Map<String, String> toa = this.viTriLap
			.toaNhaCuaCanHo(dong.stream().map(ThongBaoPhiQuery.Dong::maCanHo).toList());
		return PageResponse.of(dong.stream().map(d -> tomTat(d, toa.get(d.maCanHo()))).toList(), trang, tong);
	}

	@Transactional(readOnly = true)
	public TongHopThongBaoPhi tongHop(PhamViTruyCap phamVi, BoLocThongBaoPhi tho) {
		List<FieldError> loi = new ArrayList<>();
		NhapLieuTraCuu.BoLoc boLoc = NhapLieuTraCuu.boLoc(tho, loi);
		if (!loi.isEmpty()) {
			throw ThongBaoPhiLoi.duLieuKhongHopLe(loi);
		}
		GocNhinThongBaoPhi.TapXem tap = this.gocNhin.tap(phamVi, boLoc.cuaToi(), boLoc.maToaNha());
		if (tap.maCanHo().isEmpty()) {
			return KHONG;
		}
		ThongBaoPhiQuery.Tong tong = this.query.tong(dieuKien(tap, boLoc));
		return new TongHopThongBaoPhi(tong.soThongBao(), tong.phaiThu(), tong.daThu(), tong.duNo());
	}

	@Transactional(readOnly = true)
	public ThongBaoPhiChiTiet chiTiet(PhamViTruyCap phamVi, String maRaw, String cuaToiRaw) {
		boolean cuaToi = NhapLieuTraCuu.cuaToi(cuaToiRaw);
		String ma = Normalizer.normalize(maRaw, Normalizer.Form.NFC).strip().toUpperCase(Locale.ROOT);
		if (!MA.matcher(ma).matches()) {
			throw ThongBaoPhiLoi.khongThay();
		}
		ThongBaoPhiQuery.Dong tbp = this.query.cua(ma, LocalDate.now(this.clock))
			.orElseThrow(ThongBaoPhiLoi::khongThay);
		String maToaNha = this.viTriLap.toaNhaCuaCanHo(List.of(tbp.maCanHo())).get(tbp.maCanHo());
		if (!this.gocNhin.xemDuoc(phamVi, cuaToi, tbp.maCanHo(), maToaNha, tbp.trangThaiPhatHanh())) {
			throw ThongBaoPhiLoi.khongThay();
		}
		boolean cuDan = this.gocNhin.cuDan(phamVi, cuaToi);
		List<ThongBaoPhiQuery.DoanDong> doanDong = this.query.doan(ma);
		Map<String, String> loai = this.dongHo
			.loaiDongHoTheoMa(doanDong.stream().map(ThongBaoPhiQuery.DoanDong::maDongHo).distinct().toList());
		List<ThongBaoPhiChiTiet.DoanDaTinh> doan = doanDong.stream()
			.map(d -> new ThongBaoPhiChiTiet.DoanDaTinh(d.maDongHo(), loai.get(d.maDongHo()), d.nguon(),
					cuDan ? null : d.maBanGhi(), d.luong()))
			.sorted(THU_TU_DOAN)
			.toList();
		Map<String, String> hoTenKeToan = cuDan ? Map.of() : this.dinhDanh.hoTenKeToanTheoMa(
				Stream.of(tbp.maKeToan(), tbp.maKeToanPhatHanh()).filter(Objects::nonNull).distinct().toList());
		return new ThongBaoPhiChiTiet(tbp.maThongBaoPhi(), tbp.maCanHo(), maToaNha, tbp.kyTinhPhi(), tbp.tong(),
				tbp.daThu(), tbp.duNo(), tbp.ngayPhatHanh(), tbp.han(), tbp.trangThaiPhatHanh(),
				tbp.trangThaiThanhToan(), tbp.coGhiChu(), tbp.soNgayQuaHan(), tbp.tinhLuc(),
				hoTenKeToan.get(tbp.maKeToan()), dongChiTiet(ma), doan, this.lichSuNop.cua(ma, cuDan),
				tbp.phatHanhLuc(), (tbp.maKeToanPhatHanh() == null) ? null : hoTenKeToan.get(tbp.maKeToanPhatHanh()),
				cuDan ? List.of() : this.guiThu.cua(ma));
	}

	private List<ThongBaoPhiChiTiet.DongChiTiet> dongChiTiet(String ma) {
		return this.query.dongChiTiet(ma)
			.stream()
			.map(d -> new ThongBaoPhiChiTiet.DongChiTiet(d.thuTu(), KhoanBieuPhi.valueOf(d.khoanPhi()), d.bac(),
					d.tenKhoanMuc(), d.soLuong(), KhoanBieuPhi.valueOf(d.khoanPhi()).donViTinh(), d.donGia(),
					d.thanhTien(), d.ghiChu()))
			.toList();
	}

	private ThongBaoPhiQuery.DieuKien dieuKien(GocNhinThongBaoPhi.TapXem tap, NhapLieuTraCuu.BoLoc boLoc) {
		return new ThongBaoPhiQuery.DieuKien(tap.maCanHo().toArray(String[]::new), tap.cuDan(), boLoc.ky(), boLoc.q(),
				boLoc.trangThaiPhatHanh(), boLoc.trangThaiThanhToan(), LocalDate.now(this.clock));
	}

	private static ThongBaoPhiTomTat tomTat(ThongBaoPhiQuery.Dong d, String maToaNha) {
		return new ThongBaoPhiTomTat(d.maThongBaoPhi(), d.maCanHo(), maToaNha, d.kyTinhPhi(), d.tong(), d.daThu(),
				d.duNo(), d.han(), d.trangThaiPhatHanh(), d.trangThaiThanhToan(), d.coGhiChu(), d.tinhLuc(),
				d.soNgayQuaHan());
	}

}
