package vn.edu.hust.chungcu.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.TestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.TaiKhoanThu;
import vn.edu.hust.chungcu.auth.dto.ToaNhaTomTat;

/**
 * {@link ToaCuDanQuery#toaCua} đọc thẳng trên PostgreSQL trống (spec 0045, AC-1, AC-3):
 * mọi mã đầu vào đều có khóa, mỗi danh sách theo tên tòa rồi mã tòa, không lặp.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({ "dev", "test" })
@Transactional
class ToaCuDanQueryIntegrationTest {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ToaCuDanQuery query;

	String haiToa;

	String chuaCoHoSo;

	@BeforeEach
	void setUp() {
		// Thứ tự tên ngược thứ tự mã; "Ánh" theo byte đứng sau "Sen", theo vi-VN đứng
		// trước "Bình"
		themToa("TA", "Tòa Sen T");
		themToa("TB", "Tòa Ánh Dương T");
		themToa("TC", "Tòa Bình Minh T");
		TaiKhoanThu thu = new TaiKhoanThu(this.jdbc);
		this.haiToa = thu.tao("{noop}x").maNguoiDung();
		this.chuaCoHoSo = thu.tao("{noop}x").maNguoiDung();
		String cuDan = cuDan(this.haiToa, "450000000001");
		cuDan(this.chuaCoHoSo, "450000000002");
		hoSo(cuDan, "TA-0101");
		hoSo(cuDan, "TC-0101");
		hoSo(cuDan, "TB-0101");
		hoSo(cuDan, "TB-0102");
	}

	void themToa(String ma, String ten) {
		this.jdbc.update(
				"INSERT INTO toa_nha (ma_toa_nha, ten_toa_nha, so_tang, dia_chi_khu_vuc) VALUES (?, ?, 1, 'K')", ma,
				ten);
		this.jdbc.update("INSERT INTO tang (ma_tang, ma_toa_nha, so_tang) VALUES (?, ?, 1)", ma + "-01", ma);
		for (String can : List.of("01", "02")) {
			this.jdbc.update("INSERT INTO can_ho (ma_can_ho, ma_tang, dien_tich) VALUES (?, ?, 50)", ma + "-01" + can,
					ma + "-01");
		}
	}

	String cuDan(String maNguoiDung, String soCccd) {
		return this.jdbc.queryForObject("INSERT INTO cu_dan (ma_nguoi_dung, so_cccd) VALUES (?, ?) RETURNING ma_cu_dan",
				String.class, maNguoiDung, soCccd);
	}

	void hoSo(String maCuDan, String maCanHo) {
		this.jdbc.update("""
				INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, vai_tro_cu_tru, tinh_trang_cu_tru, ngay_bat_dau,
				    trang_thai_ho_so, ma_cu_dan_de_nghi)
				VALUES (?, ?, 'Khách thuê', 'Thường trú', DATE '2030-01-01', 'Chờ xác minh', ?)""", maCanHo, maCuDan,
				maCuDan);
	}

	// covers: AC-1: theo tên tòa (collation vi-VN), không theo mã hay thứ tự chèn;
	// hai hồ sơ ở cùng tòa không lặp
	@Test
	void sapTheoTenToaKhongLap() {
		Map<String, List<ToaNhaTomTat>> toa = this.query.toaCua(List.of(this.haiToa));

		assertThat(toa.get(this.haiToa)).extracting(ToaNhaTomTat::maToaNha).containsExactly("TB", "TC", "TA");
		assertThat(toa.get(this.haiToa).get(0).tenToaNha()).isEqualTo("Tòa Ánh Dương T");
	}

	// covers: AC-1: một lô nhiều tài khoản, mỗi danh sách tự xếp theo tên, không lẫn
	// tòa của nhau
	@Test
	void motLoNhieuTaiKhoanMoiDanhSachTuSap() {
		String khac = new TaiKhoanThu(this.jdbc).tao("{noop}x").maNguoiDung();
		String cuDanKhac = cuDan(khac, "450000000003");
		hoSo(cuDanKhac, "TA-0102");
		hoSo(cuDanKhac, "TC-0102");

		Map<String, List<ToaNhaTomTat>> toa = this.query.toaCua(List.of(khac, this.haiToa));

		assertThat(toa.get(this.haiToa)).extracting(ToaNhaTomTat::maToaNha).containsExactly("TB", "TC", "TA");
		assertThat(toa.get(khac)).extracting(ToaNhaTomTat::maToaNha).containsExactly("TC", "TA");
	}

	// covers: AC-3: cư dân chưa có hồ sơ và mã lạ đều có khóa với danh sách rỗng
	@Test
	void moiMaDauVaoDeuCoKhoa() {
		Map<String, List<ToaNhaTomTat>> toa = this.query.toaCua(List.of(this.chuaCoHoSo, this.haiToa, "ND99999999"));

		assertThat(toa).containsOnlyKeys(this.chuaCoHoSo, this.haiToa, "ND99999999");
		assertThat(toa.get(this.chuaCoHoSo)).isEmpty();
		assertThat(toa.get("ND99999999")).isEmpty();
		assertThat(toa.get(this.haiToa)).hasSize(3);
	}

	// covers: AC-3: đầu vào rỗng cho map rỗng
	@Test
	void dauVaoRongChoMapRong() {
		assertThat(this.query.toaCua(List.of())).isEmpty();
	}

}
