package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoGhi;

/** Tính toán diff chi tiết nhật ký khi sửa chỉ số (spec 0018, AC-8, AC-12). */
class ChiTietSuaChiSoTest {

	private static final Instant LUC = Instant.parse("2026-11-16T01:00:00Z");

	// covers: AC-8
	@Test
	void cungSoSoTheoGiaTriKhongTheoScaleVaXuLyNull() {
		assertThat(ChiTietSuaChiSo.cungSo(null, null)).isTrue();
		assertThat(ChiTietSuaChiSo.cungSo(null, BigDecimal.ZERO)).isFalse();
		assertThat(ChiTietSuaChiSo.cungSo(BigDecimal.ZERO, null)).isFalse();
		assertThat(ChiTietSuaChiSo.cungSo(new BigDecimal("120"), new BigDecimal("120.00"))).isTrue();
		assertThat(ChiTietSuaChiSo.cungSo(new BigDecimal("120.00"), new BigDecimal("120.01"))).isFalse();
	}

	// covers: AC-12
	@Test
	void giuaChiGhiCacTruongThayDoiVaBoQuaTruongGiongNhau() {
		BanGhiChiSoDong cu = new BanGhiChiSoDong("BG00000001", "DH00000001", "KT00000001", "2026-11",
				new BigDecimal("100"), new BigDecimal("120"), new BigDecimal("20"), "Đã ghi nhận", false, null, null,
				LUC, null, null, null, null, null, null, null, null, null, null, null, null);
		BanGhiChiSoGhi.GiaTri moi = new BanGhiChiSoGhi.GiaTri(new BigDecimal("120.00"), new BigDecimal("20.00"),
				"Đã ghi nhận", false, "Đọc lại", null);

		ChiTietSuaChiSo ketQua = ChiTietSuaChiSo.giua(cu, moi, "Bổ sung ghi chú");

		assertThat(ketQua.maDongHo()).isEqualTo("DH00000001");
		assertThat(ketQua.kyGhiChiSo()).isEqualTo("2026-11");
		assertThat(ketQua.lyDo()).isEqualTo("Bổ sung ghi chú");
		assertThat(ketQua.chiSoHienTai()).isNull();
		assertThat(ketQua.luongTieuThu()).isNull();
		assertThat(ketQua.trangThaiGhi()).isNull();
		assertThat(ketQua.tangBatThuong()).isNull();
		assertThat(ketQua.ghiChu().cu()).isNull();
		assertThat(ketQua.ghiChu().moi()).isEqualTo("Đọc lại");
	}

	// covers: AC-12
	@Test
	void giuaGhiDayDuCuMoiKhiChuyenTuBinhThuongSangChoXacMinh() {
		BanGhiChiSoDong cu = new BanGhiChiSoDong("BG00000001", "DH00000001", "KT00000001", "2026-11",
				new BigDecimal("100"), new BigDecimal("150"), new BigDecimal("50"), "Đã ghi nhận", true, "Tăng", null,
				LUC, null, null, null, null, null, null, null, null, null, null, null, null);
		BanGhiChiSoGhi.GiaTri moi = new BanGhiChiSoGhi.GiaTri(new BigDecimal("90"), null, "Chờ xác minh ngoại lệ",
				false, "Quay vòng", null);

		ChiTietSuaChiSo ketQua = ChiTietSuaChiSo.giua(cu, moi, "Nhập nhầm");

		assertThat(ketQua.chiSoHienTai().cu()).isEqualByComparingTo("150");
		assertThat(ketQua.chiSoHienTai().moi()).isEqualByComparingTo("90");
		assertThat(ketQua.luongTieuThu().cu()).isEqualByComparingTo("50");
		assertThat(ketQua.luongTieuThu().moi()).isNull();
		assertThat(ketQua.trangThaiGhi().cu()).isEqualTo("Đã ghi nhận");
		assertThat(ketQua.trangThaiGhi().moi()).isEqualTo("Chờ xác minh ngoại lệ");
		assertThat(ketQua.tangBatThuong().cu()).isTrue();
		assertThat(ketQua.tangBatThuong().moi()).isFalse();
		assertThat(ketQua.ghiChu().cu()).isEqualTo("Tăng");
		assertThat(ketQua.ghiChu().moi()).isEqualTo("Quay vòng");
	}

}
