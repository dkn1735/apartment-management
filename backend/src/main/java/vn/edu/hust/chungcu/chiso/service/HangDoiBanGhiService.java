package vn.edu.hust.chungcu.chiso.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;
import vn.edu.hust.chungcu.chiso.dto.BanGhiChiSoResponse;
import vn.edu.hust.chungcu.chiso.dto.BanGhiHangDoiResponse;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;
import vn.edu.hust.chungcu.chiso.repository.BanGhiHangDoiBoLoc;
import vn.edu.hust.chungcu.chiso.repository.BanGhiHangDoiQuery;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;
import vn.edu.hust.chungcu.common.api.PageResponse;

/** Hàng đợi của BQL: bản ghi chờ xác minh và đồng hồ lỗi (spec 0019, AC-5). */
@Service
public class HangDoiBanGhiService {

	private final NguoiGhiChiSo nguoiGhi;

	private final BanGhiHangDoiQuery query;

	private final DongHoQuery dongHoQuery;

	private final CanHoCuTruService canHo;

	private final ViTriLapService viTriLap;

	private final HienThiBanGhi hienThiBanGhi;

	private final HienThiDongHo hienThiDongHo;

	private final Clock clock;

	HangDoiBanGhiService(NguoiGhiChiSo nguoiGhi, BanGhiHangDoiQuery query, DongHoQuery dongHoQuery,
			CanHoCuTruService canHo, ViTriLapService viTriLap, HienThiBanGhi hienThiBanGhi, HienThiDongHo hienThiDongHo,
			Clock clock) {
		this.nguoiGhi = nguoiGhi;
		this.query = query;
		this.dongHoQuery = dongHoQuery;
		this.canHo = canHo;
		this.viTriLap = viTriLap;
		this.hienThiBanGhi = hienThiBanGhi;
		this.hienThiDongHo = hienThiDongHo;
		this.clock = clock;
	}

	/** Người gọi (403), tham số (400), rồi phạm vi (404). */
	@Transactional(readOnly = true)
	public PageResponse<BanGhiHangDoiResponse> danhSach(PhamViTruyCap phamVi, BoLocHangDoiYeuCau yeuCau) {
		this.nguoiGhi.yeuCauBql(phamVi);
		ThamSoHangDoi thamSo = ThamSoHangDoi.tu(yeuCau);
		List<String> toa = phamVi.maToaNha();
		if (thamSo.maToaNha() != null) {
			phamVi.yeuCauToaNha(thamSo.maToaNha());
			toa = List.of(thamSo.maToaNha());
		}
		Collection<String> maCanHo = this.canHo.maCanHoThuocBoLoc(toa, null, null);
		Map<String, KhuVucViTri> khuVuc = this.viTriLap.khuVucThuocToa(toa)
			.stream()
			.collect(Collectors.toMap(KhuVucViTri::maKhuVuc, Function.identity()));
		if (maCanHo.isEmpty() && khuVuc.isEmpty()) {
			return PageResponse.of(List.of(), thamSo.trang(), 0);
		}
		BanGhiHangDoiBoLoc loc = new BanGhiHangDoiBoLoc(maCanHo, khuVuc.keySet(), thamSo.loaiDongHo(),
				thamSo.trangThaiGhi(), thamSo.kyGhiChiSo(), thamSo.conLoi(), thamSo.q());
		long tong = this.query.dem(loc);
		List<BanGhiChiSoDong> dong = (thamSo.trang().offset() < tong) ? this.query.danhSach(loc, thamSo.trang())
				: List.of();
		return PageResponse.of(ghep(dong, khuVuc), thamSo.trang(), tong);
	}

	/** Đọc tên và đồng hồ theo lô, giữ thứ tự bản ghi. */
	private List<BanGhiHangDoiResponse> ghep(List<BanGhiChiSoDong> dong, Map<String, KhuVucViTri> khuVuc) {
		String ky = YearMonth.from(LocalDate.now(this.clock)).toString();
		List<String> maDongHo = dong.stream().map(BanGhiChiSoDong::maDongHo).distinct().toList();
		Map<String, DongHoResponse> dongHo = this.hienThiDongHo
			.dung(this.dongHoQuery.theoMa(maDongHo, ky), khuVuc, ky, GocNhinDongHo.NHAN_VIEN)
			.stream()
			.collect(Collectors.toMap(DongHoResponse::maDongHo, Function.identity()));
		List<BanGhiChiSoResponse> banGhi = this.hienThiBanGhi.dung(dong);
		return IntStream.range(0, dong.size())
			.mapToObj(i -> new BanGhiHangDoiResponse(banGhi.get(i), dongHo.get(dong.get(i).maDongHo())))
			.toList();
	}

}
