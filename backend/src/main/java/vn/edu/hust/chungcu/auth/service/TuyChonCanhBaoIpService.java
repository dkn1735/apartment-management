package vn.edu.hust.chungcu.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.DoiTuyChonCanhBaoIpRequest;
import vn.edu.hust.chungcu.auth.dto.TuyChonCanhBaoIpResponse;
import vn.edu.hust.chungcu.auth.repository.TuyChonCanhBaoIp;
import vn.edu.hust.chungcu.auth.repository.TuyChonCanhBaoIpRepository;
import vn.edu.hust.chungcu.auth.repository.TuyChonCanhBaoIpRepository.TongHopNguoiNhan;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Quản trị viên xem và đổi tùy chọn nhận cảnh báo IP của chính mình (spec 0036, 0040).
 * Không chặn trường hợp người cuối cùng tắt; giao diện hỏi xác nhận, ở đây chỉ log WARN.
 */
@Service
public class TuyChonCanhBaoIpService {

	private static final Logger log = LoggerFactory.getLogger(TuyChonCanhBaoIpService.class);

	private final TuyChonCanhBaoIpRepository repository;

	private final NhatKyService nhatKy;

	public TuyChonCanhBaoIpService(TuyChonCanhBaoIpRepository repository, NhatKyService nhatKy) {
		this.repository = repository;
		this.nhatKy = nhatKy;
	}

	@Transactional(readOnly = true)
	public TuyChonCanhBaoIpResponse xem(String maNguoiDung) {
		TuyChonCanhBaoIp tuyChon = this.repository.doc(maNguoiDung).orElseThrow(TuyChonCanhBaoIpService::khongConQuyen);
		return response(tuyChon, this.repository.tongHop(maNguoiDung));
	}

	@Transactional
	public TuyChonCanhBaoIpResponse doi(String maNguoiDung, DoiTuyChonCanhBaoIpRequest request) {
		TuyChonCanhBaoIp truoc = this.repository.khoaVaDoc(maNguoiDung)
			.orElseThrow(TuyChonCanhBaoIpService::khongConQuyen);
		TuyChonCanhBaoIp sau = new TuyChonCanhBaoIp(request.nhanSapChan(), request.nhanDaChan(), request.nhanTomTat());
		if (sau.equals(truoc)) {
			return response(sau, this.repository.tongHop(maNguoiDung));
		}
		this.repository.capNhat(maNguoiDung, sau);
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.AUTH_DOI_TUY_CHON_CANH_BAO_IP, maNguoiDung,
				DoiTuongTacDong.nguoiDung(maNguoiDung), new ChiTietTuyChonCanhBaoIp(truoc, sau)));
		log.info("Đổi tùy chọn cảnh báo IP: maNguoiDung={}, nhanSapChan={}, nhanDaChan={}, nhanTomTat={}", maNguoiDung,
				sau.nhanSapChan(), sau.nhanDaChan(), sau.nhanTomTat());
		TongHopNguoiNhan tongHop = this.repository.tongHop(maNguoiDung);
		if (truoc.nhanSapChan() && !sau.nhanSapChan() && !tongHop.toiNhanSapChan()
				&& tongHop.soKhacNhanSapChan() == 0) {
			log.warn("Không còn Quản trị viên nào nhận cảnh báo IP sắp bị chặn sau khi {} tắt", maNguoiDung);
		}
		if (truoc.nhanTomTat() && !sau.nhanTomTat() && !tongHop.toiNhanTomTat() && tongHop.soKhacNhanTomTat() == 0) {
			log.warn("Không còn Quản trị viên nào nhận thư tóm tắt cảnh báo IP sau khi {} tắt", maNguoiDung);
		}
		return response(sau, tongHop);
	}

	private static TuyChonCanhBaoIpResponse response(TuyChonCanhBaoIp tuyChon, TongHopNguoiNhan tongHop) {
		return new TuyChonCanhBaoIpResponse(tuyChon.nhanSapChan(), tuyChon.nhanDaChan(), tuyChon.nhanTomTat(),
				tongHop.toiNhanSapChan(), tongHop.toiNhanDaChan(), tongHop.toiNhanTomTat(), tongHop.soKhacNhanSapChan(),
				tongHop.soKhacNhanDaChan(), tongHop.soKhacNhanTomTat());
	}

	/** Vai trò vừa bị gỡ trong khi access token còn hạn (spec 0036, AC-2). */
	private static ApiException khongConQuyen() {
		return new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN,
				"Bạn không có quyền thực hiện thao tác này");
	}

}
