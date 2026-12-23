package vn.edu.hust.chungcu.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.SeedTestcontainersConfiguration;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery;
import vn.edu.hust.chungcu.auth.repository.TaiKhoanQuery.BoLocTaiKhoan;
import vn.edu.hust.chungcu.auth.service.PhamViToaTaiKhoan;
import vn.edu.hust.chungcu.common.api.TrangYeuCau;

/**
 * Hiệu năng điều kiện phạm vi của danh sách tài khoản (spec 0042, AC-1): dựng 5000 cư dân
 * có hồ sơ ở hai tòa trong một transaction rồi hoàn tác, in kế hoạch
 * {@code EXPLAIN ANALYZE} ra đầu ra test.
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({ "dev", "seed", "test" })
@Transactional
class TaiKhoanPhamViToaHieuNangIntegrationTest {

	static final int SO_CU_DAN = 5000;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	TaiKhoanQuery query;

	@Test
	void danhSachVaDemCuaBqlChayNhanhTrenNhieuCuDan() {
		this.jdbc.update("""
				INSERT INTO nguoi_dung_he_thong (ho_ten, so_dien_thoai, email, mat_khau_hash)
				SELECT 'Hiệu Năng ' || g, '07' || lpad(g::text, 8, '0'), 'hn' || g || '@chungcu.test', '{noop}x'
				FROM generate_series(1, ?) g""", SO_CU_DAN);
		this.jdbc.update("""
				INSERT INTO cu_dan (ma_nguoi_dung, so_cccd)
				SELECT ma_nguoi_dung, lpad((row_number() OVER (ORDER BY ma_nguoi_dung) + 500000)::text, 12, '0')
				FROM nguoi_dung_he_thong WHERE so_dien_thoai LIKE '07%'""");
		// Hai phần ba có hồ sơ Hết hiệu lực ở A hoặc B, phần còn lại chưa có hồ sơ
		this.jdbc
			.update("""
					INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
					    ngay_bat_dau, ngay_ket_thuc, trang_thai_ho_so)
					SELECT CASE WHEN rn % 2 = 0 THEN 'A-0101' ELSE 'B-0101' END, ma_cu_dan,
					       (SELECT min(ma_nv) FROM nhan_vien_bql), 'Khách thuê', 'Thường trú',
					       DATE '2020-01-01', DATE '2020-06-01', 'Hết hiệu lực'
					FROM (SELECT ma_cu_dan, row_number() OVER (ORDER BY ma_cu_dan) rn FROM cu_dan
					      WHERE ma_nguoi_dung IN (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai LIKE '07%')) x
					WHERE rn % 3 <> 0""");
		this.jdbc.execute("ANALYZE ho_so_cu_tru");
		this.jdbc.execute("ANALYZE cu_dan");

		BoLocTaiKhoan boLoc = new BoLocTaiKhoan(true, null, null, null, null, PhamViToaTaiKhoan.chiToa(List.of("A")),
				null, false, null, false, null);
		long batDau = System.nanoTime();
		long tong = this.query.dem(boLoc);
		var trang = this.query.danhSach(boLoc, TrangYeuCau.tu(null, null, null, java.util.Set.of("taoLuc"),
				"taoLuc,desc", new java.util.ArrayList<>()));
		long ms = (System.nanoTime() - batDau) / 1_000_000;
		System.out.println("PHAMVITOA tong=" + tong + " dong=" + trang.size() + " ms=" + ms);
		List<String> ke = this.jdbc.queryForList(
				"""
						EXPLAIN ANALYZE SELECT count(*) FROM nguoi_dung_he_thong n WHERE (EXISTS (SELECT 1 FROM cu_dan x
						WHERE x.ma_nguoi_dung = n.ma_nguoi_dung)) AND ((EXISTS (SELECT 1 FROM cu_dan cx WHERE cx.ma_nguoi_dung = n.ma_nguoi_dung)
						AND NOT EXISTS (SELECT 1 FROM cu_dan cd JOIN ho_so_cu_tru h ON h.ma_cu_dan = cd.ma_cu_dan
						AND h.trang_thai_ho_so IN ('Hợp lệ', 'Chờ xác minh', 'Hết hiệu lực') JOIN can_ho ch ON ch.ma_can_ho = h.ma_can_ho
						JOIN tang t ON t.ma_tang = ch.ma_tang WHERE cd.ma_nguoi_dung = n.ma_nguoi_dung))
						OR EXISTS (SELECT 1 FROM cu_dan cd JOIN ho_so_cu_tru h ON h.ma_cu_dan = cd.ma_cu_dan
						AND h.trang_thai_ho_so IN ('Hợp lệ', 'Chờ xác minh', 'Hết hiệu lực') JOIN can_ho ch ON ch.ma_can_ho = h.ma_can_ho
						JOIN tang t ON t.ma_tang = ch.ma_tang WHERE cd.ma_nguoi_dung = n.ma_nguoi_dung AND t.ma_toa_nha IN ('A')))""",
				String.class);
		ke.forEach((d) -> System.out.println("PHAMVITOA-PLAN " + d));
		// A thấy một nửa số cư dân có hồ sơ (1667 trên 3333) cộng 1667 chưa có hồ sơ,
		// cộng cư dân seed
		assertThat(tong).isGreaterThan(3000);
		assertThat(ms).isLessThan(2000);

		// Spec 0047: thêm mốc ẩn cư dân cũ. Mọi hồ sơ dựng ở trên đã hết hiệu lực từ
		// 2020.
		BoLocTaiKhoan coMoc = new BoLocTaiKhoan(true, null, null, null, null, PhamViToaTaiKhoan.chiToa(List.of("A")),
				null, false, null, false, LocalDate.of(2026, 1, 1));
		batDau = System.nanoTime();
		long tongAn = this.query.dem(coMoc);
		this.query.danhSach(coMoc, TrangYeuCau.tu(null, null, null, java.util.Set.of("taoLuc"), "taoLuc,desc",
				new java.util.ArrayList<>()));
		long msAn = (System.nanoTime() - batDau) / 1_000_000;
		System.out.println("PHAMVITOA-AN tong=" + tongAn + " ms=" + msAn);
		assertThat(tongAn).isBetween((long) SO_CU_DAN / 3, tong - 1);
		assertThat(msAn).isLessThan(2000);
	}

}
