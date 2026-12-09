package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.GoChanIpResponse;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.GioiHanIpQuenMatKhauRepository;
import vn.edu.hust.chungcu.auth.repository.GioiHanIpRepository;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Quản trị viên gỡ sớm một IP đang bị chặn (spec 0032, AC-4 tới AC-6, AC-8 tới AC-10). Gỡ
 * là một câu {@code DELETE ... RETURNING} có điều kiện đang chặn, nên hai request song
 * song chỉ một request gỡ được. Không đổi luật đếm của spec 0030, 0031.
 */
@Service
public class GoChanIpService {

	private static final Logger log = LoggerFactory.getLogger(GoChanIpService.class);

	static final int KHOA_IP_TOI_DA = 45;

	/** Cùng regex với CHECK của cột {@code khoa_ip} (V31, V32). */
	private static final Pattern KHOA_IP = Pattern.compile("^([0-9]{1,3}(\\.[0-9]{1,3}){3}|[0-9a-f:]+/64)$");

	private final GioiHanIpRepository dangNhap;

	private final GioiHanIpQuenMatKhauRepository quenMatKhau;

	private final NhatKyService nhatKy;

	private final Clock clock;

	public GoChanIpService(GioiHanIpRepository dangNhap, GioiHanIpQuenMatKhauRepository quenMatKhau,
			NhatKyService nhatKy, Clock clock) {
		this.dangNhap = dangNhap;
		this.quenMatKhau = quenMatKhau;
		this.nhatKy = nhatKy;
		this.clock = clock;
	}

	@Transactional
	public GoChanIpResponse go(NguoiQuanLy nguoi, String loai, String khoaIp) {
		LoaiChanIp loaiChan = LoaiChanIp.tu(loai);
		kiemDauVao(loaiChan, khoaIp);
		Instant now = Instant.now(this.clock);
		Optional<Instant> chanDen = (loaiChan == LoaiChanIp.DANG_NHAP) ? this.dangNhap.goChan(khoaIp, now)
				: this.quenMatKhau.goChan(khoaIp, now);
		if (chanDen.isEmpty()) {
			return new GoChanIpResponse(false);
		}
		log.info("Gỡ chặn IP: loai={}, khoaIp={}, maNguoiThucHien={}", loaiChan, khoaIp, nguoi.maNguoiDung());
		LoaiThaoTac loaiThaoTac = (loaiChan == LoaiChanIp.DANG_NHAP) ? LoaiThaoTac.AUTH_GO_CHAN_IP_DANG_NHAP
				: LoaiThaoTac.AUTH_GO_CHAN_IP_DAT_LAI_MAT_KHAU;
		this.nhatKy.ghi(new SuKienNhatKy(loaiThaoTac, nguoi.maNguoiDung(), DoiTuongTacDong.diaChiIp(),
				new ChiTietChanIp(khoaIp, chanDen.get())));
		return new GoChanIpResponse(true);
	}

	private static void kiemDauVao(LoaiChanIp loai, String khoaIp) {
		List<FieldError> loi = new ArrayList<>();
		if (loai == null) {
			loi.add(new FieldError("loai", "Loại chặn không tồn tại"));
		}
		if (khoaIp == null || khoaIp.isEmpty()) {
			loi.add(new FieldError("khoaIp", "Khóa IP không được để trống"));
		}
		else if (khoaIp.length() > KHOA_IP_TOI_DA) {
			loi.add(new FieldError("khoaIp", "Khóa IP tối đa 45 ký tự"));
		}
		else if (!KHOA_IP.matcher(khoaIp).matches()) {
			loi.add(new FieldError("khoaIp", "Khóa IP không đúng định dạng"));
		}
		if (!loi.isEmpty()) {
			throw TaiKhoanLoi.duLieuKhongHopLe(loi);
		}
	}

}
