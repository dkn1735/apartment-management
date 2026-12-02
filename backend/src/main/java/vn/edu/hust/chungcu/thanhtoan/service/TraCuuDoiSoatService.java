package vn.edu.hust.chungcu.thanhtoan.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.thanhtoan.dto.BoLocDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.dto.GiaoDichDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.dto.TongGiaoDichDoiSoat;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichQuery;

/** Danh sách và số tổng giao dịch đối soát cho kế toán (spec 0027, AC-13). */
@Service
public class TraCuuDoiSoatService {

	private static final Set<String> TRUONG_SAP = Set.of("thoiGianGiaoDich", "soTien", "maGiaoDich");

	private static final Set<String> TRANG_THAI = Set.of("Đang xác minh", "Thành công", "Thất bại", "Đã hủy");

	private static final Set<String> KET_QUA = Set.of("Chờ đối soát", "Khớp", "Chênh lệch", "Không tìm thấy hóa đơn");

	private static final Set<String> PHUONG_THUC = Set.of("Trực tuyến (Cổng thanh toán)", "Tiền mặt", "Chuyển khoản");

	private static final Pattern KY = Pattern.compile("^[0-9]{4}-(0[1-9]|1[0-2])$");

	private static final int Q_TOI_DA = 20;

	private final GiaoDichQuery query;

	private final GiaoDichDoiSoatMapper mapper;

	private final Clock clock;

	TraCuuDoiSoatService(GiaoDichQuery query, GiaoDichDoiSoatMapper mapper, Clock clock) {
		this.query = query;
		this.mapper = mapper;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResponse<GiaoDichDoiSoat> danhSach(BoLocDoiSoat tho, String page, String size, String sort) {
		List<FieldError> loi = new ArrayList<>();
		TrangYeuCau trang = TrangYeuCau.tu(NhapLieuThanhToan.chuoiThuong(page), NhapLieuThanhToan.chuoiThuong(size),
				NhapLieuThanhToan.chuoiThuong(sort), TRUONG_SAP, "thoiGianGiaoDich,desc", loi);
		GiaoDichQuery.DieuKien dk = boLoc(tho, loi);
		if (!loi.isEmpty()) {
			throw ThanhToanLoi.duLieuKhongHopLe(loi);
		}
		long tong = this.query.tong(dk).soGiaoDich();
		List<GiaoDichDoiSoat> items = (tong == 0) ? List.of() : this.mapper.dung(this.query.danhSach(dk, trang));
		return PageResponse.of(items, trang, tong);
	}

	@Transactional(readOnly = true)
	public TongGiaoDichDoiSoat tongHop(BoLocDoiSoat tho) {
		List<FieldError> loi = new ArrayList<>();
		GiaoDichQuery.DieuKien dk = boLoc(tho, loi);
		if (!loi.isEmpty()) {
			throw ThanhToanLoi.duLieuKhongHopLe(loi);
		}
		GiaoDichQuery.Tong tong = this.query.tong(dk);
		return new TongGiaoDichDoiSoat(tong.soGiaoDich(), TienNguyen.dong(tong.tongTien()));
	}

	private GiaoDichQuery.DieuKien boLoc(BoLocDoiSoat tho, List<FieldError> loi) {
		String[] trangThai = tap("trangThaiGiaoDich", tho.trangThaiGiaoDich(), TRANG_THAI, loi);
		String[] ketQua = tap("ketQuaDoiSoat", tho.ketQuaDoiSoat(), KET_QUA, loi);
		String[] phuongThuc = tap("phuongThuc", tho.phuongThuc(), PHUONG_THUC, loi);
		String ky = NhapLieuThanhToan.chuoiThuong(tho.kyTinhPhi());
		if (ky != null && !KY.matcher(ky).matches()) {
			loi.add(new FieldError("kyTinhPhi", "Kỳ tính phí phải có dạng YYYY-MM"));
		}
		String q = NhapLieuThanhToan.chuoiThuong(tho.q());
		if (q != null && q.length() > Q_TOI_DA) {
			loi.add(new FieldError("q", "Từ khóa mã căn tối đa 20 ký tự"));
		}
		String soPhieu = NhapLieuThanhToan.ma(tho.soPhieu());
		if (soPhieu != null && !NhapLieuThanhToan.dungSoPhieu(soPhieu)) {
			loi.add(new FieldError("soPhieu", "Số phiếu không hợp lệ"));
		}
		LocalDate tu = ngay("tuNgay", tho.tuNgay(), loi);
		LocalDate den = ngay("denNgay", tho.denNgay(), loi);
		if (tu != null && den != null && tu.isAfter(den)) {
			loi.add(new FieldError("tuNgay", "Từ ngày phải trước hoặc bằng đến ngày"));
		}
		Instant mocTu = (tu == null) ? null : tu.atStartOfDay(this.clock.getZone()).toInstant();
		Instant mocDen = (den == null) ? null : den.plusDays(1).atStartOfDay(this.clock.getZone()).toInstant();
		return new GiaoDichQuery.DieuKien(trangThai, ketQua, phuongThuc, ky, NhapLieuThanhToan.ma(tho.maToaNha()),
				(q == null) ? null : q.toUpperCase(Locale.ROOT), soPhieu, mocTu, mocDen);
	}

	private static String[] tap(String truong, List<String> tho, Set<String> choPhep, List<FieldError> loi) {
		List<String> ketQua = new ArrayList<>();
		if (tho != null) {
			for (String s : tho) {
				String v = NhapLieuThanhToan.chuoiThuong(s);
				if (v == null) {
					continue;
				}
				if (!choPhep.contains(v)) {
					loi.add(new FieldError(truong, "Giá trị không hợp lệ: " + v));
					break;
				}
				ketQua.add(v);
			}
		}
		return ketQua.toArray(String[]::new);
	}

	private static LocalDate ngay(String truong, String raw, List<FieldError> loi) {
		String s = NhapLieuThanhToan.chuoiThuong(raw);
		if (s == null) {
			return null;
		}
		try {
			return LocalDate.parse(s);
		}
		catch (DateTimeParseException ex) {
			loi.add(new FieldError(truong, "Ngày phải có dạng YYYY-MM-DD"));
			return null;
		}
	}

}
