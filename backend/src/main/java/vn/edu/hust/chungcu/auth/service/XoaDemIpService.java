package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.KetQuaXoaDemIp;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.DemDaXoa;
import vn.edu.hust.chungcu.auth.repository.GioiHanIpQuenMatKhauRepository;
import vn.edu.hust.chungcu.auth.repository.GioiHanIpRepository;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Quản trị viên xóa sớm bộ đếm của một IP đang đếm (spec 0034). Dòng đang chặn không bao
 * giờ bị xóa ở đây; việc đó thuộc {@link GoChanIpService}.
 *
 * <p>
 * Giữ mức cô lập mặc định ({@code READ COMMITTED}): PostgreSQL kiểm lại điều kiện của câu
 * {@code DELETE} trên bản dòng mới sau khi chờ khóa (AC-8).
 */
@Service
public class XoaDemIpService {

	private static final Logger log = LoggerFactory.getLogger(XoaDemIpService.class);

	private final GioiHanIpRepository dangNhap;

	private final GioiHanIpQuenMatKhauRepository quenMatKhau;

	private final NhatKyService nhatKy;

	private final Clock clock;

	public XoaDemIpService(GioiHanIpRepository dangNhap, GioiHanIpQuenMatKhauRepository quenMatKhau,
			NhatKyService nhatKy, Clock clock) {
		this.dangNhap = dangNhap;
		this.quenMatKhau = quenMatKhau;
		this.nhatKy = nhatKy;
		this.clock = clock;
	}

	@Transactional
	public KetQuaXoaDemIp xoa(NguoiQuanLy nguoi, String loai, String khoaIp) {
		LoaiChanIp loaiChan = KhoaIpThamSo.kiem(loai, khoaIp);
		Instant now = Instant.now(this.clock);
		Instant moc = now.minus(GioiHanTheoLoai.thoiGian(loaiChan));
		boolean laDangNhap = loaiChan == LoaiChanIp.DANG_NHAP;
		Optional<DemDaXoa> daXoa = laDangNhap ? this.dangNhap.xoaDem(khoaIp, now, moc)
				: this.quenMatKhau.xoaDem(khoaIp, now, moc);
		if (daXoa.isEmpty()) {
			boolean dangChan = laDangNhap ? this.dangNhap.dangChan(khoaIp, now)
					: this.quenMatKhau.dangChan(khoaIp, now);
			return dangChan ? KetQuaXoaDemIp.DANG_CHAN : KetQuaXoaDemIp.KHONG_CON_DEM;
		}
		ghiVet(nguoi, loaiChan, khoaIp, daXoa.get());
		return KetQuaXoaDemIp.DA_XOA;
	}

	/**
	 * Log giữ đủ số lần và mốc, để còn dấu vết khi ghi nhật ký kiểm toán lỗi (AC-6,
	 * AC-7).
	 */
	private void ghiVet(NguoiQuanLy nguoi, LoaiChanIp loai, String khoaIp, DemDaXoa dem) {
		log.info("Xóa bộ đếm IP: loai={}, khoaIp={}, soLan={}, lanCuoi={}, maNguoiThucHien={}", loai, khoaIp,
				dem.soLan(), dem.lanCuoi(), nguoi.maNguoiDung());
		LoaiThaoTac loaiThaoTac = (loai == LoaiChanIp.DANG_NHAP) ? LoaiThaoTac.AUTH_XOA_DEM_IP_DANG_NHAP
				: LoaiThaoTac.AUTH_XOA_DEM_IP_DAT_LAI_MAT_KHAU;
		this.nhatKy.ghi(new SuKienNhatKy(loaiThaoTac, nguoi.maNguoiDung(), DoiTuongTacDong.diaChiIp(),
				new ChiTietXoaDemIp(khoaIp, dem.soLan(), GioiHanTheoLoai.nguong(loai), dem.lanCuoi())));
	}

}
