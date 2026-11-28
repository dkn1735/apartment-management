package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.chiso.dto.DoanTieuThu;

class TinhTrangDongTongHopTest {

	// AC-4
	@Test
	void chiCongDoanHopLe() {
		var kq = TinhTrangDongTongHop
			.cua(List.of(doan("DH1", "BAN_GHI", "Hợp lệ", "10.25", null), doan("DH2", "BAN_GHI", "Hợp lệ", "5", null)));
		assertThat(kq.tinhTrang()).isEqualTo("Đủ số");
		assertThat(kq.luongTieuThu()).isEqualByComparingTo("15.25");
		assertThat(kq.coTheTinhLai()).isFalse();
		var khongCo = TinhTrangDongTongHop.cua(List.of(doan("DH1", "BAN_GHI", "Chưa ghi", null, null)));
		assertThat(khongCo.luongTieuThu()).isEqualByComparingTo("0");
	}

	// AC-4: mức ưu tiên
	@Test
	void layTinhTrangNangNhat() {
		DoanTieuThu chua = doan("DH1", "BAN_GHI", "Chưa ghi", null, null);
		DoanTieuThu cho = doan("DH2", "BAN_GHI", "Chờ xác minh", null, null);
		DoanTieuThu loi = doan("DH3", "BAN_GHI", "Không ghi được", null, null);
		DoanTieuThu hopLe = doan("DH4", "BAN_GHI", "Hợp lệ", "7", null);
		assertThat(TinhTrangDongTongHop.cua(List.of(hopLe, loi, cho, chua)).tinhTrang()).isEqualTo("Chưa ghi");
		assertThat(TinhTrangDongTongHop.cua(List.of(hopLe, loi, cho)).tinhTrang()).isEqualTo("Chờ xác minh");
		var kq = TinhTrangDongTongHop.cua(List.of(hopLe, loi));
		assertThat(kq.tinhTrang()).isEqualTo("Không ghi được");
		assertThat(kq.luongTieuThu()).isEqualByComparingTo("7");
	}

	// AC-4: đoạn ngừng hợp lệ đã bao lượng của kỳ lỗi, chỉ cho đúng đồng hồ đó
	@Test
	void banGhiLoiDuocDoanNgungHopLeBao() {
		DoanTieuThu loi = doan("DH1", "BAN_GHI", "Không ghi được", null, null);
		assertThat(TinhTrangDongTongHop.cua(List.of(loi, doan("DH1", "DOAN_NGUNG", "Hợp lệ", "9", null))).tinhTrang())
			.isEqualTo("Đủ số");
		assertThat(TinhTrangDongTongHop.cua(List.of(loi, doan("DH2", "DOAN_NGUNG", "Hợp lệ", "9", null))).tinhTrang())
			.isEqualTo("Không ghi được");
	}

	// AC-4: đoạn không đọc được luôn làm dòng không ghi được
	@Test
	void doanKhongDocDuocLaKhongGhiDuoc() {
		var kq = TinhTrangDongTongHop.cua(List.of(doan("DH1", "DOAN_NGUNG", "Không đọc được", null, null),
				doan("DH2", "BAN_GHI", "Hợp lệ", "4", null)));
		assertThat(kq.tinhTrang()).isEqualTo("Không ghi được");
		assertThat(kq.luongTieuThu()).isEqualByComparingTo("4");
	}

	// AC-4: chỉ đoạn hợp lệ làm dòng có thể tính lại
	@Test
	void coTheTinhLaiChiTuDoanHopLe() {
		assertThat(TinhTrangDongTongHop.cua(List.of(doan("DH1", "BAN_GHI", "Hợp lệ", "1", "2026-08"))).coTheTinhLai())
			.isTrue();
		assertThat(TinhTrangDongTongHop.cua(List.of(doan("DH1", "DOAN_NGUNG", "Chờ xác minh", null, "2026-08")))
			.coTheTinhLai()).isFalse();
	}

	private static DoanTieuThu doan(String maDongHo, String nguon, String tinhTrang, String luong, String kyCho) {
		return new DoanTieuThu(nguon, maDongHo, null, null, tinhTrang, null, null,
				(luong != null) ? new BigDecimal(luong) : null, null, false, false, false, null, null, null, kyCho);
	}

}
