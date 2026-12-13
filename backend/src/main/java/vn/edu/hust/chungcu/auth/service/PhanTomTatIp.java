package vn.edu.hust.chungcu.auth.service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import vn.edu.hust.chungcu.auth.dto.LoaiChanIp;
import vn.edu.hust.chungcu.auth.repository.HangChoCanhBaoIpRepository.DongCho;
import vn.edu.hust.chungcu.auth.repository.MucCanhBaoIp;

/**
 * Số liệu của một phần trong thư tóm tắt cảnh báo IP (spec 0037, AC-7): một mức, dựng từ
 * các dòng chờ vừa gom của mức đó.
 *
 * @param soIpKhac số IP của phần trừ số IP tiêu biểu, 0 khi không có IP nào bị lược
 */
public record PhanTomTatIp(MucCanhBaoIp muc, int soIpDangNhap, int soIpQuenMatKhau, long tongLanBo, Instant tu,
		Instant den, List<IpTieuBieu> tieuBieu, int soIpKhac) {

	/** Số IP tiêu biểu liệt kê trong thư. */
	static final int SO_TIEU_BIEU = 5;

	/** Một IP trong danh sách tiêu biểu. */
	public record IpTieuBieu(LoaiChanIp loai, String khoaIp, int soLanBo) {
	}

	private static final Comparator<DongCho> THU_TU = Comparator.comparingInt(DongCho::soLanBo)
		.reversed()
		.thenComparing(Comparator.comparing(DongCho::boCuoiLuc).reversed())
		.thenComparing(DongCho::khoaIp)
		.thenComparing(DongCho::loai);

	/**
	 * Dựng phần của {@code muc} từ các dòng gom; không có dòng nào của mức đó thì trả
	 * {@code null}.
	 */
	static PhanTomTatIp tu(MucCanhBaoIp muc, List<DongCho> dong) {
		List<DongCho> cuaMuc = dong.stream().filter((d) -> d.muc() == muc).sorted(THU_TU).toList();
		if (cuaMuc.isEmpty()) {
			return null;
		}
		int dangNhap = (int) cuaMuc.stream().filter((d) -> d.loai() == LoaiChanIp.DANG_NHAP).count();
		long tong = cuaMuc.stream().mapToLong(DongCho::soLanBo).sum();
		Instant dau = cuaMuc.stream().map(DongCho::boDauLuc).min(Comparator.naturalOrder()).orElseThrow();
		Instant cuoi = cuaMuc.stream().map(DongCho::boCuoiLuc).max(Comparator.naturalOrder()).orElseThrow();
		List<IpTieuBieu> tieuBieu = cuaMuc.stream()
			.limit(SO_TIEU_BIEU)
			.map((d) -> new IpTieuBieu(d.loai(), d.khoaIp(), d.soLanBo()))
			.toList();
		return new PhanTomTatIp(muc, dangNhap, cuaMuc.size() - dangNhap, tong, dau, cuoi, tieuBieu,
				Math.max(0, cuaMuc.size() - SO_TIEU_BIEU));
	}

	/** Số IP của phần: một IP bị bỏ ở cả hai loại được tính hai lần. */
	public int tongSoIp() {
		return this.soIpDangNhap + this.soIpQuenMatKhau;
	}

}
