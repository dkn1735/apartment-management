package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.cutru.service.CuTruService;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;
import vn.edu.hust.chungcu.thanhtoan.dto.PhieuThu;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Lập phiếu thu tiền mặt nhiều dòng (spec 0027, AC-1 tới AC-5). Thứ tự: kiểm đầu vào,
 * 403, rồi trong transaction: advisory lock theo khóa yêu cầu, tra phiếu cũ, đọc không
 * khóa và kiểm (404, 422), khóa các thông báo, kiểm có thể thu, sinh số phiếu, chèn.
 */
@Service
public class LapPhieuService {

	/** Kết quả lập phiếu; {@code taoMoi} false khi là gửi lại cùng khóa. */
	public record KetQua(PhieuThu phieu, boolean taoMoi) {
	}

	private final CuTruDinhDanhService dinhDanh;

	private final CanHoCuTruService canHo;

	private final CuTruService cuTru;

	private final CongNoThongBaoPhiService congNo;

	private final GiaoDichGhi ghi;

	private final PhieuThuService phieuThu;

	private final NhatKyService nhatKy;

	private final JsonMapper json;

	private final Clock clock;

	private final TransactionTemplate giaoDich;

	LapPhieuService(CuTruDinhDanhService dinhDanh, CanHoCuTruService canHo, CuTruService cuTru,
			CongNoThongBaoPhiService congNo, GiaoDichGhi ghi, PhieuThuService phieuThu, NhatKyService nhatKy,
			JsonMapper json, Clock clock, PlatformTransactionManager transactionManager) {
		this.dinhDanh = dinhDanh;
		this.canHo = canHo;
		this.cuTru = cuTru;
		this.congNo = congNo;
		this.ghi = ghi;
		this.phieuThu = phieuThu;
		this.nhatKy = nhatKy;
		this.json = json;
		this.clock = clock;
		this.giaoDich = new TransactionTemplate(transactionManager);
	}

	public KetQua lap(PhamViTruyCap phamVi, byte[] body) {
		NhapLieuThanhToan.LapPhieu nhap = NhapLieuThanhToan.lapPhieu(this.json, body);
		String maKeToan = this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThanhToanLoi::khongCoQuyen);
		try {
			return this.giaoDich.execute(status -> trongGiaoDich(phamVi, maKeToan, nhap));
		}
		catch (DataIntegrityViolationException ex) {
			throw ThanhToanLoi.dich(ex);
		}
	}

	private KetQua trongGiaoDich(PhamViTruyCap phamVi, String maKeToan, NhapLieuThanhToan.LapPhieu nhap) {
		this.ghi.khoaYeuCau(nhap.khoaYeuCau());
		List<GiaoDichGhi.DongCuaKhoa> cu = this.ghi.theoKhoaYeuCau(nhap.khoaYeuCau());
		if (!cu.isEmpty()) {
			return new KetQua(guiLai(cu, nhap), false);
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		List<String> ma = nhap.dong().stream().map(NhapLieuThanhToan.Dong::maThongBaoPhi).toList();
		kiemSoBo(nhap, ma, t);
		Map<String, CongNo> khoa = this.congNo.khoaDeThu(ma)
			.stream()
			.collect(Collectors.toMap(CongNo::maThongBaoPhi, c -> c));
		Map<String, BigDecimal> cho = this.ghi.tongDangCho(ma.toArray(String[]::new), t.bayGio());
		List<FieldError> vuot = new ArrayList<>();
		for (int i = 0; i < nhap.dong().size(); i++) {
			NhapLieuThanhToan.Dong d = nhap.dong().get(i);
			CongNo c = khoa.get(d.maThongBaoPhi());
			if (c == null || !c.thuDuoc()) {
				throw ThanhToanLoi.chuaPhatHanh();
			}
			BigDecimal coThe = c.duNoConLai().subtract(cho.getOrDefault(d.maThongBaoPhi(), BigDecimal.ZERO));
			if (d.soTien().compareTo(coThe) > 0) {
				vuot.add(new FieldError("dong[" + i + "].soTien", ThanhToanLoi.soCoTheThu(coThe.max(BigDecimal.ZERO))));
			}
		}
		if (!vuot.isEmpty()) {
			throw ThanhToanLoi.vuotDuNo(vuot);
		}
		String soPhieu = this.ghi.soPhieuMoi();
		this.ghi.chen(soPhieu, nhap.maCuDan(), maKeToan, nhap.khoaYeuCau(), t.bayGio(),
				nhap.dong().stream().map(d -> new GiaoDichGhi.DongMoi(d.maThongBaoPhi(), d.soTien())).toList());
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.THANHTOAN_THU_TIEN_MAT, phamVi.maNguoiDung(),
				DoiTuongTacDong.phieuThu(soPhieu),
				new ChiTietNhatKyThanhToan.ThuTienMat(soPhieu, nhap.maCanHo(), nhap.maCuDan(),
						nhap.dong()
							.stream()
							.map(d -> new ChiTietNhatKyThanhToan.DongNhatKy(null, d.maThongBaoPhi(),
									d.soTien().longValueExact()))
							.toList())));
		return new KetQua(this.phieuThu.doc(soPhieu), true);
	}

	/** Đọc không khóa: 404, rồi 422 theo thứ tự dòng, rồi người nộp. */
	private void kiemSoBo(NhapLieuThanhToan.LapPhieu nhap, List<String> ma, ThoiDiem t) {
		if (this.canHo.maToaNhaCua(nhap.maCanHo()).isEmpty()) {
			throw ThanhToanLoi.khongThay();
		}
		Map<String, CongNo> doc = this.congNo.doc(ma, t.homNay())
			.stream()
			.collect(Collectors.toMap(CongNo::maThongBaoPhi, c -> c));
		if (doc.size() < ma.size()) {
			throw ThanhToanLoi.khongThay();
		}
		for (String m : ma) {
			CongNo c = doc.get(m);
			if (!c.maCanHo().equals(nhap.maCanHo())) {
				throw ThanhToanLoi.khacCanHo();
			}
			if (!c.thuDuoc()) {
				throw ThanhToanLoi.chuaPhatHanh();
			}
		}
		if (!this.cuTru.maCuDanDangCuTru(nhap.maCanHo(), t.homNay()).contains(nhap.maCuDan())) {
			throw ThanhToanLoi.nguoiNopKhongOCan();
		}
	}

	/** Cùng căn, người nộp và tập (thông báo, số tiền) thì trả phiếu cũ; khác thì 409. */
	private PhieuThu guiLai(List<GiaoDichGhi.DongCuaKhoa> cu, NhapLieuThanhToan.LapPhieu nhap) {
		GiaoDichGhi.DongCuaKhoa dau = cu.get(0);
		Set<String> cuTap = cu.stream()
			.map(d -> d.maThongBaoPhi() + ":" + d.soTien().toBigInteger())
			.collect(Collectors.toSet());
		Map<String, String> moi = new HashMap<>();
		nhap.dong().forEach(d -> moi.put(d.maThongBaoPhi(), d.maThongBaoPhi() + ":" + d.soTien().toBigInteger()));
		boolean giong = dau.maCanHo().equals(nhap.maCanHo()) && dau.maCuDan().equals(nhap.maCuDan())
				&& cuTap.equals(Set.copyOf(moi.values())) && cu.size() == nhap.dong().size();
		if (!giong) {
			throw ThanhToanLoi.khoaTrung();
		}
		return this.phieuThu.doc(dau.soPhieu());
	}

}
