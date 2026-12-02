package vn.edu.hust.chungcu.bieuphi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.dto.VaiTro;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.bieuphi.dto.PhienBanBieuPhiResponse;
import vn.edu.hust.chungcu.bieuphi.repository.BacGiaDong;
import vn.edu.hust.chungcu.bieuphi.repository.BieuPhiDong;

/** Nhãn trạng thái, {@code coTheHuy} và lọc theo góc nhìn (spec 0023, AC-3). */
class HienThiBieuPhiTest {

	private static final ThoiDiem T = new ThoiDiem(Instant.parse("2026-12-15T03:00:00Z"), LocalDate.of(2026, 12, 15),
			YearMonth.of(2026, 12));

	private final CuTruDinhDanhService dinhDanh = mock(CuTruDinhDanhService.class);

	private final HienThiBieuPhi hienThi = new HienThiBieuPhi(this.dinhDanh);

	private static BieuPhiDong dong(String ma, String ngay, String trangThai) {
		boolean huy = BieuPhiDong.DA_HUY.equals(trangThai);
		return new BieuPhiDong(ma, "Phí quản lý", null, "Phí quản lý", "m²", LocalDate.parse(ngay), 8000L, "Căn cứ",
				trangThai, Instant.parse("2026-01-01T00:00:00Z"), "KT00000001", huy ? "Nhập nhầm" : null,
				huy ? Instant.parse("2026-11-25T03:00:00Z") : null, huy ? "KT00000002" : null);
	}

	private HienThiBieuPhi.NguCanh canh(Set<VaiTro> vaiTro, Set<String> maDang, BieuPhiDong... dong) {
		return this.hienThi.nguCanh(new PhamViTruyCap("ND1", vaiTro, List.of(), List.of()), T, maDang, List.of(dong));
	}

	@Test
	void nhanTrangThaiTheoThoiGian() {
		BieuPhiDong hetHieuLuc = dong("BP00000001", "2026-01-01", "Đã ban hành");
		BieuPhiDong dang = dong("BP00000002", "2026-12-01", "Đã ban hành");
		BieuPhiDong sap = dong("BP00000003", "2027-01-01", "Đã ban hành");
		BieuPhiDong huy = dong("BP00000004", "2027-02-01", "Đã hủy");
		HienThiBieuPhi.NguCanh c = canh(Set.of(VaiTro.KE_TOAN), Set.of("BP00000002"), hetHieuLuc, dang, sap, huy);
		assertThat(HienThiBieuPhi.nhan(hetHieuLuc, c)).isEqualTo("Hết hiệu lực");
		assertThat(HienThiBieuPhi.nhan(dang, c)).isEqualTo("Đang áp dụng");
		assertThat(HienThiBieuPhi.nhan(sap, c)).isEqualTo("Sắp áp dụng");
		assertThat(HienThiBieuPhi.nhan(huy, c)).isEqualTo("Đã hủy");
	}

	@Test
	void bangHomNayNgayMotLaDangApDungKhongPhaiSap() {
		// Hôm nay là ngày 1: bản bắt đầu hôm nay là bản áp dụng của tháng, không "sắp"
		ThoiDiem ngayMot = new ThoiDiem(Instant.parse("2027-01-01T03:00:00Z"), LocalDate.of(2027, 1, 1),
				YearMonth.of(2027, 1));
		BieuPhiDong homNay = dong("BP00000005", "2027-01-01", "Đã ban hành");
		HienThiBieuPhi.NguCanh c = new HienThiBieuPhi.NguCanh(ngayMot, true, true, Set.of(), Map.of());
		assertThat(HienThiBieuPhi.nhan(homNay, c)).isEqualTo("Hết hiệu lực");
		c = new HienThiBieuPhi.NguCanh(ngayMot, true, true, Set.of("BP00000005"), Map.of());
		assertThat(HienThiBieuPhi.nhan(homNay, c)).isEqualTo("Đang áp dụng");
	}

	@Test
	void keToanChiHuyDuocBanTuThangHienTaiTroDi() {
		BieuPhiDong thangTruoc = dong("BP00000001", "2026-11-01", "Đã ban hành");
		BieuPhiDong thangNay = dong("BP00000002", "2026-12-01", "Đã ban hành");
		BieuPhiDong daHuy = dong("BP00000003", "2027-02-01", "Đã hủy");
		HienThiBieuPhi.NguCanh keToan = canh(Set.of(VaiTro.KE_TOAN), Set.of(), thangTruoc, thangNay, daHuy);
		assertThat(this.hienThi.dung(thangTruoc, List.of(), keToan).coTheHuy()).isFalse();
		assertThat(this.hienThi.dung(thangNay, List.of(), keToan).coTheHuy()).isTrue();
		assertThat(this.hienThi.dung(daHuy, List.of(), keToan).coTheHuy()).isFalse();
		HienThiBieuPhi.NguCanh bql = canh(Set.of(VaiTro.BAN_QUAN_LY), Set.of(), thangNay);
		assertThat(this.hienThi.dung(thangNay, List.of(), bql).coTheHuy()).isFalse();
	}

	@Test
	void gocNhinKhacNhanVienTaiChinhKhongThayNguoiThucHienVaKhongGoiTraTenNguoi() {
		BieuPhiDong daHuy = dong("BP00000003", "2027-02-01", "Đã hủy");
		for (VaiTro vaiTro : List.of(VaiTro.BAN_QUAN_TRI, VaiTro.CU_DAN)) {
			HienThiBieuPhi.NguCanh c = canh(Set.of(vaiTro), Set.of(), daHuy);
			PhienBanBieuPhiResponse r = this.hienThi.dung(daHuy, List.of(), c);
			assertThat(r.maKeToanBanHanh()).isNull();
			assertThat(r.hoTenNguoiBanHanh()).isNull();
			assertThat(r.lyDoHuy()).isNull();
			assertThat(r.huyLuc()).isNull();
			assertThat(r.hoTenNguoiHuy()).isNull();
			assertThat(r.canCu()).isEqualTo("Căn cứ");
		}
		// Tập mã rỗng vẫn đi qua service (service tự bỏ qua truy vấn khi rỗng)
		verify(this.dinhDanh, times(2)).hoTenKeToanTheoMa(Set.of());
	}

	@Test
	void nhanVienTaiChinhThayDuTruongVaHoTenNullKhiKhongTimRaTen() {
		BieuPhiDong daHuy = dong("BP00000003", "2027-02-01", "Đã hủy");
		when(this.dinhDanh.hoTenKeToanTheoMa(Set.of("KT00000001", "KT00000002")))
			.thenReturn(Map.of("KT00000001", "Phạm Kế Toán"));
		HienThiBieuPhi.NguCanh c = canh(Set.of(VaiTro.BAN_QUAN_LY), Set.of(), daHuy);
		PhienBanBieuPhiResponse r = this.hienThi.dung(daHuy, List.of(), c);
		assertThat(r.maKeToanBanHanh()).isEqualTo("KT00000001");
		assertThat(r.hoTenNguoiBanHanh()).isEqualTo("Phạm Kế Toán");
		assertThat(r.lyDoHuy()).isEqualTo("Nhập nhầm");
		assertThat(r.hoTenNguoiHuy()).isNull();
		assertThat(r.trangThai()).isEqualTo("Đã hủy");
	}

	@Test
	void bacGiaTinhTuMucTuNguongBacTruoc() {
		List<BacGiaDong> bac = List.of(new BacGiaDong("BP1", 1, 50, 1900), new BacGiaDong("BP1", 2, 100, 2000),
				new BacGiaDong("BP1", 3, null, 2300));
		assertThat(HienThiBieuPhi.bacGia(bac)).extracting("tuMuc", "denMuc", "donGia")
			.containsExactly(org.assertj.core.groups.Tuple.tuple(0L, 50, 1900L),
					org.assertj.core.groups.Tuple.tuple(50L, 100, 2000L),
					org.assertj.core.groups.Tuple.tuple(100L, null, 2300L));
		assertThat(HienThiBieuPhi.bacGia(List.of(new BacGiaDong("BP1", 1, null, 9000)))).extracting("tuMuc")
			.containsExactly(0L);
	}

	@Test
	void thangHieuLucLayTuNgayHieuLuc() {
		BieuPhiDong d = dong("BP00000001", "2027-03-01", "Đã ban hành");
		PhienBanBieuPhiResponse r = this.hienThi.dung(d, List.of(), canh(Set.of(VaiTro.CU_DAN), Set.of(), d));
		assertThat(r.thangHieuLuc()).isEqualTo("2027-03");
		assertThat(r.donGia()).isEqualTo(8000L);
	}

}
