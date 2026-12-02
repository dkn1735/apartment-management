package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.thongbaophi.dto.KiemTraPhatHanhResponse;
import vn.edu.hust.chungcu.thongbaophi.repository.PhatHanhQuery;
import vn.edu.hust.chungcu.thongbaophi.repository.ThuBaoPhiRepository;

/**
 * Số liệu trước khi phát hành và tiến độ gửi của lô (spec 0026, AC-10). Chỉ đọc, không
 * giữ khóa; dùng đúng phép chọn lô, lấy người nhận và lớp chọn gửi lại của các thao tác
 * ghi.
 */
@Service
public class KiemTraPhatHanhService {

	private final CuTruDinhDanhService dinhDanh;

	private final CanHoCuTruService canHo;

	private final PhatHanhQuery query;

	private final ThuBaoPhiRepository thu;

	private final NguoiNhanThongBao nguoiNhan;

	private final ChonGuiLai chonGuiLai;

	private final Clock clock;

	KiemTraPhatHanhService(CuTruDinhDanhService dinhDanh, CanHoCuTruService canHo, PhatHanhQuery query,
			ThuBaoPhiRepository thu, NguoiNhanThongBao nguoiNhan, ChonGuiLai chonGuiLai, Clock clock) {
		this.dinhDanh = dinhDanh;
		this.canHo = canHo;
		this.query = query;
		this.thu = thu;
		this.nguoiNhan = nguoiNhan;
		this.chonGuiLai = chonGuiLai;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public KiemTraPhatHanhResponse kiemTra(PhamViTruyCap phamVi, String kyRaw, String toaRaw) {
		this.dinhDanh.maKeToanCua(phamVi.maNguoiDung()).orElseThrow(ThongBaoPhiLoi::khongCoQuyen);
		NhapLieuPhatHanh.Lo lo = NhapLieuPhatHanh.lo(kyRaw, toaRaw);
		ThoiDiem t = ThoiDiem.cua(this.clock);
		String ky = lo.ky().toString();
		String[] canLo = this.canHo.maCanHoThuocBoLoc(phamVi.maToaNha(), lo.maToaNha(), null).toArray(String[]::new);
		if (canLo.length == 0) {
			return new KiemTraPhatHanhResponse(ky, lo.maToaNha(), 0, BigDecimal.ZERO, 0, 0, null, 0, 0, 0, 0, 0, 0, 0,
					new KiemTraPhatHanhResponse.TienDoGuiThu(0, 0, 0, 0));
		}
		PhatHanhQuery.TomTatBanNhap banNhap = this.query.tomTatBanNhap(ky, canLo, t.homNay());
		List<String> canBanNhap = this.query.canCuaBanNhap(ky, canLo);
		Map<String, List<String>> nhan = this.nguoiNhan.cua(canBanNhap, t.homNay());
		int soNguoiNhan = nhan.values().stream().mapToInt(List::size).sum();
		PhatHanhQuery.DemTrangThai dem = this.query.demTrangThai(ky, canLo);
		ChonGuiLai.LuaChon guiLai = this.chonGuiLai.chon(ky, List.of(canLo), t.homNay());
		ThuBaoPhiRepository.TienDo tienDo = this.thu.tienDo(ky, canLo);
		return new KiemTraPhatHanhResponse(ky, lo.maToaNha(), banNhap.soBanNhap(), banNhap.tong(), banNhap.soCoGhiChu(),
				banNhap.soHanDaQua(), banNhap.hanSomNhat(), canBanNhap.size() - nhan.size(), soNguoiNhan,
				dem.soDaPhatHanh(), dem.soGuiThatBai(), guiLai.soKhongNguoiNhan(), guiLai.guiDuoc().size(),
				dem.soDangGui(), new KiemTraPhatHanhResponse.TienDoGuiThu(tienDo.soChoGui(), tienDo.soDaGui(),
						tienDo.soThatBai(), tienDo.soBoQua()));
	}

}
