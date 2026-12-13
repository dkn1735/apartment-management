package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.auth.dto.DangNhapRequest;
import vn.edu.hust.chungcu.auth.dto.DangNhapResponse;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.entity.NguoiDungHeThong;
import vn.edu.hust.chungcu.auth.repository.NguoiDungHeThongRepository;
import vn.edu.hust.chungcu.auth.repository.VaiTroQuery;
import vn.edu.hust.chungcu.common.config.AppProperties;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Luồng đăng nhập (spec 0004, mục Luồng đăng nhập; spec 0009 thêm khóa tạm). Giữ lượt và
 * bcrypt nằm ngoài transaction; chỉ phần ghi phiên nằm trong
 * {@link PhienDangNhapService#taoPhien}. Log không bao giờ chứa mật khẩu, token, hash hay
 * giá trị {@code taiKhoan} (spec 0004 AC-16, spec 0009 AC-17).
 */
@Service
public class DangNhapService {

	private static final Logger log = LoggerFactory.getLogger(DangNhapService.class);

	private final NguoiDungHeThongRepository nguoiDung;

	private final MatKhauService matKhau;

	private final PhienDangNhapService phienService;

	private final VaiTroQuery vaiTroQuery;

	private final AccessTokenService accessTokens;

	private final RefreshTokenGenerator refreshTokens;

	private final Clock clock;

	private final Duration refreshTtl;

	private final NhatKyService nhatKy;

	private final NhatKyDangNhap nhatKyDangNhap;

	private final KhoaTamDangNhapService khoaTam;

	private final GioiHanIpDangNhapService gioiHanIp;

	private final CanhBaoIpService canhBaoIp;

	public DangNhapService(NguoiDungHeThongRepository nguoiDung, MatKhauService matKhau,
			PhienDangNhapService phienService, VaiTroQuery vaiTroQuery, AccessTokenService accessTokens,
			RefreshTokenGenerator refreshTokens, Clock clock, AppProperties properties, NhatKyService nhatKy,
			NhatKyDangNhap nhatKyDangNhap, KhoaTamDangNhapService khoaTam, GioiHanIpDangNhapService gioiHanIp,
			CanhBaoIpService canhBaoIp) {
		this.canhBaoIp = canhBaoIp;
		this.nhatKy = nhatKy;
		this.nhatKyDangNhap = nhatKyDangNhap;
		this.khoaTam = khoaTam;
		this.gioiHanIp = gioiHanIp;
		this.nguoiDung = nguoiDung;
		this.matKhau = matKhau;
		this.phienService = phienService;
		this.vaiTroQuery = vaiTroQuery;
		this.accessTokens = accessTokens;
		this.refreshTokens = refreshTokens;
		this.clock = clock;
		this.refreshTtl = properties.security().refreshTokenTtl();
	}

	/**
	 * Thứ tự cố định của spec 0030 (giữ lượt IP trước mọi bước) rồi spec 0009 (giữ lượt
	 * tài khoản trước bcrypt), nên đang khóa thì không so mật khẩu và không ghi gì; định
	 * danh ảo đi cùng đường với tài khoản thật.
	 */
	public KetQuaDangNhap dangNhap(DangNhapRequest request, ThongTinThietBi thietBi) {
		// PostgreSQL lưu tới micro giây; cắt trước để giá trị đã lưu bằng giá trị đã so
		// (spec 0005). Lấy một lần, dùng cho mọi bước (spec 0009)
		Instant now = Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS);
		String khoaIp = KhoaIp.tu(thietBi.diaChiIp());
		LuotIp luotIp = this.gioiHanIp.giuLuot(khoaIp, now);
		if (luotIp.luot() instanceof LuotThu.DangKhoa chan) {
			log.info("Đăng nhập thất bại: lyDo=CHAN_IP, khoaIp={}", khoaIp);
			throw GioiHanIpDangNhap.biChan(now, chan.khoaDen());
		}
		Optional<TaiKhoanDangNhap> dinhDanh = TaiKhoanDangNhap.parse(request.taiKhoan());
		if (dinhDanh.isEmpty()) {
			// Sai định dạng: không đếm theo định danh (spec 0009, AC-5)
			this.matKhau.soKhopGia(request.matKhau());
			log.info("Đăng nhập thất bại: lyDo=SAI_THONG_TIN");
			this.nhatKyDangNhap.ghiThatBai(null, ChiTietDangNhapThatBai.SAI_THONG_TIN);
			throw loi(saiThongTin(), luotIp, khoaIp, now);
		}
		Optional<NguoiDungHeThong> timThay = tim(dinhDanh.get());
		Optional<String> ma = timThay.map(NguoiDungHeThong::getMaNguoiDung);
		LuotThu luot = this.khoaTam.giuLuot(ma, dinhDanh.get(), now);
		if (luot instanceof LuotThu.DangKhoa dangKhoa) {
			log.info("Đăng nhập thất bại: lyDo=KHOA_TAM{}", ma.map((m) -> ", maNguoiDung=" + m).orElse(""));
			throw loi(KhoaTamDangNhap.quaNhieuLan(now, dangKhoa.khoaDen()), luotIp, khoaIp, now);
		}
		if (timThay.isEmpty()) {
			this.matKhau.soKhopGia(request.matKhau());
			log.info("Đăng nhập thất bại: lyDo=SAI_THONG_TIN");
			this.nhatKyDangNhap.ghiThatBai(null, ChiTietDangNhapThatBai.SAI_THONG_TIN);
			throw loi((luot instanceof LuotThu.LuotCuoi cuoi) ? KhoaTamDangNhap.quaNhieuLan(now, cuoi.khoaDen())
					: saiThongTin(), luotIp, khoaIp, now);
		}
		NguoiDungHeThong tk = timThay.get();
		if (!this.matKhau.khop(request.matKhau(), tk.getMatKhauHash())) {
			log.info("Đăng nhập thất bại: lyDo=SAI_THONG_TIN, maNguoiDung={}", tk.getMaNguoiDung());
			this.nhatKyDangNhap.ghiThatBai(tk.getMaNguoiDung(), ChiTietDangNhapThatBai.SAI_THONG_TIN);
			if (luot instanceof LuotThu.LuotCuoi cuoi) {
				this.nhatKyDangNhap.ghiKhoaTam(tk.getMaNguoiDung(), cuoi.khoaDen());
				throw loi(KhoaTamDangNhap.quaNhieuLan(now, cuoi.khoaDen()), luotIp, khoaIp, now);
			}
			throw loi(saiThongTin(), luotIp, khoaIp, now);
		}
		// Mật khẩu khớp: trả lại lượt IP trước mọi nhánh tiếp theo (spec 0030, AC-3)
		this.gioiHanIp.hoanLuot(khoaIp, luotIp, now);
		if (!tk.dangHoatDong()) {
			// Mật khẩu khớp: đặt lại bộ đếm cả ở nhánh 403 (AC-4)
			this.khoaTam.datLai(tk.getMaNguoiDung());
			log.info("Đăng nhập thất bại: lyDo=TAI_KHOAN_KHOA, maNguoiDung={}", tk.getMaNguoiDung());
			this.nhatKyDangNhap.ghiThatBai(tk.getMaNguoiDung(), ChiTietDangNhapThatBai.TAI_KHOAN_KHOA);
			throw taiKhoanKhoa();
		}
		// Băm lại (khoảng 250 ms) trước khi mở transaction, để không giữ kết nối DB
		String hashMoi = this.matKhau.hashMoiNeuCan(request.matKhau(), tk.getMatKhauHash()).orElse(null);

		// taoPhien cũng đặt lại bộ đếm, trong cùng transaction (AC-4)
		UUID maHoPhien = UUID.randomUUID();
		String refreshToken = this.refreshTokens.moi();
		this.phienService.taoPhien(new PhienDangNhapService.PhienMoi(tk.getMaNguoiDung(), maHoPhien,
				RefreshTokenGenerator.sha256Hex(refreshToken), now, now.plus(this.refreshTtl), thietBi.diaChiIp(),
				thietBi.userAgent(), tk.getMatKhauHash(), hashMoi));

		List<VaiTro> vaiTro = this.vaiTroQuery.cua(tk.getMaNguoiDung()).vaiTro();
		AccessTokenService.AccessToken accessToken = this.accessTokens.cap(tk.getMaNguoiDung(), maHoPhien, vaiTro,
				tk.isPhaiDoiMatKhau(), now);
		log.info("Đăng nhập thành công: maNguoiDung={}", tk.getMaNguoiDung());
		DangNhapResponse data = new DangNhapResponse(tk.getMaNguoiDung(), tk.getHoTen(), vaiTro, tk.isPhaiDoiMatKhau(),
				accessToken.hetHanLuc());
		// Không có transaction đang chạy (phiên đã commit trong taoPhien), nên ghi ngay
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.AUTH_DANG_NHAP_THANH_CONG, tk.getMaNguoiDung(),
				DoiTuongTacDong.nguoiDung(tk.getMaNguoiDung()), new ChiTietPhien(maHoPhien)));
		return new KetQuaDangNhap(data, accessToken.value(), refreshToken, this.refreshTtl);
	}

	/**
	 * Lỗi trả cho client: lượt thứ 20 của IP kết thúc bằng lỗi thì luôn là 429 chặn IP,
	 * bất kể nhánh tài khoản (spec 0030, AC-5); ngược lại là lỗi của nhánh tài khoản.
	 * Lượt thường thất bại thì xét cảnh báo IP sắp bị chặn (spec 0035, AC-1); lượt đặt
	 * chặn thì xét cảnh báo đã bị chặn (spec 0036, AC-6).
	 */
	private ApiException loi(ApiException loiTaiKhoan, LuotIp luotIp, String khoaIp, Instant now) {
		if (luotIp.luot() instanceof LuotThu.LuotCuoi cuoi) {
			this.nhatKyDangNhap.ghiChanIp(khoaIp, cuoi.khoaDen());
			this.canhBaoIp.xet(LoaiChanIp.DANG_NHAP, khoaIp, luotIp, now);
			return GioiHanIpDangNhap.biChan(now, cuoi.khoaDen());
		}
		this.canhBaoIp.xet(LoaiChanIp.DANG_NHAP, khoaIp, luotIp, now);
		return loiTaiKhoan;
	}

	private Optional<NguoiDungHeThong> tim(TaiKhoanDangNhap taiKhoan) {
		return switch (taiKhoan) {
			case TaiKhoanDangNhap.Email email -> this.nguoiDung.findByEmail(email.value());
			case TaiKhoanDangNhap.SoDienThoai so -> this.nguoiDung.findBySoDienThoai(so.value());
		};
	}

	/** Sai tài khoản và sai mật khẩu dùng cùng mã và cùng câu (AC-3). */
	private static ApiException saiThongTin() {
		return new ApiException(HttpStatus.UNAUTHORIZED, AuthErrorCodes.AUTH_INVALID_CREDENTIALS,
				AuthErrorCodes.AUTH_INVALID_CREDENTIALS_MESSAGE);
	}

	static ApiException taiKhoanKhoa() {
		return new ApiException(HttpStatus.FORBIDDEN, AuthErrorCodes.AUTH_ACCOUNT_LOCKED,
				AuthErrorCodes.AUTH_ACCOUNT_LOCKED_MESSAGE);
	}

	/**
	 * Kết quả cho controller: dữ liệu response, hai token và {@code Max-Age} của cookie
	 * refresh để đặt cookie.
	 */
	public record KetQuaDangNhap(DangNhapResponse data, String accessToken, String refreshToken,
			Duration refreshMaxAge) {

		@Override
		public String toString() {
			return "KetQuaDangNhap[maNguoiDung=" + this.data.maNguoiDung() + "]";
		}

	}

}
