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
 * {@link ToaPhuTrachQuery#toaCua} đọc thẳng trên PostgreSQL trống (spec 0044, AC-4): mọi
 * mã đầu vào đều có khóa, mỗi danh sách theo tên tòa rồi mã tòa.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({ "dev", "test" })
@Transactional
class ToaPhuTrachQueryIntegrationTest {

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ToaPhuTrachQuery query;

	String gan2;

	String chuaGan;

	@BeforeEach
	void setUp() {
		themToa("Q1", "Tòa Bình Minh Q");
		themToa("Q2", "Tòa Ánh Dương Q");
		themToa("Q3", "Tòa Cẩm Tú Q");
		TaiKhoanThu thu = new TaiKhoanThu(this.jdbc);
		this.gan2 = thu.tao("{noop}x").maNguoiDung();
		this.chuaGan = thu.tao("{noop}x").maNguoiDung();
		this.jdbc.update("INSERT INTO nhan_vien_ky_thuat (ma_nguoi_dung, chuyen_mon_ky_thuat) VALUES (?, 'Điện')",
				this.gan2);
		for (String toa : List.of("Q3", "Q1", "Q2")) {
			this.jdbc.update("INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha) VALUES (?, ?)", this.gan2, toa);
		}
	}

	void themToa(String ma, String ten) {
		this.jdbc.update(
				"INSERT INTO toa_nha (ma_toa_nha, ten_toa_nha, so_tang, dia_chi_khu_vuc) VALUES (?, ?, 1, 'K')", ma,
				ten);
	}

	// covers: AC-4: theo tên tòa (collation vi-VN), không theo mã hay thứ tự chèn
	@Test
	void sapTheoTenToa() {
		Map<String, List<ToaNhaTomTat>> toa = this.query.toaCua(List.of(this.gan2));

		assertThat(toa.get(this.gan2)).extracting(ToaNhaTomTat::maToaNha).containsExactly("Q2", "Q1", "Q3");
		assertThat(toa.get(this.gan2).get(1).tenToaNha()).isEqualTo("Tòa Bình Minh Q");
	}

	// covers: AC-4: không có phân công thì danh sách rỗng, không thiếu khóa
	@Test
	void moiMaDauVaoDeuCoKhoa() {
		Map<String, List<ToaNhaTomTat>> toa = this.query.toaCua(List.of(this.chuaGan, this.gan2, "ND99999999"));

		assertThat(toa).containsOnlyKeys(this.chuaGan, this.gan2, "ND99999999");
		assertThat(toa.get(this.chuaGan)).isEmpty();
		assertThat(toa.get("ND99999999")).isEmpty();
		assertThat(toa.get(this.gan2)).hasSize(3);
	}

	// covers: AC-4: đầu vào rỗng cho map rỗng
	@Test
	void dauVaoRongChoMapRong() {
		assertThat(this.query.toaCua(List.of())).isEmpty();
	}

}
