package vn.edu.hust.chungcu.chiso.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.canho.dto.KhuVucViTri;
import vn.edu.hust.chungcu.canho.service.CanHoCuTruService;
import vn.edu.hust.chungcu.canho.service.ViTriLapService;
import vn.edu.hust.chungcu.chiso.dto.DongHoCanHoResponse;
import vn.edu.hust.chungcu.chiso.dto.DongHoResponse;
import vn.edu.hust.chungcu.chiso.repository.DongHoBoLoc;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;
import vn.edu.hust.chungcu.common.api.PageResponse;

/** Danh sách đồng hồ theo phạm vi và theo căn hộ (spec 0017, AC-2 đến AC-6). */
@Service
public class TraCuuDongHoService {

	static final int DA_NGUNG_TOI_DA = 50;

	private final DongHoQuery query;

	private final CanHoCuTruService canHo;

	private final ViTriLapService viTriLap;

	private final HienThiDongHo hienThi;

	private final Clock clock;

	TraCuuDongHoService(DongHoQuery query, CanHoCuTruService canHo, ViTriLapService viTriLap, HienThiDongHo hienThi,
			Clock clock) {
		this.query = query;
		this.canHo = canHo;
		this.viTriLap = viTriLap;
		this.hienThi = hienThi;
		this.clock = clock;
	}

	/**
	 * Loại đồng hồ theo lô mã, cho tính năng xem thông báo phí (spec 0024, AC-16). Mã
	 * không tồn tại vắng khỏi map; tập rỗng thì không truy vấn.
	 */
	@Transactional(readOnly = true)
	public Map<String, String> loaiDongHoTheoMa(Collection<String> maDongHo) {
		return maDongHo.isEmpty() ? Map.of() : this.query.loaiTheoMa(maDongHo.toArray(String[]::new));
	}

	/** Tham số sai (400) trước phạm vi (404). */
	@Transactional(readOnly = true)
	public PageResponse<DongHoResponse> danhSach(PhamViTruyCap phamVi, BoLocYeuCau yeuCau) {
		ThamSoDanhSach thamSo = ThamSoDanhSach.tu(yeuCau);
		List<String> toa = phamVi.maToaNha();
		if (thamSo.maToaNha() != null) {
			phamVi.yeuCauToaNha(thamSo.maToaNha());
			toa = List.of(thamSo.maToaNha());
		}
		Collection<String> maCanHo = ThamSoDanhSach.KHU_VUC.equals(thamSo.noiLap()) ? List.of()
				: this.canHo.maCanHoThuocBoLoc(toa, null, null);
		Map<String, KhuVucViTri> khuVuc = ThamSoDanhSach.CAN_HO.equals(thamSo.noiLap()) ? Map.of()
				: this.viTriLap.khuVucThuocToa(toa)
					.stream()
					.collect(Collectors.toMap(KhuVucViTri::maKhuVuc, Function.identity()));
		if (maCanHo.isEmpty() && khuVuc.isEmpty()) {
			return PageResponse.of(List.of(), thamSo.trang(), 0);
		}
		DongHoBoLoc loc = new DongHoBoLoc(maCanHo, khuVuc.keySet(), thamSo.loaiDongHo(), thamSo.trangThaiDongHo(),
				thamSo.trangThaiGhi(), thamSo.q());
		String ky = kyHienTai();
		long tong = this.query.dem(loc, ky);
		List<DongHoDong> dong = (thamSo.trang().offset() < tong) ? this.query.danhSach(loc, ky, thamSo.trang())
				: List.of();
		return PageResponse.of(this.hienThi.dung(dong, khuVuc, ky, GocNhinDongHo.NHAN_VIEN), thamSo.trang(), tong);
	}

	/** Cư dân chỉ nhận đồng hồ đang dùng (AC-6). */
	@Transactional(readOnly = true)
	public DongHoCanHoResponse cuaCanHo(String apartmentId, PhamViTruyCap phamVi) {
		String ma = NhapLieuDongHo.maTrenDuongDan(apartmentId);
		String maToaNha = this.canHo.maToaNhaCua(ma).orElseThrow(DongHoLoi::khongThay);
		GocNhinDongHo gocNhin = GocNhinDongHo.cua(phamVi, maToaNha, ma).orElseThrow(DongHoLoi::khongThay);
		String ky = kyHienTai();
		List<DongHoDong> daNgung = (gocNhin == GocNhinDongHo.NHAN_VIEN)
				? this.query.daNgungCuaCan(ma, ky, DA_NGUNG_TOI_DA) : List.of();
		return new DongHoCanHoResponse(this.hienThi.dung(this.query.dangDungCuaCan(ma, ky), Map.of(), ky, gocNhin),
				this.hienThi.dung(daNgung, Map.of(), ky, gocNhin));
	}

	private String kyHienTai() {
		return YearMonth.from(LocalDate.now(this.clock)).toString();
	}

}
