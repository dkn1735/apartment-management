package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Định dạng số trong thông báo lỗi theo kiểu Việt Nam (spec 0018, AC-5). */
class SoKieuVietTest {

	// covers: AC-5
	@Test
	void dinhDangSoNguyenNhoVaLonCoDauChamHangNghin() {
		assertThat(SoKieuViet.in(BigDecimal.ZERO)).isEqualTo("0");
		assertThat(SoKieuViet.in(new BigDecimal("31"))).isEqualTo("31");
		assertThat(SoKieuViet.in(new BigDecimal("1000"))).isEqualTo("1.000");
		assertThat(SoKieuViet.in(new BigDecimal("1234567"))).isEqualTo("1.234.567");
	}

	// covers: AC-5
	@Test
	void dinhDangSoThapPhanDungDauPhayVaBoSoKhongThua() {
		assertThat(SoKieuViet.in(new BigDecimal("1234.5"))).isEqualTo("1.234,5");
		assertThat(SoKieuViet.in(new BigDecimal("10.33"))).isEqualTo("10,33");
		assertThat(SoKieuViet.in(new BigDecimal("100.00"))).isEqualTo("100");
		assertThat(SoKieuViet.in(new BigDecimal("10.50"))).isEqualTo("10,5");
	}

}
