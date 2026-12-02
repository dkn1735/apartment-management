package vn.edu.hust.chungcu.thongbaophi.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.chiso.dto.DongTongHop;

/** Chia bậc điện, nước (spec 0024, AC-7). */
class DongPhiDienNuocTest {

	private static DongTongHop dong(String luong) {
		return DuLieuThu.dong("A-0101", "Điện", "Đủ số", luong, false,
				DuLieuThu.doan("DH1", "BAN_GHI", "BG1", "Hợp lệ", luong));
	}

	private static List<String> tom(List<DongPhi> dong) {
		return dong.stream().map(d -> d.bac() + ":" + d.soLuong().toPlainString() + "x" + d.thanhTien()).toList();
	}

	@Test
	void bacTinhTrenTongLuongCuaCan() {
		List<DongPhi> dong = DongPhiDienNuoc.chia(DuLieuThu.dien(true), dong("180"));
		assertThat(tom(dong)).containsExactly("1:50x50000", "2:50x100000", "3:80x240000");
		assertThat(dong.get(0).tenKhoanMuc()).isEqualTo("Điện sinh hoạt bậc 1");
		assertThat(dong).extracting(DongPhi::maBieuPhi).containsOnly("BPDIEN");
	}

	@Test
	void luongDungBangNguongBacKhongSinhBacTiepTheo() {
		assertThat(tom(DongPhiDienNuoc.chia(DuLieuThu.dien(true), dong("50")))).containsExactly("1:50x50000");
		assertThat(tom(DongPhiDienNuoc.chia(DuLieuThu.dien(true), dong("100")))).containsExactly("1:50x50000",
				"2:50x100000");
		assertThat(tom(DongPhiDienNuoc.chia(DuLieuThu.dien(true), dong("100.01")))).containsExactly("1:50x50000",
				"2:50x100000", "3:0.01x30");
	}

	@Test
	void lamTronNuaLenTungDong() {
		// 0,5 kWh x 1.000 = 500; 50,5 kWh: bậc 2 là 0,5 x 2.000 = 1.000; 0,25 x 1.500 =
		// 375
		assertThat(DongPhiDienNuoc.lamTron(new BigDecimal("0.5"))).isEqualByComparingTo("1");
		assertThat(DongPhiDienNuoc.lamTron(new BigDecimal("1234.5"))).isEqualByComparingTo("1235");
		assertThat(DongPhiDienNuoc.lamTron(new BigDecimal("1234.49"))).isEqualByComparingTo("1234");
		List<DongPhi> mot = DongPhiDienNuoc.chia(DuLieuThu.dien(false), dong("0.33"));
		assertThat(mot).singleElement().satisfies(d -> assertThat(d.thanhTien()).isEqualByComparingTo("495"));
		List<DongPhi> le = DongPhiDienNuoc.chia(DuLieuThu.dien(false), dong("0.51"));
		assertThat(le).singleElement().satisfies(d -> assertThat(d.thanhTien()).isEqualByComparingTo("765"));
	}

	@Test
	void motBacGiuTenGocVaVanLuuBacMot() {
		List<DongPhi> dong = DongPhiDienNuoc.chia(DuLieuThu.dien(false), dong("200"));
		assertThat(dong).singleElement().satisfies(d -> {
			assertThat(d.tenKhoanMuc()).isEqualTo("Điện sinh hoạt");
			assertThat(d.bac()).isEqualTo(1);
			assertThat(d.thanhTien()).isEqualByComparingTo("300000");
		});
	}

	@Test
	void luongKhongCoDungMotDongBacMotThanhTienKhong() {
		List<DongPhi> dong = DongPhiDienNuoc.chia(DuLieuThu.dien(true), dong("0"));
		assertThat(dong).singleElement().satisfies(d -> {
			assertThat(d.bac()).isEqualTo(1);
			assertThat(d.soLuong()).isEqualByComparingTo("0");
			assertThat(d.donGia()).isEqualByComparingTo("1000");
			assertThat(d.thanhTien()).isEqualByComparingTo("0");
			assertThat(d.tenKhoanMuc()).isEqualTo("Điện sinh hoạt bậc 1");
		});
	}

	@Test
	void ghiChuChiODongDauTheoTinhTrang() {
		DongTongHop chuaGhi = DuLieuThu.dong("A-0101", "Điện", "Chưa ghi", "0", false);
		assertThat(DongPhiDienNuoc.chia(DuLieuThu.dien(true), chuaGhi)).extracting(DongPhi::ghiChu)
			.containsExactly(DongPhiDienNuoc.GHI_CHU_CHUA_DU);
		DongTongHop khongDocDuoc = DuLieuThu.dong("A-0101", "Điện", "Không ghi được", "120", false,
				DuLieuThu.doan("DH1", "DOAN_NGUNG", null, "Không đọc được", null),
				DuLieuThu.doan("DH2", "BAN_GHI", "BG2", "Hợp lệ", "120"));
		assertThat(DongPhiDienNuoc.chia(DuLieuThu.dien(true), khongDocDuoc)).extracting(DongPhi::ghiChu)
			.containsExactly(DongPhiDienNuoc.GHI_CHU_KHONG_DOC_DUOC, null, null);
		assertThat(DongPhiDienNuoc.chia(DuLieuThu.dien(true), dong("10"))).extracting(DongPhi::ghiChu)
			.containsExactly((String) null);
	}

}
