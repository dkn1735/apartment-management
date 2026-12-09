package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.DemIpResponse;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.BoLocChanIp;
import vn.edu.hust.chungcu.auth.repository.DemIpQuery;
import vn.edu.hust.chungcu.auth.repository.DemIpQuery.DongDemIp;
import vn.edu.hust.chungcu.auth.repository.GioiHanLoai;
import vn.edu.hust.chungcu.common.api.PageResponse;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Danh sách IP đang đếm lần đăng nhập sai hoặc yêu cầu quên mật khẩu (spec 0033, AC-1 tới
 * AC-5). Chỉ đọc.
 */
@Service
public class DemIpTraCuuService {

	public static final Set<String> TRUONG_SAP_XEP = DemIpQuery.COT_SAP_XEP.keySet();

	public static final String SAP_XEP_MAC_DINH = "mucDo,desc";

	private static final Map<LoaiChanIp, GioiHanLoai> GIOI_HAN = Arrays.stream(LoaiChanIp.values())
		.collect(Collectors.toUnmodifiableMap(Function.identity(),
				(loai) -> new GioiHanLoai(GioiHanTheoLoai.nguong(loai), GioiHanTheoLoai.thoiGian(loai))));

	private final DemIpQuery query;

	private final Clock clock;

	public DemIpTraCuuService(DemIpQuery query, Clock clock) {
		this.query = query;
		this.clock = clock;
	}

	/** Tham số sai thì 400, một lỗi mỗi tham số theo thứ tự page, size, sort, loai, q. */
	@Transactional(readOnly = true)
	public PageResponse<DemIpResponse> danhSach(String page, String size, String sort, String loai, String q) {
		List<FieldError> loi = new ArrayList<>();
		TrangYeuCau trang = TrangYeuCau.tu(page, size, sort, TRUONG_SAP_XEP, SAP_XEP_MAC_DINH, loi);
		BoLocChanIp boLoc = BoLocIpThamSo.doc(loai, q, loi);
		if (!loi.isEmpty()) {
			throw TaiKhoanLoi.duLieuKhongHopLe(loi);
		}
		Instant now = Instant.now(this.clock);
		long tong = this.query.dem(boLoc, GIOI_HAN, now);
		List<DongDemIp> dong = (trang.offset() < tong) ? this.query.danhSach(boLoc, GIOI_HAN, trang, now) : List.of();
		List<DemIpResponse> items = dong.stream().map((d) -> chuyen(d, now)).toList();
		return PageResponse.of(items, trang, tong);
	}

	private static DemIpResponse chuyen(DongDemIp d, Instant now) {
		return new DemIpResponse(d.loai(), d.khoaIp(), d.soLan(), d.nguong(), d.lanCuoi(), d.hetDemLuc(),
				KhoaTamDangNhap.retryAfter(now, d.hetDemLuc()), GioiHanTheoLoai.sapBiChan(d.soLan(), d.nguong()));
	}

}
