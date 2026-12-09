package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.ChanIpResponse;
import vn.edu.hust.chungcu.auth.repository.BoLocChanIp;
import vn.edu.hust.chungcu.auth.repository.ChanIpQuery;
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
		BoLocChanIp boLoc = BoLocIpThamSo.doc(loai, q, loi);
		if (!loi.isEmpty()) {
			throw TaiKhoanLoi.duLieuKhongHopLe(loi);
		}
		Instant now = Instant.now(this.clock);
		long tong = this.query.dem(boLoc, now);
		List<DongChanIp> dong = (trang.offset() < tong) ? this.query.danhSach(boLoc, trang, now) : List.of();
		List<ChanIpResponse> items = dong.stream().map((d) -> chuyen(d, now)).toList();
		return PageResponse.of(items, trang, tong);
	}

	private static ChanIpResponse chuyen(DongChanIp d, Instant now) {
		return new ChanIpResponse(d.loai(), d.khoaIp(), d.khoaTamDen().minus(GioiHanTheoLoai.thoiGian(d.loai())),
				d.khoaTamDen(), KhoaTamDangNhap.retryAfter(now, d.khoaTamDen()));
	}

}
