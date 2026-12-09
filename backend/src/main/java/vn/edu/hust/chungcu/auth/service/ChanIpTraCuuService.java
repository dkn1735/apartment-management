package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.ChanIpResponse;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.ChanIpQuery;
import vn.edu.hust.chungcu.auth.repository.ChanIpQuery.BoLocChanIp;
import vn.edu.hust.chungcu.auth.repository.ChanIpQuery.DongChanIp;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Danh sách IP đang bị chặn đăng nhập hoặc quên mật khẩu (spec 0032, AC-1 tới AC-3). Chỉ
 * đọc.
 */
@Service
public class ChanIpTraCuuService {

	public static final Set<String> TRUONG_SAP_XEP = Set.of("chanDen");

	public static final String SAP_XEP_MAC_DINH = "chanDen,desc";

	static final int Q_TOI_DA = 100;

	private final ChanIpQuery query;

	private final Clock clock;

	public ChanIpTraCuuService(ChanIpQuery query, Clock clock) {
		this.query = query;
		this.clock = clock;
	}

	/** Tham số sai thì 400, một lỗi mỗi tham số theo thứ tự page, size, sort, loai, q. */
	@Transactional(readOnly = true)
	public PageResponse<ChanIpResponse> danhSach(String page, String size, String sort, String loai, String q) {
		List<FieldError> loi = new ArrayList<>();
		TrangYeuCau trang = TrangYeuCau.tu(page, size, sort, TRUONG_SAP_XEP, SAP_XEP_MAC_DINH, loi);
		LoaiChanIp locLoai = null;
		if (loai != null && !loai.isEmpty()) {
			locLoai = LoaiChanIp.tu(loai);
			if (locLoai == null) {
				loi.add(new FieldError("loai", "Loại chặn không tồn tại"));
			}
		}
		String tuKhoa = (q != null) ? q.strip() : "";
		if (tuKhoa.length() > Q_TOI_DA) {
			loi.add(new FieldError("q", "Từ khóa tối đa 100 ký tự"));
		}
		if (!loi.isEmpty()) {
			throw TaiKhoanLoi.duLieuKhongHopLe(loi);
		}
		String khoaChinhXac = null;
		String mau = null;
		if (!tuKhoa.isEmpty()) {
			Optional<String> khoa = KhoaIp.neuLaIp(tuKhoa);
			khoaChinhXac = khoa.orElse(null);
			mau = khoa.isPresent() ? null : ChanIpQuery.mauChuoiCon(tuKhoa);
		}
		Instant now = Instant.now(this.clock);
		BoLocChanIp boLoc = new BoLocChanIp(locLoai, khoaChinhXac, mau);
		long tong = this.query.dem(boLoc, now);
		List<DongChanIp> dong = (trang.offset() < tong) ? this.query.danhSach(boLoc, trang, now) : List.of();
		List<ChanIpResponse> items = dong.stream().map((d) -> chuyen(d, now)).toList();
		return PageResponse.of(items, trang, tong);
	}

	static Duration thoiGianChan(LoaiChanIp loai) {
		return (loai == LoaiChanIp.DANG_NHAP) ? GioiHanIpDangNhap.THOI_GIAN_CHAN : GioiHanIpQuenMatKhau.THOI_GIAN_CHAN;
	}

	private static ChanIpResponse chuyen(DongChanIp d, Instant now) {
		return new ChanIpResponse(d.loai(), d.khoaIp(), d.khoaTamDen().minus(thoiGianChan(d.loai())), d.khoaTamDen(),
				KhoaTamDangNhap.retryAfter(now, d.khoaTamDen()));
	}

}
