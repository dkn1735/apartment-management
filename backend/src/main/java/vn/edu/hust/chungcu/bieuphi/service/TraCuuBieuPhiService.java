package vn.edu.hust.chungcu.bieuphi.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.bieuphi.dto.DanhMucBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.repository.BacGiaDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiQuery;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Xem danh mục biểu phí và lịch sử phiên bản (spec 0023, AC-3, AC-4). Danh mục đọc bằng
 * đúng ba câu SQL (phiên bản, bậc, họ tên), không đổi theo số phiên bản.
 */
@Service
public class TraCuuBieuPhiService {

	private static final String SORT_CO_DINH = "ngayHieuLuc,desc";

	private final BieuPhiQuery query;

	private final HienThiBieuPhi hienThi;

	private final Clock clock;

	TraCuuBieuPhiService(BieuPhiQuery query, HienThiBieuPhi hienThi, Clock clock) {
		this.query = query;
		this.hienThi = hienThi;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public DanhMucBieuPhiResponse danhMuc(PhamViTruyCap phamVi) {
		ThoiDiem t = ThoiDiem.cua(this.clock);
		List<BieuPhiDong> dong = this.query.apDungVaSapApDung(t.thangHienTai().atDay(1), t.homNay());
		Map<KhoanBieuPhi, BieuPhiDong> dangApDung = new EnumMap<>(KhoanBieuPhi.class);
		Map<KhoanBieuPhi, List<BieuPhiDong>> sapApDung = new EnumMap<>(KhoanBieuPhi.class);
		for (BieuPhiDong d : dong) {
			KhoanBieuPhi khoan = HienThiBieuPhi.khoanCua(d);
			if (d.ngayHieuLuc().isAfter(t.homNay())) {
				sapApDung.computeIfAbsent(khoan, k -> new ArrayList<>()).add(d);
			}
			else {
				dangApDung.put(khoan, d);
			}
		}
		Set<String> maDang = dangApDung.values().stream().map(BieuPhiDong::maBieuPhi).collect(Collectors.toSet());
		Map<String, List<BacGiaDong>> bac = this.query.bacTheoMa(HienThiBieuPhi.maCoBac(dong));
		HienThiBieuPhi.NguCanh canh = this.hienThi.nguCanh(phamVi, t, maDang, dong);
		List<KhoanBieuPhiResponse> khoan = new ArrayList<>();
		for (KhoanBieuPhi k : KhoanBieuPhi.values()) {
			BieuPhiDong dang = dangApDung.get(k);
			List<PhienBanBieuPhiResponse> sap = sapApDung.getOrDefault(k, List.of())
				.stream()
				.sorted(Comparator.comparing(BieuPhiDong::ngayHieuLuc))
				.map(d -> this.hienThi.dung(d, bac.getOrDefault(d.maBieuPhi(), List.of()), canh))
				.toList();
			khoan.add(new KhoanBieuPhiResponse(k, k.loaiDichVu(), k.loaiPhuongTien(), k.tenKhoan(), k.donViTinh(),
					k.theoBacGia() ? "BAC_GIA" : "DON_GIA", (dang != null)
							? this.hienThi.dung(dang, bac.getOrDefault(dang.maBieuPhi(), List.of()), canh) : null,
					sap));
		}
		return new DanhMucBieuPhiResponse(t.homNay(), t.thangHienTai().toString(), khoan);
	}

	/**
	 * @param khoanRaw tên hằng của {@link KhoanBieuPhi}; rỗng sau khi cắt là mọi khoản
	 */
	@Transactional(readOnly = true)
	public PageResponse<PhienBanBieuPhiResponse> lichSu(PhamViTruyCap phamVi, String khoanRaw, String page,
			String size) {
		List<FieldError> loi = new ArrayList<>();
		KhoanBieuPhi khoan = null;
		if (khoanRaw != null && !GiaTriNhap.nfc(khoanRaw).isEmpty()) {
			khoan = NhapLieuBieuPhi.khoanTuTen(khoanRaw);
			if (khoan == null) {
				loi.add(new FieldError("khoan", "Khoản phí không hợp lệ"));
			}
		}
		TrangYeuCau trang = TrangYeuCau.tu(page, size, null, Set.of("ngayHieuLuc"), SORT_CO_DINH, loi);
		if (!loi.isEmpty()) {
			throw BieuPhiLoi.duLieuKhongHopLe(loi);
		}
		ThoiDiem t = ThoiDiem.cua(this.clock);
		long tong = this.query.demLichSu(khoan);
		List<BieuPhiDong> dong = this.query.lichSu(khoan, trang.offset(), trang.size());
		Set<String> maDang = new HashSet<>(this.query.maApDungTai(t.thangHienTai().atDay(1)));
		Map<String, List<BacGiaDong>> bac = this.query.bacTheoMa(HienThiBieuPhi.maCoBac(dong));
		HienThiBieuPhi.NguCanh canh = this.hienThi.nguCanh(phamVi, t, maDang, dong);
		List<PhienBanBieuPhiResponse> items = dong.stream()
			.map(d -> this.hienThi.dung(d, bac.getOrDefault(d.maBieuPhi(), List.of()), canh))
			.toList();
		return PageResponse.of(items, trang, tong);
	}

}
