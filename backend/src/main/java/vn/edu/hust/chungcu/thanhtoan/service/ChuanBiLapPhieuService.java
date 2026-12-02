package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.cutru.service.CuTruService;
import vn.edu.hust.chungcu.thanhtoan.dto.ChuanBiLapPhieu;
import vn.edu.hust.chungcu.thanhtoan.dto.NguoiNop;
import vn.edu.hust.chungcu.thanhtoan.dto.ThongBaoCanThu;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/** Dữ liệu dựng form lập phiếu thu của một căn (spec 0027, AC-15). */
@Service
public class ChuanBiLapPhieuService {

	private final CanHoCuTruService canHo;

	private final CuTruService cuTru;

	private final CuTruDinhDanhService dinhDanh;

	private final CongNoThongBaoPhiService congNo;

	private final GiaoDichGhi ghi;

	private final Clock clock;

	ChuanBiLapPhieuService(CanHoCuTruService canHo, CuTruService cuTru, CuTruDinhDanhService dinhDanh,
			CongNoThongBaoPhiService congNo, GiaoDichGhi ghi, Clock clock) {
		this.canHo = canHo;
		this.cuTru = cuTru;
		this.dinhDanh = dinhDanh;
		this.congNo = congNo;
		this.ghi = ghi;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public ChuanBiLapPhieu chuanBi(String maCanHoTho) {
		String maCanHo = NhapLieuThanhToan.ma(maCanHoTho);
		if (maCanHo == null || this.canHo.maToaNhaCua(maCanHo).isEmpty()) {
			throw ThanhToanLoi.khongThay();
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		Map<String, ThongTinCuDan> cuDan = this.dinhDanh
			.chiTietCuDanTheoMa(this.cuTru.maCuDanDangCuTru(maCanHo, t.homNay()));
		List<NguoiNop> nguoiNop = this.cuTru.maCuDanDangCuTru(maCanHo, t.homNay())
			.stream()
			.map(ma -> new NguoiNop(ma, cuDan.containsKey(ma) ? cuDan.get(ma).hoTen() : null))
			.sorted(Comparator.comparing(NguoiNop::hoTen, Comparator.nullsLast(Comparator.naturalOrder()))
				.thenComparing(NguoiNop::maCuDan))
			.toList();
		List<CongNo> con = this.congNo.conNoCuaCan(maCanHo, t.homNay());
		Map<String, BigDecimal> cho = this.ghi
			.tongDangCho(con.stream().map(CongNo::maThongBaoPhi).toArray(String[]::new), t.bayGio());
		List<ThongBaoCanThu> thongBao = con.stream().map(c -> {
			BigDecimal dangCho = cho.getOrDefault(c.maThongBaoPhi(), BigDecimal.ZERO);
			return new ThongBaoCanThu(c.maThongBaoPhi(), c.kyTinhPhi(), c.hanThanhToan(),
					TienNguyen.dong(c.duNoConLai()), TienNguyen.dong(dangCho),
					TienNguyen.dong(c.duNoConLai().subtract(dangCho).max(BigDecimal.ZERO)), c.trangThaiHienThi());
		}).toList();
		return new ChuanBiLapPhieu(maCanHo, nguoiNop, thongBao);
	}

}
