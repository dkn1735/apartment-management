package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;
import vn.edu.hust.chungcu.chiso.dto.SoDongTheoTinhTrang;
import vn.edu.hust.chungcu.chiso.dto.TomTatKy;
import vn.edu.hust.chungcu.chiso.dto.TomTatLoai;

/** Tóm tắt kỳ, gom từ đúng các dòng của danh sách (spec 0020, AC-6). */
@Service
public class TomTatKyService {

	private final TongHopKyService tongHop;

	private final Clock clock;

	TomTatKyService(TongHopKyService tongHop, Clock clock) {
		this.tongHop = tongHop;
		this.clock = clock;
	}

	/** Tham số (400), rồi phạm vi (404). */
	@Transactional(readOnly = true)
	public TomTatKy tomTat(PhamViTruyCap phamVi, String kyGhiChiSo, String maToaNha) {
		YearMonth kyHienTai = YearMonth.from(LocalDate.now(this.clock));
		ThamSoTongHop thamSo = ThamSoTongHop.tomTat(kyGhiChiSo, maToaNha, kyHienTai);
		List<DongTongHop> dong = this.tongHop.theoKy(thamSo.ky(), ToaTongHop.cua(phamVi, thamSo.maToaNha()));
		List<TomTatLoai> theoLoai = GiaTriDongHo.LOAI.stream()
			.map(loai -> theoLoai(loai, dong.stream().filter(d -> loai.equals(d.loaiDongHo())).toList()))
			.toList();
		return new TomTatKy(thamSo.ky().toString(), kyHienTai.toString(), thamSo.ky().equals(kyHienTai), theoLoai);
	}

	private static TomTatLoai theoLoai(String loai, List<DongTongHop> dong) {
		List<DongTongHop> duSo = dong.stream().filter(d -> GiaTriTongHop.DU_SO.equals(d.tinhTrang())).toList();
		SoDongTheoTinhTrang soDong = new SoDongTheoTinhTrang(dem(dong, GiaTriTongHop.CHUA_GHI),
				dem(dong, GiaTriTongHop.CHO_XAC_MINH), dem(dong, GiaTriTongHop.KHONG_GHI_DUOC), duSo.size());
		return new TomTatLoai(loai, tong(dong), tong(duSo), dong.size(), soDong,
				dong.stream().filter(DongTongHop::coTheTinhLai).count());
	}

	private static BigDecimal tong(List<DongTongHop> dong) {
		return dong.stream().map(DongTongHop::luongTieuThu).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	private static long dem(List<DongTongHop> dong, String tinhTrang) {
		return dong.stream().filter(d -> tinhTrang.equals(d.tinhTrang())).count();
	}

}
