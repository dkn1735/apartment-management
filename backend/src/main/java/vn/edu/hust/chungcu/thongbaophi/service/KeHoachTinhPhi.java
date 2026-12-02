package vn.edu.hust.chungcu.thongbaophi.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import vn.edu.hust.chungcu.bieuphi.dto.BangGiaThang;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanApDung;
import vn.edu.hust.chungcu.canho.dto.CanHoTinhPhi;
import vn.edu.hust.chungcu.chiso.dto.DoanTieuThu;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;
import vn.edu.hust.chungcu.thongbaophi.dto.CanBoQua;
import vn.edu.hust.chungcu.thongbaophi.dto.LyDoBoQua;

/**
 * Kế hoạch tính phí của một kỳ: căn bị bỏ qua, khoản thiếu giá và bản nháp từng căn (spec
 * 0024, AC-2 tới AC-9). Hàm thuần, không chạm DB; kiểm tra và chạy thật dùng chung lớp
 * này nên không bao giờ lệch nhau.
 */
final class KeHoachTinhPhi {

	/** Một đoạn tiêu thụ hợp lệ đã dùng để lập phí (AC-9). */
	record DoanTinh(String maDongHo, String nguon, String maBanGhi, BigDecimal luong) {
	}

	/** Bản nháp của một căn được tính. */
	record BanNhap(String maCanHo, List<DongPhi> dong, List<DoanTinh> doan, BigDecimal tong) {

		boolean coGhiChu() {
			return this.dong.stream().anyMatch(d -> d.ghiChu() != null);
		}

	}

	record KetQua(int soCanCanLap, List<CanBoQua> canBoQua, List<KhoanBieuPhi> khoanThieuGia, List<BanNhap> banNhap) {

		int soCoGhiChu() {
			return (int) this.banNhap.stream().filter(BanNhap::coGhiChu).count();
		}

	}

	private KeHoachTinhPhi() {
	}

	static KetQua lap(NguonTinhPhi nguon) {
		Map<String, List<DongTongHop>> chiSoTheoCan = nguon.chiSo()
			.stream()
			.collect(Collectors.groupingBy(DongTongHop::maCanHo));
		List<CanBoQua> canBoQua = new ArrayList<>();
		List<CanHoTinhPhi> duocTinh = new ArrayList<>();
		int soCanCanLap = 0;
		for (CanHoTinhPhi can : nguon.canHo().stream().sorted(Comparator.comparing(CanHoTinhPhi::maCanHo)).toList()) {
			if (GiaTriTinhPhi.TRONG.equals(can.trangThaiSuDung())) {
				continue;
			}
			soCanCanLap++;
			LyDoBoQua lyDo = lyDo(can.maCanHo(), nguon.canDaPhatHanh(),
					chiSoTheoCan.getOrDefault(can.maCanHo(), List.of()));
			if (lyDo != null) {
				canBoQua.add(new CanBoQua(can.maCanHo(), can.maToaNha(), lyDo));
			}
			else {
				duocTinh.add(can);
			}
		}
		List<KhoanBieuPhi> thieu = khoanThieuGia(duocTinh, chiSoTheoCan, nguon);
		List<BanNhap> banNhap = duocTinh.stream()
			.map(can -> banNhap(can, chiSoTheoCan.getOrDefault(can.maCanHo(), List.of()),
					nguon.xeTheoCan().getOrDefault(can.maCanHo(), Map.of()), nguon.gia()))
			.toList();
		return new KetQua(soCanCanLap, canBoQua, thieu, banNhap);
	}

	/**
	 * Lý do đầu tiên khớp theo thứ tự của {@link LyDoBoQua}; không khớp thì {@code null}.
	 */
	private static LyDoBoQua lyDo(String maCanHo, Set<String> canDaPhatHanh, List<DongTongHop> dong) {
		if (canDaPhatHanh.contains(maCanHo)) {
			return LyDoBoQua.DA_PHAT_HANH;
		}
		if (dong.stream().anyMatch(d -> GiaTriTinhPhi.CHO_XAC_MINH.equals(d.tinhTrang()))) {
			return LyDoBoQua.CHO_XAC_MINH;
		}
		return dong.stream().anyMatch(DongTongHop::coTheTinhLai) ? LyDoBoQua.CO_THE_TINH_LAI : null;
	}

	/** Khoản cần giá mà phiên bản giá của kỳ vắng, theo thứ tự {@link KhoanBieuPhi}. */
	private static List<KhoanBieuPhi> khoanThieuGia(List<CanHoTinhPhi> duocTinh, Map<String, List<DongTongHop>> chiSo,
			NguonTinhPhi nguon) {
		Set<KhoanBieuPhi> can = EnumSet.noneOf(KhoanBieuPhi.class);
		if (!duocTinh.isEmpty()) {
			can.add(KhoanBieuPhi.PHI_QUAN_LY);
		}
		for (CanHoTinhPhi c : duocTinh) {
			for (DongTongHop d : chiSo.getOrDefault(c.maCanHo(), List.of())) {
				khoanCuaLoai(d.loaiDongHo()).ifPresent(can::add);
			}
			nguon.xeTheoCan()
				.getOrDefault(c.maCanHo(), Map.of())
				.forEach((loai,
						soXe) -> KhoanBieuPhi.tu(GiaTriTinhPhi.GUI_XE, loai).filter(k -> soXe > 0).ifPresent(can::add));
		}
		return can.stream().filter(k -> !nguon.gia().giaTheoKhoan().containsKey(k)).toList();
	}

	private static java.util.Optional<KhoanBieuPhi> khoanCuaLoai(String loaiDongHo) {
		return KhoanBieuPhi.tu(loaiDongHo, null).filter(KhoanBieuPhi::theoBacGia);
	}

	private static BanNhap banNhap(CanHoTinhPhi can, List<DongTongHop> chiSo, Map<String, Integer> xe,
			BangGiaThang gia) {
		List<DongPhi> dong = new ArrayList<>();
		for (KhoanBieuPhi khoan : KhoanBieuPhi.values()) {
			PhienBanApDung g = gia.giaTheoKhoan().get(khoan);
			if (g == null) {
				continue;
			}
			if (khoan == KhoanBieuPhi.PHI_QUAN_LY) {
				dong.add(donGia(g, can.dienTich()));
			}
			else if (khoan.theoBacGia()) {
				chiSo.stream()
					.filter(d -> d.loaiDongHo().equals(khoan.loaiDichVu()))
					.findFirst()
					.ifPresent(d -> dong.addAll(DongPhiDienNuoc.chia(g, d)));
			}
			else if (xe.getOrDefault(khoan.loaiPhuongTien(), 0) > 0) {
				dong.add(donGia(g, BigDecimal.valueOf(xe.get(khoan.loaiPhuongTien()))));
			}
		}
		List<DongPhi> xep = new ArrayList<>();
		for (int i = 0; i < dong.size(); i++) {
			xep.add(dong.get(i).datThuTu(i + 1));
		}
		BigDecimal tong = xep.stream().map(DongPhi::thanhTien).reduce(BigDecimal.ZERO, BigDecimal::add);
		return new BanNhap(can.maCanHo(), xep, doan(chiSo), tong);
	}

	/** Phí quản lý và phí gửi xe: số lượng nhân đơn giá (AC-5, AC-6). */
	private static DongPhi donGia(PhienBanApDung g, BigDecimal soLuong) {
		BigDecimal gia = BigDecimal.valueOf(g.donGia());
		return new DongPhi(g.khoan(), null, g.tenBieuPhi(), soLuong, gia,
				DongPhiDienNuoc.lamTron(soLuong.multiply(gia)), null, g.maBieuPhi(), 0);
	}

	private static List<DoanTinh> doan(List<DongTongHop> chiSo) {
		return chiSo.stream()
			.flatMap(d -> d.doan().stream())
			.filter(d -> GiaTriTinhPhi.HOP_LE.equals(d.tinhTrang()))
			.map(KeHoachTinhPhi::doanTinh)
			.toList();
	}

	private static DoanTinh doanTinh(DoanTieuThu d) {
		return new DoanTinh(d.maDongHo(), d.nguon(), d.maBanGhi(), d.luongTieuThu());
	}

}
