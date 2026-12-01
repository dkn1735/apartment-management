package vn.edu.hust.chungcu.auth.service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.repository.PhanCongToaNhaRepository;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery;
import vn.edu.hust.chungcu.nhatky.dto.DoiTuongTacDong;
import vn.edu.hust.chungcu.nhatky.dto.LoaiThaoTac;
import vn.edu.hust.chungcu.nhatky.dto.SuKienNhatKy;
import vn.edu.hust.chungcu.nhatky.service.NhatKyService;

/**
 * Các đường ghi phân công tòa không do Admin gọi trực tiếp (spec 0022, AC-10, AC-11): gán
 * người tạo tòa và xóa phân công khi mất vai trò theo tòa cuối cùng. Không phụ thuộc
 * {@code canho}. Đường đọc phạm vi dùng thẳng repository ở {@link PhamViTinhToan}.
 */
@Service
public class PhanCongToaNhaService {

	private static final Logger log = LoggerFactory.getLogger(PhanCongToaNhaService.class);

	static final String NGUON_TAO_TOA_NHA = "TAO_TOA_NHA";

	static final String NGUON_GO_VAI_TRO = "GO_VAI_TRO";

	private final PhanCongToaNhaRepository repository;

	private final TaiKhoanQuery taiKhoanQuery;

	private final NhatKyService nhatKy;

	private final Clock clock;

	public PhanCongToaNhaService(PhanCongToaNhaRepository repository, TaiKhoanQuery taiKhoanQuery, NhatKyService nhatKy,
			Clock clock) {
		this.repository = repository;
		this.taiKhoanQuery = taiKhoanQuery;
		this.nhatKy = nhatKy;
		this.clock = clock;
	}

	/**
	 * Gán người vừa tạo tòa vào tòa đó, cùng transaction với việc tạo tòa (AC-10). Khóa
	 * dòng tài khoản trước khi đọc vai trò; người không còn vai trò theo tòa trong DB thì
	 * bỏ qua, không lỗi.
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void ganNguoiTaoToa(String maNguoiDung, String maToaNha) {
		if (this.taiKhoanQuery.khoa(maNguoiDung).isEmpty() || !coVaiTroTheoToa(maNguoiDung)) {
			return;
		}
		this.repository.them(maNguoiDung, List.of(maToaNha), Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS));
		ghiNhatKy(maNguoiDung, maNguoiDung, List.of(maToaNha), List.of(), NGUON_TAO_TOA_NHA);
	}

	/**
	 * Xóa mọi phân công khi tài khoản không còn vai trò theo tòa nào (AC-11). Chạy dưới
	 * khóa tài khoản mà nơi gọi đang giữ.
	 * @param vaiTroConLai vai trò của tài khoản sau khi đã gỡ
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void goHetKhiMatVaiTro(String maNguoiThucHien, String maNguoiDung, Collection<VaiTro> vaiTroConLai) {
		if (vaiTroConLai.stream().anyMatch(PhamViTinhToan.THEO_TOA::contains)) {
			return;
		}
		List<String> daXoa = this.repository.xoaHet(maNguoiDung);
		if (!daXoa.isEmpty()) {
			ghiNhatKy(maNguoiThucHien, maNguoiDung, List.of(), daXoa, NGUON_GO_VAI_TRO);
		}
	}

	/** Ghi đúng một sự kiện cho một lần đổi phân công (AC-8). */
	void ghiNhatKy(String maNguoiThucHien, String maNguoiDung, List<String> them, List<String> go, String nguon) {
		log.info("{}: maNguoiThucHien={}, maNguoiDung={}, them={}, go={}, nguon={}", LoaiThaoTac.AUTH_PHAN_CONG_TOA_NHA,
				maNguoiThucHien, maNguoiDung, them, go, nguon);
		this.nhatKy.ghi(new SuKienNhatKy(LoaiThaoTac.AUTH_PHAN_CONG_TOA_NHA, maNguoiThucHien,
				DoiTuongTacDong.nguoiDung(maNguoiDung), new ChiTietTaiKhoan.PhanCongToaNha(them, go, nguon)));
	}

	private boolean coVaiTroTheoToa(String maNguoiDung) {
		return this.taiKhoanQuery.vaiTroCua(List.of(maNguoiDung))
			.get(maNguoiDung)
			.stream()
			.anyMatch((v) -> PhamViTinhToan.THEO_TOA.contains(v.vaiTro()));
	}

}
