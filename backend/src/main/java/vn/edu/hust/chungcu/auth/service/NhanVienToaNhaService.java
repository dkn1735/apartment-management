package vn.edu.hust.chungcu.auth.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.auth.dto.NhanVienToaNhaResponse;
import vn.edu.hust.chungcu.auth.repository.PhanCongToaNhaRepository;

/**
 * Nhân viên đang phụ trách một tòa (spec 0022, AC-12). Nơi gọi đã kiểm tòa nằm trong phạm
 * vi.
 */
@Service
public class NhanVienToaNhaService {

	private final PhanCongToaNhaRepository repository;

	public NhanVienToaNhaService(PhanCongToaNhaRepository repository) {
		this.repository = repository;
	}

	@Transactional(readOnly = true)
	public List<NhanVienToaNhaResponse> cuaToa(String maToaNha) {
		return this.repository.nhanVienCuaToa(maToaNha)
			.stream()
			.map((n) -> new NhanVienToaNhaResponse(n.maNguoiDung(), n.hoTen(), n.vaiTro(), n.trangThaiTaiKhoan(),
					n.ganLuc()))
			.toList();
	}

	/**
	 * Email của BQL đang hoạt động được gán tòa; rỗng khi tòa chưa có BQL nào (spec 0038,
	 * AC-4).
	 */
	@Transactional(readOnly = true)
	public List<String> emailBqlHoatDongCuaToa(String maToaNha) {
		return this.repository.emailBqlHoatDongCuaToa(maToaNha);
	}

}
