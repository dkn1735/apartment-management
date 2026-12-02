package vn.edu.hust.chungcu.thanhtoan.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.thanhtoan.cong.ThanhToanCongProperties;
import vn.edu.hust.chungcu.thanhtoan.dto.NoiDungBienNhan;

/** Chuỗi biên nhận và mã kiểm tra phải ổn định từng byte (spec 0028, AC-12, AC-13). */
class MaHoaBienNhanTest {

	private final MaHoaBienNhan maHoa = new MaHoaBienNhan(new ThanhToanCongProperties("gia-lap", null,
			new ThanhToanCongProperties.BienNhan("khoa-bien-nhan-thu-nghiem-0123456789")));

	private final NoiDungBienNhan noiDung = new NoiDungBienNhan("BN00000001", "GD00000001", "TBP00000001", "2031-01",
			"A-0101", "A", "CD00000001", null, "Trực tuyến (Cổng thanh toán)", "TT00000001", 604000, 604000, 0,
			"KT00000001", "Kế Toán", "2026-12-02T03:04:05Z");

	@Test
	void tuanTuHoaTheoThuTuRecordGiuNullVaTienLaSoNguyen() {
		assertThat(this.maHoa.chuoi(this.noiDung))
			.isEqualTo("{\"maBienNhan\":\"BN00000001\",\"maGiaoDich\":\"GD00000001\","
					+ "\"maThongBaoPhi\":\"TBP00000001\",\"kyTinhPhi\":\"2031-01\",\"maCanHo\":\"A-0101\",\"maToaNha\":\"A\","
					+ "\"maCuDan\":\"CD00000001\",\"hoTenNguoiNop\":null,\"phuongThuc\":\"Trực tuyến (Cổng thanh toán)\","
					+ "\"thamChieu\":\"TT00000001\",\"soTien\":604000,\"soTienDaThuSau\":604000,\"duNoConLaiSau\":0,"
					+ "\"maKeToanXacNhan\":\"KT00000001\",\"hoTenKeToanXacNhan\":\"Kế Toán\","
					+ "\"ngayCap\":\"2026-12-02T03:04:05Z\"}");
	}

	@Test
	void maKiemTraHopLeTrenChuoiDaLuuVaSaiKhiSua() {
		String chuoi = this.maHoa.chuoi(this.noiDung);
		String ma = this.maHoa.ky(chuoi);
		assertThat(ma).matches("^[0-9a-f]{64}$");
		assertThat(this.maHoa.hopLe(chuoi, ma)).isTrue();
		assertThat(this.maHoa.hopLe(chuoi.replace("604000,\"soTienDaThuSau", "1,\"soTienDaThuSau"), ma)).isFalse();
		assertThat(this.maHoa.doc(chuoi)).isEqualTo(this.noiDung);
	}

}
