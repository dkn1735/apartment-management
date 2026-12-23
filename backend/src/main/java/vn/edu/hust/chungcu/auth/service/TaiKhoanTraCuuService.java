package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.TaiKhoanChiTietResponse;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.TaiKhoanTomTat;
import vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.dto.VaiTroTaiKhoan;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery;
import vn.edu.hust.chungcu.auth.repository.ToaCuDanQuery;
import vn.edu.hust.chungcu.auth.repository.ToaPhuTrachQuery;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery.BoLocTaiKhoan;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery.DongTaiKhoan;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Danh sách và chi tiết tài khoản (spec 0008, AC-5, AC-6). Chỉ đọc; phạm vi theo
 * {@link TaiKhoanPhamViService}.
 */
@Service
public class TaiKhoanTraCuuService {

	public static final Set<String> TRUONG_SAP_XEP = Set.of("taoLuc");

	public static final String SAP_XEP_MAC_DINH = "taoLuc,desc";

	static final int Q_TOI_DA = 100;

	/**
	 * Cư dân rời tòa quá số ngày này bị ẩn mặc định (spec 0047). Đổi thì sửa cả hằng cùng
	 * tên ở {@code frontend/src/app/(app)/tai-khoan/lib/tai-khoan.ts}.
	 */
	static final int SO_NGAY_AN_CU_DAN_CU = 90;

	private static final Pattern MA_NGUOI_DUNG = Pattern.compile("^ND[0-9]{8}$");

	private static final Pattern CHI_SO = Pattern.compile("^[0-9]+$");

	private final TaiKhoanQuery query;

	private final TaiKhoanPhamViService phamVi;

	private final ToaCuDanQuery toaCuDan;

	private final ToaPhuTrachQuery toaPhuTrach;

	private final Clock clock;

	public TaiKhoanTraCuuService(TaiKhoanQuery query, TaiKhoanPhamViService phamVi, ToaCuDanQuery toaCuDan,
			ToaPhuTrachQuery toaPhuTrach, Clock clock) {
		this.query = query;
		this.toaCuDan = toaCuDan;
		this.toaPhuTrach = toaPhuTrach;
		this.phamVi = phamVi;
		this.clock = clock;
	}

	/**
	 * Một trang tài khoản trong phạm vi người quản lý. Tham số sai thì 400, một lỗi mỗi
	 * tham số theo thứ tự {@code page}, {@code size}, {@code sort}, {@code q},
	 * {@code vaiTro}, {@code trangThai}, {@code chuaCoHoSo}, {@code chuaPhanCongToa},
	 * {@code hienCuDanCu}. Người không phải Admin không thấy cư dân cũ trừ khi
	 * {@code hienCuDanCu} là {@code true} (spec 0047). Tối đa năm truy vấn: đếm, trang,
	 * tòa cư trú, vai trò, tòa phụ trách.
	 */
	@Transactional(readOnly = true)
	public PageResponse<TaiKhoanTomTat> danhSach(NguoiQuanLy nguoi, String page, String size, String sort, String q,
			String vaiTro, String trangThai, String maToaNha, String chuaCoHoSo, String maToaNhaPhuTrach,
			String chuaPhanCongToa, String hienCuDanCu) {
		List<FieldError> loi = new ArrayList<>();
		TrangYeuCau trang = TrangYeuCau.tu(page, size, sort, TRUONG_SAP_XEP, SAP_XEP_MAC_DINH, loi);
		String tuKhoa = (q != null) ? q.strip() : "";
		if (tuKhoa.length() > Q_TOI_DA) {
			loi.add(new FieldError("q", "Từ khóa tối đa 100 ký tự"));
		}
		VaiTro locVaiTro = null;
		if (vaiTro != null && !vaiTro.isEmpty()) {
			locVaiTro = TaiKhoanHopLe.docVaiTro(vaiTro);
			if (locVaiTro == null) {
				loi.add(new FieldError("vaiTro", "Vai trò không tồn tại"));
			}
		}
		String locTrangThai = (trangThai != null && !trangThai.isEmpty()) ? trangThai : null;
		if (locTrangThai != null && !TrangThaiTaiKhoan.TAT_CA.contains(locTrangThai)) {
			loi.add(new FieldError("trangThai", "Trạng thái không tồn tại"));
		}
		String locToa = (maToaNha != null && !maToaNha.strip().isEmpty()) ? maToaNha.strip() : null;
		boolean locChuaCoHoSo = docCo("chuaCoHoSo", chuaCoHoSo, loi);
		if (locChuaCoHoSo && locToa != null) {
			loi.add(new FieldError("chuaCoHoSo", "Không lọc cùng lúc theo tòa và theo chưa có hồ sơ"));
		}
		String locToaPhuTrach = (maToaNhaPhuTrach != null && !maToaNhaPhuTrach.strip().isEmpty())
				? maToaNhaPhuTrach.strip() : null;
		boolean locChuaPhanCong = docCo("chuaPhanCongToa", chuaPhanCongToa, loi);
		if (locChuaPhanCong && locToaPhuTrach != null) {
			loi.add(new FieldError("chuaPhanCongToa",
					"Không lọc cùng lúc theo tòa phụ trách và theo chưa được gán tòa"));
		}
		boolean hienCu = docCo("hienCuDanCu", hienCuDanCu, loi);
		if (!loi.isEmpty()) {
			throw TaiKhoanLoi.duLieuKhongHopLe(loi);
		}
		PhamViToaTaiKhoan phamViToa = this.phamVi.phamViToa(nguoi);
		if (locToa != null && !phamViToa.toanBo() && !phamViToa.maToaNha().contains(locToa)) {
			throw ApiException.notFound(PhamViTruyCap.KHONG_TIM_THAY);
		}
		String qSo = null;
		if (!tuKhoa.isEmpty()) {
			String chuanHoa = SoDienThoaiChuanHoa.boPhanCach(tuKhoa);
			qSo = CHI_SO.matcher(chuanHoa).matches() ? chuanHoa : null;
		}
		LocalDate mocCuDanCu = (nguoi.laAdmin() || hienCu) ? null
				: LocalDate.now(this.clock).minusDays(SO_NGAY_AN_CU_DAN_CU);
		BoLocTaiKhoan boLoc = new BoLocTaiKhoan(this.phamVi.chiCuDanThuan(nguoi), tuKhoa.isEmpty() ? null : tuKhoa, qSo,
				locVaiTro, locTrangThai, phamViToa, locToa, locChuaCoHoSo, locToaPhuTrach, locChuaPhanCong, mocCuDanCu);
		long tong = this.query.dem(boLoc);
		List<DongTaiKhoan> dong = (trang.offset() < tong) ? this.query.danhSach(boLoc, trang) : List.of();
		List<String> maTrang = dong.stream().map(DongTaiKhoan::maNguoiDung).toList();
		Map<String, List<ToaNhaTomTat>> toaTheoMa = this.toaCuDan.toaCua(maTrang);
		Map<String, List<VaiTroTaiKhoan>> vaiTroTheoMa = this.query.vaiTroCua(maTrang);
		Map<String, List<ToaNhaTomTat>> phuTrachTheoMa = this.toaPhuTrach.toaCua(maTrang);
		List<TaiKhoanTomTat> items = dong.stream()
			.map((d) -> tomTat(d, vaiTroTheoMa.get(d.maNguoiDung()).stream().map(VaiTroTaiKhoan::vaiTro).toList(),
					toaTheoMa.get(d.maNguoiDung()), phuTrachTheoMa.get(d.maNguoiDung())))
			.toList();
		return PageResponse.of(items, trang, tong);
	}

	/** Cờ lọc: vắng, rỗng hay {@code false} là tắt; khác {@code true} thì ghi lỗi. */
	private static boolean docCo(String ten, String giaTri, List<FieldError> loi) {
		if (giaTri == null || giaTri.isEmpty() || "false".equals(giaTri)) {
			return false;
		}
		if (!"true".equals(giaTri)) {
			loi.add(new FieldError(ten, "Giá trị lọc không hợp lệ"));
			return false;
		}
		return true;
	}

	/**
	 * Một dòng của danh sách; {@code chuaGanToa} cùng luật với
	 * {@link ToaPhuTrachQuery#chuaPhanCong()} (spec 0044, AC-4).
	 */
	private static TaiKhoanTomTat tomTat(DongTaiKhoan d, List<VaiTro> vaiTro, List<ToaNhaTomTat> toaNha,
			List<ToaNhaTomTat> toaNhaPhuTrach) {
		boolean chuaGanToa = vaiTro.stream().anyMatch(PhamViTinhToan.THEO_TOA::contains) && toaNhaPhuTrach.isEmpty();
		return new TaiKhoanTomTat(d.maNguoiDung(), d.hoTen(), d.soDienThoai(), d.email(), d.trangThaiTaiKhoan(),
				d.phaiDoiMatKhau(), vaiTro, d.dangNhapCuoiLuc(), d.taoLuc(), toaNha, chuaGanToa, toaNhaPhuTrach);
	}

	/** Chi tiết trong phạm vi; sai dạng, không có, hay ngoài phạm vi đều 404 (AC-6). */
	@Transactional(readOnly = true)
	public TaiKhoanChiTietResponse chiTiet(NguoiQuanLy nguoi, String maNguoiDung) {
		TaiKhoanChiTietResponse chiTiet = timChiTiet(maNguoiDung);
		this.phamVi.kiemThay(nguoi, chiTiet.vaiTro().stream().map(VaiTroTaiKhoan::vaiTro).toList(), chiTiet.toaNha());
		return chiTiet;
	}

	/**
	 * Chi tiết không xét phạm vi, cho service ghi đọc lại sau khi ghi; không có thì 404.
	 */
	public TaiKhoanChiTietResponse timChiTiet(String maNguoiDung) {
		if (maNguoiDung == null || !MA_NGUOI_DUNG.matcher(maNguoiDung).matches()) {
			throw ApiException.notFound(TaiKhoanPhamViService.KHONG_TIM_THAY);
		}
		TaiKhoanQuery.DongChiTiet chiTiet = this.query.tim(maNguoiDung)
			.orElseThrow(() -> ApiException.notFound(TaiKhoanPhamViService.KHONG_TIM_THAY));
		DongTaiKhoan d = chiTiet.dong();
		List<VaiTroTaiKhoan> vaiTro = this.query.vaiTroCua(List.of(maNguoiDung)).get(maNguoiDung);
		// Khóa đã tới hạn thì coi như không khóa (spec 0009, AC-9)
		Instant khoaTamDen = chiTiet.khoaTamDen();
		if (khoaTamDen != null && !khoaTamDen.isAfter(Instant.now(this.clock))) {
			khoaTamDen = null;
		}
		return new TaiKhoanChiTietResponse(d.maNguoiDung(), d.hoTen(), d.soDienThoai(), d.email(),
				d.trangThaiTaiKhoan(), d.phaiDoiMatKhau(), d.dangNhapCuoiLuc(), d.doiMatKhauLuc(), d.taoLuc(),
				d.capNhatLuc(), d.phienBan(), vaiTro, this.toaCuDan.toaCua(List.of(maNguoiDung)).get(maNguoiDung),
				khoaTamDen);
	}

}
