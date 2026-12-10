package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.dto.YeuCauDatLaiRequest;
import vn.edu.hust.chungcu.auth.repository.QuenMatKhauRepository;
import vn.edu.hust.chungcu.auth.repository.QuenMatKhauRepository.TaiKhoanNhanEmail;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Yêu cầu link đặt lại mật khẩu qua email (spec 0010, Luồng yêu cầu). Không trả gì: nơi
 * gọi luôn trả cùng một câu, dù email có tài khoản hay không (AC-2). Email gửi sau commit
 * trên luồng nền, nên thời gian phản hồi không phụ thuộc SMTP (AC-3). Log không chứa
 * email người dùng gõ. Trước mọi bước, mỗi yêu cầu giữ một lượt theo IP (spec 0031) và bị
 * chặn bằng 429 khi IP đã quá ngưỡng. Sau mọi bước mới xét cảnh báo IP sắp bị chặn (spec
 * 0035), để thời gian phản hồi không khác nhau theo việc email có tài khoản hay không.
 */
@Service
public class QuenMatKhauService {

	/** Khoảng cách tối thiểu giữa hai yêu cầu của một tài khoản (AC-4). */
	static final Duration KHOANG_CACH = Duration.ofSeconds(60);

	/** Số yêu cầu tối đa của một tài khoản trong {@link #CUA_SO} (AC-4). */
	static final int TOI_DA_MOI_GIO = 5;

	static final Duration CUA_SO = Duration.ofMinutes(60);

	/** Trần chung của cả hệ thống trong {@link #CUA_SO}, giữ hạn mức gửi của Gmail. */
	static final int TRAN_CHUNG_MOI_GIO = 100;

	public static final String PHAN_HOI_CHUNG = "Nếu email này thuộc một tài khoản đang hoạt động, link đặt lại mật khẩu sẽ được gửi tới trong vài phút.";

	private static final Logger log = LoggerFactory.getLogger(QuenMatKhauService.class);

	private final QuenMatKhauRepository repository;

	private final GhiYeuCauDatLaiService ghi;

	private final GioiHanIpQuenMatKhauService gioiHanIp;

	private final NhatKyService nhatKy;

	private final Clock clock;

	private final CanhBaoIpService canhBaoIp;

	public QuenMatKhauService(QuenMatKhauRepository repository, GhiYeuCauDatLaiService ghi,
			GioiHanIpQuenMatKhauService gioiHanIp, NhatKyService nhatKy, Clock clock, CanhBaoIpService canhBaoIp) {
		this.canhBaoIp = canhBaoIp;
		this.repository = repository;
		this.ghi = ghi;
		this.gioiHanIp = gioiHanIp;
		this.nhatKy = nhatKy;
		this.clock = clock;
	}

	public void yeuCau(YeuCauDatLaiRequest request, String diaChiIp) {
		// PostgreSQL lưu tới micro giây; cắt trước để het_han_luc = tao_luc + 30 phút
		// đúng
		// từng micro giây
		Instant now = Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS);
		String khoaIp = KhoaIp.tu(diaChiIp);
		LuotIp luotIp = kiemTraIp(khoaIp, now);
		TaiKhoanNhanEmail tk = this.repository.timTheoEmail(request.email()).orElse(null);
		KetQuaYeuCauDatLai ketQua;
		if (tk == null) {
			ketQua = KetQuaYeuCauDatLai.KHONG_CO_TAI_KHOAN;
		}
		else if (!TrangThaiTaiKhoan.HOAT_DONG.equals(tk.trangThai())) {
			ketQua = KetQuaYeuCauDatLai.KHONG_HOAT_DONG;
		}
		else {
			ketQua = this.ghi.ghi(tk, now);
		}
		String maNguoiDung = (tk != null) ? tk.maNguoiDung() : null;
		switch (ketQua) {
			case DA_TAO -> log.info("Đã tạo yêu cầu đặt lại mật khẩu: maNguoiDung={}", maNguoiDung);
			case GIOI_HAN_CHUNG ->
				log.warn("Không tạo yêu cầu đặt lại mật khẩu: lyDo=GIOI_HAN_CHUNG, maNguoiDung={}", maNguoiDung);
			default -> log.info("Không tạo yêu cầu đặt lại mật khẩu: lyDo={}, maNguoiDung={}", ketQua, maNguoiDung);
		}
		this.canhBaoIp.xet(LoaiChanIp.QUEN_MAT_KHAU, khoaIp, luotIp, now);
	}

	/**
	 * Giữ lượt IP trước mọi bước khác (AC-1). Lỗi DB đi thẳng ra 500 (AC-11); đang chặn
	 * thì trả 429 mà không chạm bảng tài khoản (AC-2).
	 */
	private LuotIp kiemTraIp(String khoaIp, Instant now) {
		LuotIp luotIp = this.gioiHanIp.giuLuot(khoaIp, now);
		switch (luotIp.luot()) {
			case LuotThu.DangKhoa dang -> {
				log.info("Không tạo yêu cầu đặt lại mật khẩu: lyDo=CHAN_IP, khoaIp={}", khoaIp);
				throw GioiHanIpQuenMatKhau.biChan(now, dang.khoaDen());
			}
			case LuotThu.LuotCuoi cuoi -> {
				log.info("Chặn IP yêu cầu đặt lại mật khẩu: khoaIp={}, chanDen={}", khoaIp, cuoi.khoaDen());
				this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.AUTH_CHAN_IP_DAT_LAI_MAT_KHAU, null,
						DoiTuongTacDong.diaChiIp(), new ChiTietChanIp(khoaIp, cuoi.khoaDen())));
			}
			case LuotThu.LuotThuong ignored -> {
				// Lượt thường: đi tiếp luồng 0010
			}
		}
		return luotIp;
	}

}
