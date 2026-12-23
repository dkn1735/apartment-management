package vn.edu.hust.chungcu.auth.service;

import java.util.Collection;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.repository.ToaCuDanQuery;
import vn.edu.hust.chungcu.common.error.ApiException;
import vn.edu.hust.chungcu.common.error.ErrorCodes;

/**
 * Nơi duy nhất quyết định phạm vi của người quản lý (spec 0008, AC-15). Admin thấy mọi
 * tài khoản; người chỉ có {@code BAN_QUAN_LY} chỉ thấy tài khoản cư dân thuần, chỉ sửa
 * được trường của {@code CU_DAN}, không gỡ vai trò, không đổi trạng thái tài khoản
 * {@code Ngừng hoạt động}.
 */
@Service
public class TaiKhoanPhamViService {

	static final String KHONG_TIM_THAY = "Không tìm thấy tài khoản";

	private final ToaCuDanQuery toaCuDan;

	private final PhamViTruyCapService phamViTruyCap;

	public TaiKhoanPhamViService(ToaCuDanQuery toaCuDan, PhamViTruyCapService phamViTruyCap) {
		this.toaCuDan = toaCuDan;
		this.phamViTruyCap = phamViTruyCap;
	}

	/** Danh sách của người này chỉ gồm tài khoản cư dân thuần. */
	public boolean chiCuDanThuan(NguoiQuanLy nguoi) {
		return !nguoi.laAdmin();
	}

	/** Tài khoản có các vai trò này có nằm trong phạm vi của người quản lý không. */
	public boolean trongPhamVi(NguoiQuanLy nguoi, Collection<VaiTro> vaiTroDich) {
		return nguoi.laAdmin() || laCuDanThuan(vaiTroDich);
	}

	/**
	 * Phạm vi theo tòa (spec 0042): Admin và người có BAN_QUAN_TRI hoặc KE_TOAN thấy toàn
	 * bộ, còn lại theo tòa được gán. Kiểm Admin trước để không đọc phạm vi request.
	 */
	public PhamViToaTaiKhoan phamViToa(NguoiQuanLy nguoi) {
		if (nguoi.laAdmin()) {
			return PhamViToaTaiKhoan.TOAN_BO;
		}
		return phamViToa(this.phamViTruyCap.cuaNguoiDangGoi());
	}

	/** Như trên cho người gọi đã có phạm vi truy cập (endpoint chỉ dành cho BQL). */
	public PhamViToaTaiKhoan phamViToa(PhamViTruyCap phamVi) {
		if (phamVi.coVaiTro(VaiTro.BAN_QUAN_TRI) || phamVi.coVaiTro(VaiTro.KE_TOAN)) {
			return PhamViToaTaiKhoan.TOAN_BO;
		}
		return PhamViToaTaiKhoan.chiToa(phamVi.maToaNha());
	}

	/**
	 * Ngoài phạm vi thì 404, cùng câu với tài khoản không tồn tại (AC-6, spec 0042 AC-2).
	 */
	public void kiemThay(NguoiQuanLy nguoi, String maNguoiDung, Collection<VaiTro> vaiTroDich) {
		if (!trongPhamVi(nguoi, vaiTroDich)) {
			throw ApiException.notFound(KHONG_TIM_THAY);
		}
		PhamViToaTaiKhoan theoToa = phamViToa(nguoi);
		if (!theoToa.toanBo() && !theoToa.choPhep(tenToa(maNguoiDung))) {
			throw ApiException.notFound(KHONG_TIM_THAY);
		}
	}

	/** Như trên khi tòa của cư dân đã đọc sẵn. */
	public void kiemThay(NguoiQuanLy nguoi, Collection<VaiTro> vaiTroDich, List<ToaNhaTomTat> toaCuaCuDan) {
		if (!trongPhamVi(nguoi, vaiTroDich)
				|| !phamViToa(nguoi).choPhep(toaCuaCuDan.stream().map(ToaNhaTomTat::maToaNha).toList())) {
			throw ApiException.notFound(KHONG_TIM_THAY);
		}
	}

	/**
	 * Cư dân (mọi tài khoản có cu_dan) có trong phạm vi tòa của người gọi không, cho ô
	 * chọn và thêm hồ sơ cư trú (spec 0042, AC-9, AC-14). Không xét cư dân thuần.
	 */
	public boolean trongPhamViToa(PhamViTruyCap phamVi, String maNguoiDung) {
		PhamViToaTaiKhoan theoToa = phamViToa(phamVi);
		return theoToa.toanBo() || theoToa.choPhep(tenToa(maNguoiDung));
	}

	private List<String> tenToa(String maNguoiDung) {
		return this.toaCuDan.toaCua(List.of(maNguoiDung))
			.getOrDefault(maNguoiDung, List.of())
			.stream()
			.map(ToaNhaTomTat::maToaNha)
			.toList();
	}

	/** BQL chỉ tạo tài khoản có đúng một vai trò {@code CU_DAN} (AC-15). */
	public void kiemTao(NguoiQuanLy nguoi, Collection<VaiTro> vaiTroMoi) {
		if (!nguoi.laAdmin() && !laCuDanThuan(vaiTroMoi)) {
			throw cam();
		}
	}

	/** BQL chỉ sửa vai trò {@code CU_DAN} (AC-15). */
	public void kiemSuaVaiTro(NguoiQuanLy nguoi, VaiTro vaiTro) {
		if (!nguoi.laAdmin() && vaiTro != VaiTro.CU_DAN) {
			throw cam();
		}
	}

	/** Gỡ vai trò chỉ Admin (AC-15). */
	public void kiemGoVaiTro(NguoiQuanLy nguoi) {
		if (!nguoi.laAdmin()) {
			throw cam();
		}
	}

	/** Đổi trạng thái tài khoản đang {@code Ngừng hoạt động} chỉ Admin (AC-10, AC-15). */
	public void kiemDoiTrangThai(NguoiQuanLy nguoi, String trangThaiHienTai) {
		if (!nguoi.laAdmin() && TrangThaiTaiKhoan.NGUNG_HOAT_DONG.equals(trangThaiHienTai)) {
			throw cam();
		}
	}

	private static boolean laCuDanThuan(Collection<VaiTro> vaiTro) {
		return vaiTro.size() == 1 && List.copyOf(vaiTro).get(0) == VaiTro.CU_DAN;
	}

	private static ApiException cam() {
		return new ApiException(HttpStatus.FORBIDDEN, ErrorCodes.FORBIDDEN,
				"Bạn không có quyền thực hiện thao tác này");
	}

}
