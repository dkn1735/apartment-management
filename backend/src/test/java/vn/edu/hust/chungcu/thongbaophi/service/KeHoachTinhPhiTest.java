package vn.edu.hust.chungcu.thongbaophi.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.bieuphi.dto.BangGiaThang;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanApDung;
import vn.edu.hust.chungcu.canho.dto.CanHoTinhPhi;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;
import vn.edu.hust.chungcu.thongbaophi.dto.LyDoBoQua;

/** Kế hoạch tính phí với dữ liệu giả (spec 0024, AC-2 tới AC-9). */
class KeHoachTinhPhiTest {

	private static final YearMonth KY = YearMonth.of(2026, 10);

	private static CanHoTinhPhi can(String ma, String dienTich, String trangThai) {
		return new CanHoTinhPhi(ma, "A", new BigDecimal(dienTich), trangThai);
	}

	private static BangGiaThang giaDayDu() {
		Map<KhoanBieuPhi, PhienBanApDung> gia = new EnumMap<>(KhoanBieuPhi.class);
		gia.put(KhoanBieuPhi.PHI_QUAN_LY, DuLieuThu.donGia(KhoanBieuPhi.PHI_QUAN_LY, 10_000));
		gia.put(KhoanBieuPhi.GUI_XE_MAY, DuLieuThu.donGia(KhoanBieuPhi.GUI_XE_MAY, 100_000));
		gia.put(KhoanBieuPhi.GUI_XE_DAP, DuLieuThu.donGia(KhoanBieuPhi.GUI_XE_DAP, 0));
		gia.put(KhoanBieuPhi.DIEN, DuLieuThu.dien(true));
		return new BangGiaThang(KY, gia);
	}

	private static NguonTinhPhi nguon(List<CanHoTinhPhi> can, Set<String> daPhatHanh, List<DongTongHop> chiSo,
			BangGiaThang gia, Map<String, Map<String, Integer>> xe) {
		return new NguonTinhPhi(KY, can, daPhatHanh, chiSo, gia, xe);
	}

	@Test
	void phiQuanLyLamTronVaThuTuTheoKhoan() {
		KeHoachTinhPhi.KetQua kq = KeHoachTinhPhi.lap(nguon(List.of(can("A-0101", "70.55", "Đang sử dụng")), Set.of(),
				List.of(DuLieuThu.dong("A-0101", "Điện", "Đủ số", "60", false,
						DuLieuThu.doan("DH1", "BAN_GHI", "BG1", "Hợp lệ", "60"))),
				giaDayDu(), Map.of("A-0101", Map.of("Xe máy", 2, "Xe đạp", 1))));

		assertThat(kq.khoanThieuGia()).isEmpty();
		KeHoachTinhPhi.BanNhap b = kq.banNhap().get(0);
		assertThat(b.dong()).extracting(DongPhi::khoan)
			.containsExactly(KhoanBieuPhi.PHI_QUAN_LY, KhoanBieuPhi.GUI_XE_MAY, KhoanBieuPhi.GUI_XE_DAP,
					KhoanBieuPhi.DIEN, KhoanBieuPhi.DIEN);
		assertThat(b.dong()).extracting(DongPhi::thuTu).containsExactly(1, 2, 3, 4, 5);
		// 70,55 x 10.000 = 705.500; 2 xe máy 200.000; xe đạp 0; điện 50 x 1.000 + 10 x
		// 2.000
		assertThat(b.dong()).extracting(d -> d.thanhTien().intValue())
			.containsExactly(705_500, 200_000, 0, 50_000, 20_000);
		assertThat(b.tong()).isEqualByComparingTo("975500");
		assertThat(b.doan()).singleElement().satisfies(d -> assertThat(d.maDongHo()).isEqualTo("DH1"));
		assertThat(b.coGhiChu()).isFalse();
	}

	@Test
	void lyDoBoQuaTheoDungThuTuUuTien() {
		List<CanHoTinhPhi> can = List.of(can("A-0101", "50", "Đang sử dụng"), can("A-0102", "50", "Đang sử dụng"),
				can("A-0103", "50", "Đang sử dụng"), can("A-0104", "50", "Đang sử dụng"), can("A-0105", "50", "Trống"));
		List<DongTongHop> chiSo = List.of(DuLieuThu.dong("A-0101", "Điện", "Chờ xác minh", "0", true),
				DuLieuThu.dong("A-0102", "Điện", "Đủ số", "5", true),
				DuLieuThu.dong("A-0103", "Điện", "Chờ xác minh", "0", false),
				DuLieuThu.dong("A-0105", "Điện", "Chờ xác minh", "0", false));
		KeHoachTinhPhi.KetQua kq = KeHoachTinhPhi.lap(nguon(can, Set.of("A-0101"), chiSo, giaDayDu(), Map.of()));

		assertThat(kq.soCanCanLap()).isEqualTo(4);
		assertThat(kq.canBoQua()).extracting(c -> c.maCanHo() + ":" + c.lyDo())
			.containsExactly("A-0101:" + LyDoBoQua.DA_PHAT_HANH, "A-0102:" + LyDoBoQua.CO_THE_TINH_LAI,
					"A-0103:" + LyDoBoQua.CHO_XAC_MINH);
		assertThat(kq.banNhap()).extracting(KeHoachTinhPhi.BanNhap::maCanHo).containsExactly("A-0104");
	}

	@Test
	void khoanCanGiaChiKhiCoCanDuocTinhCan() {
		List<CanHoTinhPhi> can = List.of(can("A-0101", "50", "Đang sử dụng"));
		BangGiaThang chiCoPhiQuanLy = new BangGiaThang(KY,
				Map.of(KhoanBieuPhi.PHI_QUAN_LY, DuLieuThu.donGia(KhoanBieuPhi.PHI_QUAN_LY, 1)));
		assertThat(KeHoachTinhPhi.lap(nguon(can, Set.of(), List.of(), chiCoPhiQuanLy, Map.of())).khoanThieuGia())
			.isEmpty();
		KeHoachTinhPhi.KetQua thieu = KeHoachTinhPhi.lap(nguon(can, Set.of(),
				List.of(DuLieuThu.dong("A-0101", "Điện", "Chưa ghi", "0", false),
						DuLieuThu.dong("A-0101", "Nước", "Chưa ghi", "0", false)),
				chiCoPhiQuanLy, Map.of("A-0101", Map.of("Ô tô", 1, "Xe máy", 0, "Xe đạp", 2))));
		assertThat(thieu.khoanThieuGia()).containsExactly(KhoanBieuPhi.GUI_XE_O_TO, KhoanBieuPhi.GUI_XE_DAP,
				KhoanBieuPhi.DIEN, KhoanBieuPhi.NUOC);
		// Không căn nào được tính thì không cần giá nào
		KeHoachTinhPhi.KetQua rong = KeHoachTinhPhi
			.lap(nguon(can, Set.of("A-0101"), List.of(), new BangGiaThang(KY, Map.of()), Map.of()));
		assertThat(rong.khoanThieuGia()).isEmpty();
		assertThat(rong.banNhap()).isEmpty();
	}

	@Test
	void canKhongCoDongHoKhongCoDongDienNuoc() {
		KeHoachTinhPhi.KetQua kq = KeHoachTinhPhi
			.lap(nguon(List.of(can("A-0101", "50", "Đang sử dụng")), Set.of(), List.of(), giaDayDu(), Map.of()));
		assertThat(kq.banNhap().get(0).dong()).extracting(DongPhi::khoan).containsExactly(KhoanBieuPhi.PHI_QUAN_LY);
	}

	@Test
	void soCoGhiChuDemBanNhapCoDongGhiChu() {
		DongTongHop chuaGhi = DuLieuThu.dong("A-0101", "Điện", "Chưa ghi", "0", false);
		KeHoachTinhPhi.KetQua kq = KeHoachTinhPhi
			.lap(nguon(List.of(can("A-0101", "50", "Đang sử dụng"), can("A-0102", "50", "Đang sử dụng")), Set.of(),
					List.of(chuaGhi), giaDayDu(), Map.of()));
		assertThat(kq.soCoGhiChu()).isEqualTo(1);
	}

}
