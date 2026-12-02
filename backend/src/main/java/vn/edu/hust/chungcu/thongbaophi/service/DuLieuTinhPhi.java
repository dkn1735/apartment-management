package vn.edu.hust.chungcu.thongbaophi.service;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.bieuphi.service.BieuPhiApDungService;
import vn.edu.hust.chungcu.canho.dto.CanHoTinhPhi;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.chiso.service.TongHopKyService;
import vn.edu.hust.chungcu.phuongtien.service.XeTinhPhiService;
import vn.edu.hust.chungcu.thongbaophi.repository.ThongBaoPhiQuery;

/**
 * Gom dữ liệu nguồn của một kỳ từ các phân hệ khác bằng một số câu SQL cố định (spec
 * 0024, AC-13, Value sourcing). Dùng chung cho kiểm tra và chạy thật.
 */
@Component
class DuLieuTinhPhi {

	/** Dữ liệu nguồn kèm các thông báo kỳ đang có của tập căn phạm vi. */
	record DuLieu(NguonTinhPhi nguon, List<ThongBaoPhiQuery.TheoKy> thongBaoDangCo) {
	}

	private final CanHoCuTruService canHo;

	private final TongHopKyService tongHop;

	private final BieuPhiApDungService bieuPhi;

	private final XeTinhPhiService xe;

	private final ThongBaoPhiQuery query;

	DuLieuTinhPhi(CanHoCuTruService canHo, TongHopKyService tongHop, BieuPhiApDungService bieuPhi, XeTinhPhiService xe,
			ThongBaoPhiQuery query) {
		this.canHo = canHo;
		this.tongHop = tongHop;
		this.bieuPhi = bieuPhi;
		this.xe = xe;
		this.query = query;
	}

	DuLieu thu(YearMonth ky, List<String> maToaNha) {
		List<CanHoTinhPhi> canHoPhamVi = this.canHo.canHoTinhPhi(maToaNha);
		String[] maCanHo = canHoPhamVi.stream().map(CanHoTinhPhi::maCanHo).toArray(String[]::new);
		List<ThongBaoPhiQuery.TheoKy> dangCo = (maCanHo.length == 0) ? List.of()
				: this.query.theoKy(ky.toString(), maCanHo);
		Set<String> daPhatHanh = dangCo.stream()
			.filter(t -> !GiaTriTinhPhi.BAN_NHAP.equals(t.trangThaiPhatHanh()))
			.map(ThongBaoPhiQuery.TheoKy::maCanHo)
			.collect(Collectors.toSet());
		List<String> canXe = canHoPhamVi.stream()
			.filter(c -> !GiaTriTinhPhi.TRONG.equals(c.trangThaiSuDung()) && !daPhatHanh.contains(c.maCanHo()))
			.map(CanHoTinhPhi::maCanHo)
			.toList();
		Map<String, Map<String, Integer>> xeTheoCan = this.xe.theoKy(ky, canXe);
		NguonTinhPhi nguon = new NguonTinhPhi(ky, canHoPhamVi, daPhatHanh, this.tongHop.theoKy(ky, maToaNha),
				this.bieuPhi.choThang(ky), xeTheoCan);
		return new DuLieu(nguon, dangCo);
	}

}
