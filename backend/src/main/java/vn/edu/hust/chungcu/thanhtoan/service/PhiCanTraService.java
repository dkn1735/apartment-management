package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.thanhtoan.dto.PhiCanTra;
import vn.edu.hust.chungcu.thanhtoan.dto.ThongBaoCanTra;
import vn.edu.hust.chungcu.thanhtoan.dto.YeuCauDangMo;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.YeuCauCongGhi;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;
import vn.edu.hust.chungcu.thongbaophi.service.CongNoThongBaoPhiService;

/**
 * Các kỳ còn nợ cư dân có thể trả trực tuyến (spec 0028, AC-1). Không phân trang: số kỳ
 * còn nợ của các căn đang ở nhỏ và có chặn tự nhiên.
 */
@Service
public class PhiCanTraService {

	private final CongNoThongBaoPhiService congNo;

	private final GiaoDichGhi ghi;

	private final YeuCauCongGhi yeuCau;

	private final Clock clock;

	PhiCanTraService(CongNoThongBaoPhiService congNo, GiaoDichGhi ghi, YeuCauCongGhi yeuCau, Clock clock) {
		this.congNo = congNo;
		this.ghi = ghi;
		this.yeuCau = yeuCau;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PhiCanTra cua(PhamViTruyCap phamVi) {
		if (phamVi.maCanHo().isEmpty()) {
			return new PhiCanTra(BigDecimal.ZERO, List.of());
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		List<CongNo> con = new ArrayList<>();
		phamVi.maCanHo().forEach(can -> con.addAll(this.congNo.conNoCuaCan(can, t.homNay())));
		con.sort(Comparator.comparing(CongNo::kyTinhPhi).thenComparing(CongNo::maCanHo));
		String[] ma = con.stream().map(CongNo::maThongBaoPhi).toArray(String[]::new);
		Map<String, BigDecimal> cho = this.ghi.tongGiaoDichCho(ma);
		Map<String, YeuCauCongGhi.DongYeuCau> mo = this.yeuCau.dangMoTheo(ma, t.bayGio());
		BigDecimal tong = BigDecimal.ZERO;
		List<ThongBaoCanTra> thongBao = new ArrayList<>();
		for (CongNo c : con) {
			BigDecimal soCho = cho.getOrDefault(c.maThongBaoPhi(), BigDecimal.ZERO);
			YeuCauCongGhi.DongYeuCau yc = mo.get(c.maThongBaoPhi());
			YeuCauDangMo dangMo = (yc == null) ? null
					: new YeuCauDangMo(yc.maYeuCau(), TienNguyen.dong(yc.soTien()), yc.hetHanLuc(), yc.urlThanhToan());
			thongBao.add(new ThongBaoCanTra(c.maThongBaoPhi(), c.maCanHo(), c.kyTinhPhi(), c.hanThanhToan(),
					TienNguyen.dong(c.tongTienPhaiThu()), TienNguyen.dong(c.soTienDaThu()),
					TienNguyen.dong(c.duNoConLai()), TienNguyen.dong(soCho),
					TienNguyen.dong(c.duNoConLai().subtract(soCho).max(BigDecimal.ZERO)), c.trangThaiHienThi(),
					dangMo));
			tong = tong.add(c.duNoConLai());
		}
		return new PhiCanTra(TienNguyen.dong(tong), thongBao);
	}

}
