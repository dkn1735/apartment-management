package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Phân loại số đọc (spec 0018, Thuật ngữ). */
class PhanLoaiChiSoTest {

	@Test
	void nhoHonKyTruocLaGiamVaKhongTinhTieuThu() {
		PhanLoaiChiSo.KetQua kq = cua("99.99", "100", "10");
		assertThat(kq.loai()).isEqualTo(PhanLoaiChiSo.Loai.GIAM);
		assertThat(kq.trangThaiGhi()).isEqualTo("Chờ xác minh ngoại lệ");
		assertThat(kq.luongTieuThu()).isNull();
		assertThat(kq.tangBatThuong()).isFalse();
		assertThat(kq.batThuong()).isTrue();
	}

	@Test
	void dungBaLanMucSoSanhVanBinhThuongHonMotXuLaTangVot() {
		PhanLoaiChiSo.KetQua dung = cua("130.99", "100.00", "10.33");
		assertThat(dung.loai()).isEqualTo(PhanLoaiChiSo.Loai.BINH_THUONG);
		assertThat(dung.luongTieuThu()).isEqualByComparingTo("30.99");

		PhanLoaiChiSo.KetQua hon = cua("131.00", "100.00", "10.33");
		assertThat(hon.loai()).isEqualTo(PhanLoaiChiSo.Loai.TANG_VOT);
		assertThat(hon.trangThaiGhi()).isEqualTo("Đã ghi nhận");
		assertThat(hon.tangBatThuong()).isTrue();
		assertThat(hon.luongTieuThu()).isEqualByComparingTo("31");
	}

	@Test
	void khongCoLichSuHoacTrungBinhBangKhongThiKhongTangVot() {
		assertThat(cua("999999", "0", null).loai()).isEqualTo(PhanLoaiChiSo.Loai.BINH_THUONG);
		assertThat(cua("999999", "0", "0.00").loai()).isEqualTo(PhanLoaiChiSo.Loai.BINH_THUONG);
	}

	@Test
	void bangKyTruocLaTieuThuKhong() {
		PhanLoaiChiSo.KetQua kq = cua("100.0", "100.00", "5");
		assertThat(kq.loai()).isEqualTo(PhanLoaiChiSo.Loai.BINH_THUONG);
		assertThat(kq.luongTieuThu()).isEqualByComparingTo("0");
		assertThat(kq.batThuong()).isFalse();
	}

	private static PhanLoaiChiSo.KetQua cua(String chiSo, String kyTruoc, String mucSoSanh) {
		return PhanLoaiChiSo.cua(new BigDecimal(chiSo), new BigDecimal(kyTruoc),
				(mucSoSanh != null) ? new BigDecimal(mucSoSanh) : null);
	}

}
