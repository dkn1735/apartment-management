package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.PhamVi;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.repository.PhanCongToaNhaRepository;
import vn.edu.hust.chungcu.canho.service.ToaNhaService;
import vn.edu.hust.chungcu.cutru.service.CuTruService;

/**
 * Quy tắc duy nhất tính tòa nhà và căn hộ của một người (spec 0006, AC-6; spec 0022,
 * AC-1), dùng chung cho trang hồ sơ (vai trò từ DB) và {@link PhamViTruyCapService} (vai
 * trò từ token). Chỉ phụ thuộc repository phân công, không phụ thuộc service ghi có nhật
 * ký.
 */
@Component
public class PhamViTinhToan {

	/** Vai trò thấy mọi tòa. */
	public static final Set<VaiTro> TOAN_KHU = EnumSet.of(VaiTro.BAN_QUAN_TRI, VaiTro.KE_TOAN);

	/** Vai trò chỉ thấy tòa được gán trong {@code phan_cong_toa_nha}. */
	public static final Set<VaiTro> THEO_TOA = EnumSet.of(VaiTro.BAN_QUAN_LY, VaiTro.KY_THUAT, VaiTro.BAO_VE);

	private final ToaNhaService toaNhaService;

	private final PhanCongToaNhaRepository phanCong;

	private final CuTruService cuTruService;

	private final Clock clock;

	public PhamViTinhToan(ToaNhaService toaNhaService, PhanCongToaNhaRepository phanCong, CuTruService cuTruService,
			Clock clock) {
		this.toaNhaService = toaNhaService;
		this.phanCong = phanCong;
		this.cuTruService = cuTruService;
		this.clock = clock;
	}

	/**
	 * @param maCuDanHoacNull mã cư dân khi DB còn dòng {@code cu_dan} của người đó
	 */
	public PhamVi tinh(String maNguoiDung, Set<VaiTro> vaiTro, String maCuDanHoacNull) {
		List<String> maToaNha = tinhToaNha(maNguoiDung, vaiTro);
		List<String> maCanHo = (vaiTro.contains(VaiTro.CU_DAN) && maCuDanHoacNull != null)
				// Clock mang múi giờ app.timezone, nên đây là ngày theo giờ Việt Nam
				? this.cuTruService.maCanHoDangCuTru(maCuDanHoacNull, LocalDate.now(this.clock)) : List.of();
		return new PhamVi(maToaNha, maCanHo);
	}

	/** Vai trò toàn khu thắng; sau đó tới tòa được gán; còn lại rỗng (AC-1). */
	private List<String> tinhToaNha(String maNguoiDung, Set<VaiTro> vaiTro) {
		if (vaiTro.stream().anyMatch(TOAN_KHU::contains)) {
			return this.toaNhaService.danhSachMaToaNha();
		}
		if (vaiTro.stream().anyMatch(THEO_TOA::contains)) {
			return this.phanCong.maToaNhaCua(maNguoiDung);
		}
		return List.of();
	}

}
