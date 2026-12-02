package vn.edu.hust.chungcu.thanhtoan.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;

/** Hàm phân loại dùng chung của chạy đối soát và xác nhận (spec 0027, thuật ngữ). */
class PhanLoaiGiaoDichTest {

	private static CongNo congNo(String phatHanh, long tong, long duNo) {
		return new CongNo("TBP00000001", "A-0101", "2026-04", phatHanh, LocalDate.of(2026, 5, 15),
				BigDecimal.valueOf(tong), BigDecimal.valueOf(tong - duNo), BigDecimal.valueOf(duNo), "Chưa thanh toán",
				null);
	}

	@Test
	void khongCoThongBaoHoacKhongThuDuocLaKhongTimThay() {
		assertThat(PhanLoaiGiaoDich.cua(null, BigDecimal.TEN)).isEqualTo("Không tìm thấy hóa đơn");
		assertThat(PhanLoaiGiaoDich.cua(congNo("Bản nháp", 604000, 604000), BigDecimal.TEN))
			.isEqualTo("Không tìm thấy hóa đơn");
		assertThat(PhanLoaiGiaoDich.cua(congNo("Đã phát hành", 0, 0), BigDecimal.TEN))
			.isEqualTo("Không tìm thấy hóa đơn");
	}

	@Test
	void bangDuNoLaKhopConLaiLaChenhLech() {
		CongNo cn = congNo("Gửi thông báo thất bại", 604000, 304000);
		assertThat(PhanLoaiGiaoDich.cua(cn, BigDecimal.valueOf(304000))).isEqualTo("Khớp");
		assertThat(PhanLoaiGiaoDich.cua(cn, BigDecimal.valueOf(300000))).isEqualTo("Chênh lệch");
		assertThat(PhanLoaiGiaoDich.cua(cn, BigDecimal.valueOf(400000))).isEqualTo("Chênh lệch");
	}

}
