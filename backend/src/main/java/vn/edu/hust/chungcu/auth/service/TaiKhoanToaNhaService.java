package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.auth.dto.CapNhatToaNhaRequest;
import vn.edu.hust.chungcu.auth.dto.TaiKhoanToaNhaResponse;
import vn.edu.hust.chungcu.auth.dto.TaiKhoanToaNhaResponse.ToaNhaGan;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.repository.PhanCongToaNhaRepository;
import vn.edu.hust.chungcu.auth.repository.PhanCongToaNhaRepository.DongPhanCong;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery;
import vn.edu.hust.chungcu.canho.repository.ToaNhaQuery.ToaNhaTomTat;
import vn.edu.hust.chungcu.canho.service.ToaNhaService;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.LoiCoSoDuLieu;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/**
 * Xem và gán tòa phụ trách của một tài khoản, chỉ Admin (spec 0022, AC-4 đến AC-9), và
 * danh sách tòa cho ô lọc tài khoản của Admin (spec 0043). Ghi dưới khóa dòng tài khoản
 * đích, nên chạy nối tiếp với mọi thao tác ghi khác lên tài khoản đó.
 */
@Service
public class TaiKhoanToaNhaService {

	static final int TOI_DA = 100;

	static final int MA_TOI_DA_HIEN = 10;

	static final int DO_DAI_MA_HIEN = 20;

	static final String NGUON_CAP_NHAT = "CAP_NHAT";

	private final TaiKhoanDichService dich;

	private final TaiKhoanQuery taiKhoanQuery;

	private final PhanCongToaNhaRepository repository;

	private final PhanCongToaNhaService phanCong;

	private final ToaNhaService toaNhaService;

	private final Clock clock;

	public TaiKhoanToaNhaService(TaiKhoanDichService dich, TaiKhoanQuery taiKhoanQuery,
			PhanCongToaNhaRepository repository, PhanCongToaNhaService phanCong, ToaNhaService toaNhaService,
			Clock clock) {
		this.dich = dich;
		this.taiKhoanQuery = taiKhoanQuery;
		this.repository = repository;
		this.phanCong = phanCong;
		this.toaNhaService = toaNhaService;
		this.clock = clock;
	}

	/** AC-4. Tài khoản đích sai hoặc không tồn tại trả 404. */
	@Transactional(readOnly = true)
	public TaiKhoanToaNhaResponse xem(String maNguoiDung) {
		if (!TaiKhoanDichService.dungDang(maNguoiDung) || this.taiKhoanQuery.tim(maNguoiDung).isEmpty()) {
			throw ApiException.notFound(TaiKhoanPhamViService.KHONG_TIM_THAY);
		}
		return dung(maNguoiDung,
				coVaiTroTheoToa(this.taiKhoanQuery.vaiTroCua(List.of(maNguoiDung))
					.get(maNguoiDung)
					.stream()
					.map((v) -> v.vaiTro())
					.toList()));
	}

	/**
	 * Mọi tòa, tăng dần theo tên, để điền ô lọc Tòa của Admin trên danh sách tài khoản
	 * (spec 0043, AC-1).
	 */
	@Transactional(readOnly = true)
	public List<vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat> luaChonToa() {
		return this.toaNhaService.tatCaTheoTen()
			.stream()
			.map((t) -> new vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat(t.maToaNha(), t.tenToaNha()))
			.toList();
	}

	/** AC-5 đến AC-9. */
	@Transactional
	public TaiKhoanToaNhaResponse capNhat(NguoiQuanLy nguoi, String maNguoiDung, CapNhatToaNhaRequest request) {
		Set<String> moi = docDanhSach(request);
		TaiKhoanDichService.TaiKhoanDich tk = this.dich.khoa(nguoi, maNguoiDung);
		boolean apDung = coVaiTroTheoToa(tk.maVaiTro());
		if (!moi.isEmpty() && !apDung) {
			throw new ApiException(HttpStatus.CONFLICT, AuthErrorCodes.AUTH_ROLE_NOT_BUILDING_SCOPED,
					"Chỉ gán tòa cho tài khoản có vai trò Ban quản lý, Kỹ thuật hoặc Bảo vệ.");
		}
		Set<String> tonTai = this.toaNhaService.tatCa()
			.stream()
			.map(ToaNhaTomTat::maToaNha)
			.collect(Collectors.toSet());
		List<String> khongCo = moi.stream().filter((ma) -> !tonTai.contains(ma)).toList();
		if (!khongCo.isEmpty()) {
			throw khongTimThayToa(khongCo);
		}
		List<String> hienCo = this.repository.maToaNhaCua(maNguoiDung);
		List<String> them = moi.stream().filter((ma) -> !hienCo.contains(ma)).toList();
		List<String> go = hienCo.stream().filter((ma) -> !moi.contains(ma)).toList();
		try {
			this.repository.xoa(maNguoiDung, go);
			this.repository.them(maNguoiDung, them, Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS));
		}
		catch (DataIntegrityViolationException ex) {
			if (LoiCoSoDuLieu.KHOA_NGOAI.equals(LoiCoSoDuLieu.sqlState(ex).orElse(""))) {
				throw khongTimThayToa(them);
			}
			throw ex;
		}
		if (!them.isEmpty() || !go.isEmpty()) {
			this.phanCong.ghiNhatKy(nguoi.maNguoiDung(), maNguoiDung, them, go, NGUON_CAP_NHAT);
		}
		return dung(maNguoiDung, apDung);
	}

	private TaiKhoanToaNhaResponse dung(String maNguoiDung, boolean apDung) {
		Map<String, DongPhanCong> daGan = this.repository.dongCua(maNguoiDung)
			.stream()
			.collect(Collectors.toMap(DongPhanCong::maToaNha, Function.identity()));
		List<ToaNhaGan> toaNha = this.toaNhaService.tatCa().stream().map((t) -> {
			DongPhanCong dong = daGan.get(t.maToaNha());
			return new ToaNhaGan(t.maToaNha(), t.tenToaNha(), dong != null, (dong != null) ? dong.ganLuc() : null);
		}).toList();
		return new TaiKhoanToaNhaResponse(apDung, toaNha);
	}

	private static boolean coVaiTroTheoToa(List<VaiTro> vaiTro) {
		return vaiTro.stream().anyMatch(PhamViTinhToan.THEO_TOA::contains);
	}

	/**
	 * Hình dạng body (AC-6, bước 1): chỉ báo luật đầu tiên bị vi phạm. Trả tập mã đã cắt
	 * khoảng trắng, đổi chữ hoa, bỏ trùng, tăng dần.
	 */
	private static Set<String> docDanhSach(CapNhatToaNhaRequest request) {
		JsonNode mang = request.maToaNha();
		if (mang == null || !mang.isArray()) {
			throw loiHinhDang("Vui lòng gửi danh sách tòa nhà");
		}
		Set<String> ketQua = new TreeSet<>();
		for (JsonNode phanTu : mang) {
			if (!phanTu.isString() || phanTu.stringValue().strip().isEmpty()) {
				throw loiHinhDang("Mã tòa nhà không hợp lệ");
			}
			ketQua.add(phanTu.stringValue().strip().toUpperCase(Locale.ROOT));
		}
		if (ketQua.size() > TOI_DA) {
			throw loiHinhDang("Tối đa 100 tòa nhà");
		}
		return ketQua;
	}

	private static ApiException loiHinhDang(String message) {
		return TaiKhoanLoi.duLieuKhongHopLe(List.of(new FieldError("maToaNha", message)));
	}

	private static ApiException khongTimThayToa(List<String> ma) {
		List<String> hien = new ArrayList<>();
		for (String m : ma.stream().limit(MA_TOI_DA_HIEN).toList()) {
			hien.add((m.length() > DO_DAI_MA_HIEN) ? m.substring(0, DO_DAI_MA_HIEN) : m);
		}
		String cau = "Không tìm thấy tòa nhà: " + String.join(", ", hien) + (ma.size() > MA_TOI_DA_HIEN ? ", …" : "");
		return loiHinhDang(cau);
	}

}
