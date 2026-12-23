package vn.edu.hust.chungcu;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.chungcu.common.error.LoiCoSoDuLieu;

/**
 * Kiểm tra schema do Flyway tạo và dữ liệu mẫu (spec 0002). Mỗi kịch bản ghi dữ liệu chạy
 * trong {@code @Transactional} để tự rollback; lỗi được kiểm tra theo SQLSTATE.
 */
@Import(SeedTestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles({ "dev", "seed", "test" })
class SchemaMigrationTest {

	private static final String CHECK_VIOLATION = "23514";

	/** ON DELETE RESTRICT báo restrict_violation (23001); 23503 là của NO ACTION. */
	private static final String RESTRICT_VIOLATION = "23001";

	private static final String SEQUENCE_LIMIT_EXCEEDED = "2200H";

	private static final String HASH_HOP_LE = "{noop}x";

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	DataSource dataSource;

	// AC-4
	@Test
	@Transactional
	void chenKhongGhiMaThiDbTuSinhMa() {
		String ma = this.jdbc.queryForObject("""
				INSERT INTO nguoi_dung_he_thong (ho_ten, so_dien_thoai, email, mat_khau_hash)
				VALUES ('Người Thử', '0911111111', 'thu@chungcu.test', ?)
				RETURNING ma_nguoi_dung""", String.class, HASH_HOP_LE);
		assertThat(ma).matches("^ND[0-9]{8}$");
	}

	// AC-4
	@Test
	@Transactional
	void sequenceVuotMaxValueThiBaoLoi() {
		this.jdbc.execute(
				"CREATE TEMP SEQUENCE seq_thu_tran AS bigint MINVALUE 1 MAXVALUE 99999999 NO CYCLE START 99999999");
		assertThat(this.jdbc.queryForObject("SELECT nextval('seq_thu_tran')", Long.class)).isEqualTo(99999999L);
		assertSqlState(SEQUENCE_LIMIT_EXCEEDED,
				() -> this.jdbc.queryForObject("SELECT nextval('seq_thu_tran')", Long.class));
	}

	// AC-4
	@Test
	void moiSequenceMaTuSinhDeuChanO99999999() {
		List<Long> maxValues = this.jdbc.queryForList(
				"SELECT max_value FROM pg_sequences WHERE schemaname = 'public' AND sequencename LIKE 'seq\\_%'",
				Long.class);
		assertThat(maxValues).isNotEmpty().allMatch((max) -> max == 99999999L);
	}

	// AC-4: mã tòa nhà, tầng, căn hộ do người dùng đặt, DB không tự sinh
	@Test
	void toaNhaTangCanHoKhongCoMaTuSinh() {
		List<String> coMacDinh = this.jdbc.queryForList(
				"""
						SELECT table_name FROM information_schema.columns
						WHERE table_schema = 'public' AND column_default IS NOT NULL
						AND (table_name, column_name) IN (('toa_nha', 'ma_toa_nha'), ('tang', 'ma_tang'), ('can_ho', 'ma_can_ho'))""",
				String.class);
		assertThat(coMacDinh).isEmpty();
	}

	// AC-4
	@Test
	@Transactional
	void maToaNhaGiuNguyenNhuNguoiDungNhap() {
		String ma = this.jdbc.queryForObject("""
				INSERT INTO toa_nha (ma_toa_nha, ten_toa_nha, so_tang, dia_chi_khu_vuc)
				VALUES ('C', 'Tòa C thử', 1, 'Khu thử') RETURNING ma_toa_nha""", String.class);
		assertThat(ma).isEqualTo("C");
	}

	// AC-4
	@Test
	@Transactional
	void toaNhaThieuMaBiTuChoi() {
		assertSqlState("23502", () -> this.jdbc.update("""
				INSERT INTO toa_nha (ten_toa_nha, so_tang, dia_chi_khu_vuc) VALUES ('Tòa C', 1, 'Khu thử')"""));
	}

	// AC-5
	@ParameterizedTest(name = "{0}")
	@MethodSource("duLieuSai")
	@Transactional
	void dbTuChoiDuLieuSaiDinhDang(String truongHop, String sql) {
		assertSqlState(CHECK_VIOLATION, () -> this.jdbc.update(sql));
	}

	static Stream<Arguments> duLieuSai() {
		String nguoiDung = "INSERT INTO nguoi_dung_he_thong (ho_ten, so_dien_thoai, email, mat_khau_hash) VALUES ";
		return Stream.of(Arguments.of("email có chữ hoa", nguoiDung + "('A', '0911111112', 'An@x.vn', '{noop}x')"),
				Arguments.of("email có khoảng trắng", nguoiDung + "('A', '0911111113', ' an@x.vn', '{noop}x')"),
				Arguments.of("số điện thoại +84", nguoiDung + "('A', '+84900000009', 'b@x.vn', '{noop}x')"),
				Arguments.of("hash không tiền tố", nguoiDung + "('A', '0911111114', 'c@x.vn', 'abc')"),
				Arguments.of("CCCD 9 chữ số",
						"""
								INSERT INTO cu_dan (ma_nguoi_dung, so_cccd)
								SELECT ma_nguoi_dung, '001026000' FROM nguoi_dung_he_thong WHERE so_dien_thoai = '0900000001'"""),
				Arguments.of("kỳ không đúng dạng YYYY-MM", """
						INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, han_thanh_toan, tinh_luc)
						SELECT 'A-0101', k.ma_nv, '11/2026', DATE '2026-12-10', now()
						FROM ke_toan k JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
						WHERE n.so_dien_thoai = '0900000004'"""));
	}

	// AC-5: đối chứng cho ca kỳ sai, để chắc lỗi trên là do CHECK kỳ chứ không do dữ liệu
	// cha
	@Test
	@Transactional
	void kyDungDangDuocChapNhan() {
		int soDong = this.jdbc.update("""
				INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, han_thanh_toan, tinh_luc)
				SELECT 'A-0101', k.ma_nv, '2026-11', DATE '2026-12-10', now()
				FROM ke_toan k JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
				WHERE n.so_dien_thoai = '0900000004'""");
		assertThat(soDong).isEqualTo(1);
	}

	// AC-5
	@Test
	@Transactional
	void khongXoaDuocNguoiDungConVaiTro() {
		assertSqlState(RESTRICT_VIOLATION,
				() -> this.jdbc.update("DELETE FROM nguoi_dung_he_thong WHERE so_dien_thoai = '0900000007'"));
	}

	// AC-6
	@Test
	void seedCoTamTaiKhoanPhuDuVaiTro() {
		assertThat(count("SELECT count(*) FROM nguoi_dung_he_thong WHERE so_dien_thoai LIKE '09000000%'"))
			.isEqualTo(16);
		for (String bangVaiTro : List.of("quan_tri_vien", "nhan_vien_bql", "nhan_vien_ky_thuat", "ke_toan",
				"nhan_vien_bao_ve", "thanh_vien_ban_quan_tri", "cu_dan")) {
			assertThat(count("SELECT count(*) FROM " + bangVaiTro)).as(bangVaiTro).isPositive();
		}
		assertThat(count("""
				SELECT count(*) FROM nguoi_dung_he_thong n
				JOIN cu_dan c USING (ma_nguoi_dung)
				JOIN thanh_vien_ban_quan_tri t USING (ma_nguoi_dung)
				WHERE n.so_dien_thoai = '0900000006'""")).isEqualTo(1);
		assertThat(this.jdbc.queryForObject(
				"SELECT trang_thai_tai_khoan FROM nguoi_dung_he_thong WHERE so_dien_thoai = '0900000008'",
				String.class))
			.isEqualTo("Tạm khóa");
	}

	// AC-6
	@Test
	void matKhauDevKhopMoiTaiKhoanSeed() {
		PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
		List<String> hashes = this.jdbc.queryForList(
				"SELECT mat_khau_hash FROM nguoi_dung_he_thong WHERE so_dien_thoai LIKE '09000000%'", String.class);
		assertThat(hashes).hasSize(16).allMatch((hash) -> encoder.matches("ChungCu@2026", hash));
	}

	// AC-6
	@Test
	void seedCoToaNhaVaHoSoCuTruChoMoiCuDan() {
		assertThat(count("SELECT count(*) FROM toa_nha")).isEqualTo(2);
		assertThat(count("SELECT count(*) FROM tang WHERE ma_toa_nha = 'A'")).isEqualTo(3);
		assertThat(count("SELECT count(*) FROM can_ho")).isEqualTo(14);
		// Spec 0011, AC-12
		assertThat(count("SELECT count(*) FROM khu_vuc_dung_chung WHERE ma_toa_nha = 'A'")).isEqualTo(3);
		assertThat(count("SELECT count(*) FROM ho_so_cu_tru WHERE trang_thai_ho_so = 'Hợp lệ'")).isEqualTo(6);
		// Spec 0015, AC-14: hai đề nghị mẫu tại A-0101 do cư dân 0900000006 đứng đơn
		assertThat(count("""
				SELECT count(*) FROM ho_so_cu_tru h
				JOIN cu_dan g ON g.ma_cu_dan = h.ma_cu_dan_de_nghi
				JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = g.ma_nguoi_dung AND n.so_dien_thoai = '0900000006'
				WHERE h.ma_can_ho = 'A-0101' AND h.trang_thai_ho_so IN ('Chờ xác minh', 'Từ chối')""")).isEqualTo(2);
		// Spec 0014, AC-14: mọi căn seed khớp luật đồng bộ trạng thái với hồ sơ cư trú
		// hôm nay
		assertThat(
				count("""
						SELECT count(*) FROM can_ho c
						WHERE (c.trang_thai_su_dung = 'Đang sử dụng') <> EXISTS (
							SELECT 1 FROM ho_so_cu_tru h WHERE h.ma_can_ho = c.ma_can_ho AND h.trang_thai_ho_so = 'Hợp lệ'
							AND h.ngay_bat_dau <= DATE '2026-11-16' AND (h.ngay_ket_thuc IS NULL OR h.ngay_ket_thuc >= DATE '2026-11-16'))
						AND c.trang_thai_su_dung <> 'Đang sửa chữa'"""))
			.isZero();
		assertThat(
				count("""
						SELECT count(*) FROM cu_dan c
						JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung AND n.so_dien_thoai LIKE '09000000%' AND n.so_dien_thoai NOT IN ('0900000015', '0900000016')
						WHERE NOT EXISTS (
							SELECT 1 FROM ho_so_cu_tru h WHERE h.ma_cu_dan = c.ma_cu_dan AND h.trang_thai_ho_so = 'Hợp lệ')"""))
			.isZero();
	}

	// AC-8
	@Test
	@Transactional
	void chayLaiSeedKhongDoiSoDong() throws SQLException {
		Map<String, Integer> truoc = soDongMoiBang();
		Connection connection = DataSourceUtils.getConnection(this.dataSource);
		try {
			for (String seed : List.of("R__seed_01_xac_thuc.sql", "R__seed_02_khong_gian.sql", "R__seed_03_can_ho.sql",
					"R__seed_04_cu_tru.sql", "R__seed_05_phuong_tien.sql", "R__seed_06_chi_so.sql",
					"R__seed_07_phan_cong.sql", "R__seed_08_bieu_phi.sql", "R__seed_11_phieu_ho_tro.sql")) {
				ScriptUtils.executeSqlScript(connection,
						new EncodedResource(new ClassPathResource("db/seed/" + seed), StandardCharsets.UTF_8));
			}
		}
		finally {
			DataSourceUtils.releaseConnection(connection, this.dataSource);
		}
		assertThat(soDongMoiBang()).isEqualTo(truoc);
	}

	// Spec 0016, AC-1
	@Test
	void v20CoRangBuocVaIndexCuaPhuongTien() {
		assertThat(this.jdbc.queryForList("SELECT conname FROM pg_constraint WHERE conrelid = 'phuong_tien'::regclass",
				String.class))
			.contains("chk_phuongtien_bien_so_bat_buoc", "chk_phuongtien_bien_so_dinh_dang", "chk_phuongtien_trangthai",
					"fk_phuongtien_cudan_dangky", "fk_phuongtien_nvbql_capnhat")
			.doesNotContain("phuong_tien_bien_so_key");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'phuong_tien'",
				String.class))
			.contains("uq_phuong_tien_bien_so_hieu_luc", "idx_phuong_tien_ma_cu_dan_dang_ky",
					"idx_phuong_tien_ma_nvbql_cap_nhat");
	}

	// Spec 0016, AC-1: hai dòng đang giữ biển không được cùng biển
	@Test
	@Transactional
	void haiXeCungGiuMotBienBiTuChoi() {
		assertSqlState("23505", () -> this.jdbc.update(chenXe("'30A12345'", "Tạm dừng", "Ô tô")));
	}

	// Spec 0016, AC-1
	@ParameterizedTest(name = "{0}")
	@MethodSource("xeSai")
	@Transactional
	void dbTuChoiPhuongTienSai(String truongHop, String sql) {
		assertSqlState(CHECK_VIOLATION, () -> this.jdbc.update(sql));
	}

	static Stream<Arguments> xeSai() {
		return Stream.of(Arguments.of("xe máy thiếu biển", chenXe("NULL", "Chờ duyệt", "Xe máy")),
				Arguments.of("biển chưa chuẩn hóa", chenXe("'30a-123'", "Chờ duyệt", "Ô tô")),
				Arguments.of("trạng thái lạ", chenXe("'30A99999'", "Khóa", "Ô tô")));
	}

	private static String chenXe(String bienSo, String trangThai, String loai) {
		return """
				INSERT INTO phuong_tien (ma_can_ho, ma_cu_dan_so_huu, loai_phuong_tien, bien_so, trang_thai_dang_ky)
				SELECT 'A-0201', c.ma_cu_dan, '%s', %s, '%s' FROM cu_dan c LIMIT 1""".formatted(loai, bienSo,
				trangThai);
	}

	// Spec 0017, AC-1
	@Test
	void v21CoRangBuocVaIndexCuaDongHo() {
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'dong_ho_tieu_thu'::regclass", String.class))
			.contains("chk_dongho_trangthai", "chk_dongho_so_seri", "chk_dongho_chi_so_ban_dau",
					"chk_dongho_chi_so_cuoi", "chk_dongho_ngay_ngung", "chk_dongho_ngung", "fk_dongho_thay_cho",
					"uq_dong_ho_thay_cho", "fk_dongho_nvbql_cap_nhat");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'dong_ho_tieu_thu'",
				String.class))
			.contains("uq_dong_ho_can_ho_loai_hoat_dong", "uq_dong_ho_so_seri_hoat_dong", "idx_dongho_canho",
					"idx_dongho_khuvuc", "idx_dongho_nvbql_cap_nhat");
	}

	// Spec 0017, AC-1
	@ParameterizedTest(name = "{0}")
	@MethodSource("dongHoSai")
	@Transactional
	void dbTuChoiDongHoSai(String truongHop, String sql) {
		assertSqlState(CHECK_VIOLATION, () -> this.jdbc.update(sql));
	}

	static Stream<Arguments> dongHoSai() {
		return Stream.of(Arguments.of("trạng thái cũ", chenDongHo("'Đã ghi nhận'", "NULL", "0", "NULL")),
				Arguments.of("seri chưa chuẩn hóa", chenDongHo("'Đang hoạt động'", "'ab 1'", "0", "NULL")),
				Arguments.of("chỉ số âm", chenDongHo("'Đang hoạt động'", "NULL", "-1", "NULL")),
				Arguments.of("đã ngừng thiếu ngày ngừng", chenDongHo("'Ngừng sử dụng'", "NULL", "0", "NULL")),
				Arguments.of("đang dùng mà có ngày ngừng",
						chenDongHo("'Đang hoạt động'", "NULL", "0", "DATE '2026-02-01'")));
	}

	private static String chenDongHo(String trangThai, String soSeri, String chiSo, String ngayNgung) {
		return """
				INSERT INTO dong_ho_tieu_thu (ma_can_ho, loai_dong_ho, vi_tri_lap_dat, trang_thai_dong_ho, so_seri,
				    chi_so_ban_dau, ngay_lap_dat, ngay_ngung)
				VALUES ('A-0202', 'Điện', 'Tủ', %s, %s, %s, DATE '2026-01-01', %s)""".formatted(trangThai, soSeri,
				chiSo, ngayNgung);
	}

	// Spec 0018, AC-1
	@Test
	void v22CoCotRangBuocVaIndexCuaBanGhiChiSo() {
		assertThat(this.jdbc.queryForList(
				"SELECT column_name FROM information_schema.columns WHERE table_name = 'bang_ghi_chi_so'",
				String.class))
			.contains("tang_bat_thuong", "ma_nguoi_sua", "sua_luc");
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'bang_ghi_chi_so'::regclass", String.class))
			.contains("fk_bgcs_nguoi_sua", "chk_bgcs_da_ghi_nhan", "chk_bgcs_cho_xac_minh", "chk_bgcs_dong_ho_loi",
					"chk_bgcs_tang_bat_thuong", "chk_bgcs_ghi_chu", "chk_bgcs_sua");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'bang_ghi_chi_so'",
				String.class))
			.contains("idx_bang_ghi_chi_so_ma_nguoi_sua");
	}

	// Spec 0018, AC-1
	@ParameterizedTest(name = "{0}")
	@MethodSource("banGhiSai")
	@Transactional
	void dbTuChoiBanGhiChiSoSai(String truongHop, String sql) {
		assertSqlState(CHECK_VIOLATION, () -> this.jdbc.update(sql));
	}

	static Stream<Arguments> banGhiSai() {
		return Stream.of(
				Arguments.of("đã ghi nhận mà tiêu thụ lệch",
						chenBanGhi("10", "5", "'Đã ghi nhận'", "false", "NULL", "NULL")),
				Arguments.of("đã ghi nhận thiếu chỉ số",
						chenBanGhi("NULL", "NULL", "'Đã ghi nhận'", "false", "NULL", "NULL")),
				Arguments.of("chờ xác minh mà có tiêu thụ",
						chenBanGhi("10", "10", "'Chờ xác minh ngoại lệ'", "false", "'x'", "NULL")),
				Arguments.of("đồng hồ lỗi mà có chỉ số",
						chenBanGhi("10", "NULL", "'Chưa ghi nhận/Đồng hồ lỗi'", "false", "NULL", "NULL")),
				Arguments.of("tăng bất thường khi chưa ghi nhận",
						chenBanGhi("10", "NULL", "'Chờ xác minh ngoại lệ'", "true", "'x'", "NULL")),
				Arguments.of("bất thường thiếu ghi chú",
						chenBanGhi("10", "10", "'Đã ghi nhận'", "true", "NULL", "NULL")),
				Arguments.of("có giờ sửa mà thiếu người sửa",
						chenBanGhi("10", "10", "'Đã ghi nhận'", "false", "NULL", "now()")));
	}

	private static String chenBanGhi(String chiSo, String luong, String trangThai, String tang, String ghiChu,
			String suaLuc) {
		return """
				INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc,
				    chi_so_hien_tai, luong_tieu_thu, trang_thai_ghi, tang_bat_thuong, ghi_chu_bat_thuong, sua_luc)
				SELECT d.ma_dong_ho, k.ma_nv, '2020-01', 0, %s, %s, %s, %s, %s, %s
				FROM dong_ho_tieu_thu d CROSS JOIN nhan_vien_ky_thuat k WHERE d.so_seri = 'SEED-DH-007' LIMIT 1"""
			.formatted(chiSo, luong, trangThai, tang, ghiChu, suaLuc);
	}

	// Spec 0019, AC-1
	@Test
	void v23CoCotRangBuocVaIndexCuaXacMinh() {
		assertThat(this.jdbc.queryForList(
				"SELECT column_name FROM information_schema.columns WHERE table_name = 'bang_ghi_chi_so'",
				String.class))
			.contains("loai_su_co", "ket_qua_xac_minh", "loai_ngoai_le", "gia_tri_quay_vong", "chi_so_cuoi_cu",
					"chi_so_dau_moi", "ghi_chu_xac_minh", "xac_minh_luc");
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'bang_ghi_chi_so'::regclass", String.class))
			.contains("chk_bgcs_da_ghi_nhan", "chk_bgcs_dong_ho_loi", "chk_bgcs_loai_su_co", "chk_bgcs_ket_qua_gia_tri",
					"chk_bgcs_loai_ngoai_le_gia_tri", "chk_bgcs_chi_so_cuoi_cu", "chk_bgcs_chi_so_dau_moi",
					"chk_bgcs_nguon_loi", "chk_bgcs_dut_niem_phong", "chk_bgcs_su_co_khong_so", "chk_bgcs_xac_minh_du",
					"chk_bgcs_ket_qua", "chk_bgcs_ngoai_le_dau_vao", "chk_bgcs_ngoai_le_da_duyet", "chk_bgcs_quay_vong",
					"chk_bgcs_thay_dong_ho", "chk_bgcs_xac_minh_khong_tang");
		assertThat(this.jdbc.queryForObject("SELECT indexdef FROM pg_indexes WHERE indexname = 'idx_bgcs_cho_xac_minh'",
				String.class))
			.contains("ky_ghi_chi_so", "WHERE", "Chờ xác minh ngoại lệ");
	}

	/**
	 * Mỗi trường hợp phải bị đúng ràng buộc đang kiểm chặn (spec 0019, AC-1). Dòng gốc là
	 * một bản ghi chờ hợp lệ, mỗi trường hợp đổi vài cột.
	 */
	@ParameterizedTest(name = "{0}: {1}")
	@MethodSource("xacMinhSai")
	@Transactional
	void dbTuChoiXacMinhSai(String rangBuoc, String truongHop, Map<String, String> doi) {
		assertThatThrownBy(() -> this.jdbc.update(banGhiXacMinh(doi))).satisfies((ex) -> {
			assertThat(sqlState(ex)).isEqualTo(CHECK_VIOLATION);
			assertThat(LoiCoSoDuLieu.tenRangBuoc(ex)).contains(rangBuoc);
		});
	}

	/** Dòng đúng của từng loại ngoại lệ, từ chối và sự cố đều qua mọi CHECK. */
	@ParameterizedTest(name = "{0}")
	@MethodSource("xacMinhDung")
	@Transactional
	void dbNhanXacMinhDung(String truongHop, Map<String, String> doi) {
		assertThat(this.jdbc.update(banGhiXacMinh(doi))).isEqualTo(1);
	}

	/**
	 * PostgreSQL kiểm CHECK theo thứ tự tên nên {@code chk_bgcs_ket_qua} chặn trước
	 * {@code chk_bgcs_ket_qua_gia_tri}; ca này chỉ kiểm được là bị CHECK từ chối.
	 */
	@Test
	@Transactional
	void dbTuChoiKetQuaXacMinhLa() {
		assertSqlState(CHECK_VIOLATION, () -> this.jdbc.update(banGhiXacMinh(xacMinh("'Khác'", Map.of()))));
	}

	static Stream<Arguments> xacMinhDung() {
		return Stream.of(Arguments.of("chờ xác minh", Map.of()),
				Arguments.of("chấp nhận số đọc", daDuyet("'Chấp nhận số đọc'", "50", Map.of())),
				Arguments.of("quay vòng",
						daDuyet("'Quay vòng số'", "950", Map.of("chi_so_hien_tai", "50", "gia_tri_quay_vong", "1000"))),
				Arguments.of("thay đồng hồ",
						daDuyet("'Thay đồng hồ'", "60", Map.of("chi_so_cuoi_cu", "120", "chi_so_dau_moi", "110"))),
				Arguments.of("điều chỉnh", daDuyet("'Điều chỉnh'", "7", Map.of())),
				Arguments.of("từ chối giữ số", tuChoi(Map.of())), Arguments.of("báo hỏng", loi(Map.of())));
	}

	static Stream<Arguments> xacMinhSai() {
		return Stream.of(Arguments.of("chk_bgcs_chi_so_cuoi_cu", "chỉ số cuối cũ âm", Map.of("chi_so_cuoi_cu", "-1")),
				Arguments.of("chk_bgcs_chi_so_dau_moi", "chỉ số đầu mới âm", Map.of("chi_so_dau_moi", "-1")),
				Arguments.of("chk_bgcs_loai_ngoai_le_gia_tri", "loại ngoại lệ lạ", Map.of("loai_ngoai_le", "'Khác'")),
				Arguments.of("chk_bgcs_da_ghi_nhan", "quay vòng lệch công thức",
						daDuyet("'Quay vòng số'", "1", Map.of("chi_so_hien_tai", "50", "gia_tri_quay_vong", "1000"))),
				Arguments.of("chk_bgcs_dong_ho_loi", "lỗi chưa xác minh mà giữ số",
						loi(Map.of("chi_so_hien_tai", "150"))),
				Arguments.of("chk_bgcs_loai_su_co", "loại sự cố lạ", loi(Map.of("loai_su_co", "'Mất'"))),
				Arguments.of("chk_bgcs_nguon_loi", "lỗi không rõ nguồn", loi(Map.of("loai_su_co", "NULL"))),
				Arguments.of("chk_bgcs_dut_niem_phong", "đứt niêm phong ghi nhận mà chưa duyệt",
						Map.of("loai_su_co", "'Đứt niêm phong'", "trang_thai_ghi", "'Đã ghi nhận'", "luong_tieu_thu",
								"50")),
				Arguments.of("chk_bgcs_su_co_khong_so", "đồng hồ hỏng mà chờ xác minh",
						Map.of("loai_su_co", "'Đồng hồ hỏng'")),
				Arguments.of("chk_bgcs_xac_minh_du", "chỉ có giờ xác minh", Map.of("xac_minh_luc", "now()")),
				Arguments.of("chk_bgcs_ket_qua", "đã duyệt mà vẫn chờ",
						xacMinh("'Đã duyệt'", Map.of("loai_ngoai_le", "'Điều chỉnh'"))),
				Arguments.of("chk_bgcs_ngoai_le_dau_vao", "điều chỉnh mà có giá trị quay vòng",
						daDuyet("'Điều chỉnh'", "7", Map.of("gia_tri_quay_vong", "1000"))),
				Arguments.of("chk_bgcs_ngoai_le_da_duyet", "có loại ngoại lệ mà chưa duyệt",
						Map.of("loai_ngoai_le", "'Điều chỉnh'")),
				Arguments.of("chk_bgcs_quay_vong", "quay vòng mà số không giảm",
						daDuyet("'Quay vòng số'", "1050", Map.of("gia_tri_quay_vong", "1000"))),
				Arguments.of("chk_bgcs_thay_dong_ho", "chỉ số cuối cũ nhỏ hơn kỳ trước",
						daDuyet("'Thay đồng hồ'", "30", Map.of("chi_so_cuoi_cu", "90", "chi_so_dau_moi", "110"))),
				Arguments.of("chk_bgcs_su_co_khong_so", "đồng hồ hỏng bị từ chối mà giữ số",
						tuChoi(Map.of("loai_su_co", "'Đồng hồ hỏng'"))),
				Arguments.of("chk_bgcs_xac_minh_khong_tang", "đã xác minh mà còn cờ tăng bất thường",
						daDuyet("'Chấp nhận số đọc'", "50", Map.of("tang_bat_thuong", "true"))));
	}

	/**
	 * {@code chk_bgcs_ngoai_le_dau_vao} đứng trước theo tên nên che mất ca này; gỡ nó
	 * trong transaction của test để chắc {@code chk_bgcs_thay_dong_ho} tự đứng được.
	 */
	@Test
	@Transactional
	void dbThayDongHoThieuChiSoDauMoiTuBiChan() {
		this.jdbc.execute("ALTER TABLE bang_ghi_chi_so DROP CONSTRAINT chk_bgcs_ngoai_le_dau_vao");
		assertThatThrownBy(() -> this.jdbc.update(banGhiXacMinh(Map.of("chi_so_cuoi_cu", "120"))))
			.satisfies((ex) -> assertThat(LoiCoSoDuLieu.tenRangBuoc(ex)).contains("chk_bgcs_thay_dong_ho"));
	}

	private static Map<String, String> xacMinh(String ketQua, Map<String, String> them) {
		Map<String, String> doi = new LinkedHashMap<>();
		doi.put("ket_qua_xac_minh", ketQua);
		doi.put("ma_nvbql_xac_minh", "(SELECT ma_nv FROM nhan_vien_bql LIMIT 1)");
		doi.put("xac_minh_luc", "now()");
		doi.put("ghi_chu_xac_minh", "'x'");
		doi.putAll(them);
		return doi;
	}

	private static Map<String, String> daDuyet(String loai, String luong, Map<String, String> them) {
		Map<String, String> doi = xacMinh("'Đã duyệt'", them);
		doi.put("trang_thai_ghi", "'Đã ghi nhận'");
		doi.put("loai_ngoai_le", loai);
		doi.put("luong_tieu_thu", luong);
		return doi;
	}

	private static Map<String, String> tuChoi(Map<String, String> them) {
		Map<String, String> doi = xacMinh("'Từ chối'", them);
		doi.put("trang_thai_ghi", "'Chưa ghi nhận/Đồng hồ lỗi'");
		return doi;
	}

	private static Map<String, String> loi(Map<String, String> them) {
		Map<String, String> doi = new LinkedHashMap<>();
		doi.put("trang_thai_ghi", "'Chưa ghi nhận/Đồng hồ lỗi'");
		doi.put("loai_su_co", "'Đồng hồ hỏng'");
		doi.put("chi_so_hien_tai", "NULL");
		doi.putAll(them);
		return doi;
	}

	private static String banGhiXacMinh(Map<String, String> doi) {
		Map<String, String> cot = new LinkedHashMap<>();
		cot.put("ma_dong_ho", "d.ma_dong_ho");
		cot.put("ma_nv_ky_thuat", "k.ma_nv");
		cot.put("ky_ghi_chi_so", "'2020-01'");
		cot.put("chi_so_ky_truoc", "100");
		cot.put("chi_so_hien_tai", "150");
		cot.put("trang_thai_ghi", "'Chờ xác minh ngoại lệ'");
		cot.put("ghi_chu_bat_thuong", "'x'");
		cot.putAll(doi);
		return "INSERT INTO bang_ghi_chi_so (" + String.join(", ", cot.keySet()) + ") SELECT "
				+ String.join(", ", cot.values()) + " FROM dong_ho_tieu_thu d CROSS JOIN nhan_vien_ky_thuat k"
				+ " WHERE d.so_seri = 'SEED-DH-007' LIMIT 1";
	}

	// Spec 0016, AC-13
	@Test
	void seedPhuongTienPhuDuLoaiVaTrangThai() {
		assertThat(count("SELECT count(*) FROM phuong_tien")).isEqualTo(9);
		assertThat(count("SELECT count(DISTINCT loai_phuong_tien) FROM phuong_tien")).isEqualTo(4);
		assertThat(count("SELECT count(DISTINCT trang_thai_dang_ky) FROM phuong_tien")).isEqualTo(5);
		assertThat(count("SELECT count(*) FROM phuong_tien WHERE loai_phuong_tien = 'Xe đạp' AND bien_so IS NULL"))
			.isEqualTo(1);
		assertThat(count("""
				SELECT count(*) FROM phuong_tien p WHERE NOT EXISTS (
					SELECT 1 FROM ho_so_cu_tru h WHERE h.ma_can_ho = p.ma_can_ho AND h.ma_cu_dan = p.ma_cu_dan_so_huu
					AND h.trang_thai_ho_so = 'Hợp lệ')""")).isZero();
		assertThat(count("""
				SELECT count(*) FROM phuong_tien
				WHERE trang_thai_dang_ky IN ('Tạm dừng', 'Từ chối') AND ly_do_trang_thai IS NULL""")).isZero();
	}

	// Spec 0008, AC-18
	@Test
	void v12CoCotPhaiDoiMatKhauVaExtensionUnaccent() {
		assertThat(this.jdbc.queryForObject("""
				SELECT data_type || ' ' || is_nullable || ' ' || column_default FROM information_schema.columns
				WHERE table_name = 'nguoi_dung_he_thong' AND column_name = 'phai_doi_mat_khau'""", String.class))
			.isEqualTo("boolean NO false");
		assertThat(count("SELECT count(*) FROM nguoi_dung_he_thong WHERE so_dien_thoai LIKE '09000000%' "
				+ "AND phai_doi_mat_khau"))
			.isZero();
		assertThat(this.jdbc.queryForObject("SELECT unaccent('Đặng Nguyễn')", String.class)).isEqualTo("Dang Nguyen");
	}

	// Spec 0024, AC-17: V27 tạo lịch sử trạng thái thẻ xe và nạp mỗi xe một dòng
	@Test
	void v27CoLichSuTrangThaiPhuongTienVaBangDoanTinhPhi() {
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'lich_su_trang_thai_phuong_tien'::regclass",
				String.class))
			.contains("chk_lich_su_phuong_tien_ma", "fk_lich_su_phuong_tien", "chk_lich_su_phuong_tien_trang_thai");
		assertThat(this.jdbc
			.queryForList("SELECT conname FROM pg_constraint WHERE conrelid = 'doan_tinh_phi'::regclass", String.class))
			.contains("pk_doan_tinh_phi", "chk_doan_tinh_phi_nguon", "chk_doan_tinh_phi_ban_ghi",
					"fk_doan_tinh_phi_tbp", "fk_doan_tinh_phi_ban_ghi");
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'chi_tiet_khoan_phi'::regclass", String.class))
			.contains("chk_ctkp_bac", "chk_ctkp_khoan_phi", "uq_ctkp_thongbao_thutu", "chk_ctkp_thanhtien_nguyen")
			.doesNotContain("fk_ctkp_bgcs");
		assertThat(this.jdbc.queryForList(
				"SELECT column_name FROM information_schema.columns WHERE table_name = 'thong_bao_phi'", String.class))
			.contains("tinh_luc");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'thong_bao_phi'",
				String.class))
			.contains("idx_thong_bao_phi_ky");
	}

	// Spec 0026, AC-18: V28 thêm cột phát hành, CHECK đồng bộ và bảng hàng đợi thư
	@Test
	void v28CoCotPhatHanhRangBuocVaBangThuBaoPhi() {
		assertThat(this.jdbc.queryForList(
				"SELECT column_name FROM information_schema.columns WHERE table_name = 'thong_bao_phi'", String.class))
			.contains("phat_hanh_luc", "ma_ke_toan_phat_hanh");
		assertThat(this.jdbc
			.queryForList("SELECT conname FROM pg_constraint WHERE conrelid = 'thong_bao_phi'::regclass", String.class))
			.contains("chk_tbp_phathanh_dongbo", "fk_tbp_ketoan_phathanh");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'thong_bao_phi'",
				String.class))
			.contains("idx_tbp_ketoan_phathanh");
		assertThat(this.jdbc.queryForList("SELECT conname FROM pg_constraint WHERE conrelid = 'thu_bao_phi'::regclass",
				String.class))
			.contains("chk_thu_bao_phi_ma", "uq_thu_bao_phi_lan", "chk_thu_bao_phi_trang_thai", "chk_thu_bao_phi_xu_ly",
					"chk_thu_bao_phi_loi", "fk_thu_bao_phi_tbp", "fk_thu_bao_phi_cudan");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'thu_bao_phi'",
				String.class))
			.contains("idx_thu_bao_phi_tbp", "idx_thu_bao_phi_cudan", "idx_thu_bao_phi_cho");
	}

	// Spec 0026, AC-18: bản nháp không được có dấu vết phát hành, thông báo đã phát hành
	// phải có đủ ba cột
	@ParameterizedTest(name = "{0}")
	@MethodSource("trangThaiPhatHanhLech")
	@Transactional
	void dbTuChoiTrangThaiPhatHanhLechVoiBaCot(String cot, String giaTri) {
		assertViPham(CHECK_VIOLATION, "chk_tbp_phathanh_dongbo", () -> this.jdbc.update("""
				INSERT INTO thong_bao_phi (ma_can_ho, ma_ke_toan, ky_tinh_phi, han_thanh_toan, tinh_luc, %s)
				SELECT 'A-0101', (SELECT ma_nv FROM ke_toan LIMIT 1), '2031-01', DATE '2031-02-01', now(), %s"""
			.formatted(cot, giaTri)));
	}

	static Stream<Arguments> trangThaiPhatHanhLech() {
		return Stream.of(Arguments.of("phat_hanh_luc", "now()"),
				Arguments.of("trang_thai_phat_hanh, ngay_phat_hanh", "'Đã phát hành', DATE '2031-01-05'"));
	}

	// AC-7
	@Test
	void boProfileSeedTrenDatabaseDaSeedVanMigrateDuoc() {
		Flyway flyway = Flyway.configure()
			.dataSource(this.dataSource)
			.locations("classpath:db/migration")
			.placeholderReplacement(false)
			.ignoreMigrationPatterns("*:future", "repeatable:missing")
			.load();
		flyway.validate();
		flyway.migrate();
	}

	// Spec 0021, AC-1
	@Test
	void v24CoRangBuocVaIndexCuaKhoTep() {
		assertThat(this.jdbc.queryForList("SELECT conname FROM pg_constraint WHERE conrelid = 'tep_luu_tru'::regclass",
				String.class))
			.contains("chk_tep_luu_tru_ma", "chk_tlt_muc_dich", "chk_tlt_loai_noi_dung", "chk_tlt_dung_luong",
					"chk_tlt_sha256", "uq_tlt_khoa_luu_tru", "fk_tlt_nguoi_tai");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'tep_luu_tru'",
				String.class))
			.contains("idx_tep_luu_tru_ma_nguoi_tai", "idx_tlt_chua_gan");
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'bang_ghi_chi_so'::regclass", String.class))
			.contains("fk_bgcs_anh_minh_chung", "uq_bgcs_anh_minh_chung");
	}

	// Spec 0021, AC-1: mỗi CHECK mới một ca
	@ParameterizedTest(name = "{0}")
	@MethodSource("tepSai")
	@Transactional
	void dbTuChoiTepSai(String rangBuoc, Map<String, String> doi) {
		assertViPham(CHECK_VIOLATION, rangBuoc, () -> this.jdbc.update(chenTep(doi)));
	}

	static Stream<Arguments> tepSai() {
		return Stream.of(Arguments.of("chk_tep_luu_tru_ma", Map.of("ma_tep", "'TEP1'")),
				Arguments.of("chk_tlt_muc_dich", Map.of("muc_dich", "'Khác'")),
				Arguments.of("chk_tlt_loai_noi_dung", Map.of("loai_noi_dung", "'text/html'")),
				Arguments.of("chk_tlt_dung_luong", Map.of("dung_luong_byte", "0")),
				Arguments.of("chk_tlt_sha256", Map.of("sha256", "repeat('G', 64)")));
	}

	// Spec 0021, AC-1: UNIQUE và khóa ngoại mới
	@Test
	@Transactional
	void dbTuChoiTrungKhoaTep() {
		this.jdbc.update(chenTep(Map.of("ma_tep", "'TLT90000001'")));
		assertViPham("23505", "uq_tlt_khoa_luu_tru",
				() -> this.jdbc.update(chenTep(Map.of("ma_tep", "'TLT90000002'"))));
	}

	@Test
	@Transactional
	void dbTuChoiNguoiTaiLa() {
		assertViPham("23503", "fk_tlt_nguoi_tai",
				() -> this.jdbc.update(chenTep(Map.of("ma_nguoi_tai", "'ND99999999'"))));
	}

	@Test
	@Transactional
	void dbTuChoiAnhKhongCoTep() {
		assertViPham("23503", "fk_bgcs_anh_minh_chung",
				() -> this.jdbc.update("UPDATE bang_ghi_chi_so SET anh_minh_chung = 'TLT99999999'"
						+ " WHERE ma_ban_ghi = (SELECT min(ma_ban_ghi) FROM bang_ghi_chi_so)"));
	}

	@Test
	@Transactional
	void dbTuChoiHaiBanGhiChungMotAnh() {
		this.jdbc.update(chenTep(Map.of("ma_tep", "'TLT90000001'")));
		assertViPham("23505", "uq_bgcs_anh_minh_chung",
				() -> this.jdbc.update("UPDATE bang_ghi_chi_so SET anh_minh_chung = 'TLT90000001' WHERE ma_ban_ghi IN"
						+ " (SELECT ma_ban_ghi FROM bang_ghi_chi_so ORDER BY ma_ban_ghi LIMIT 2)"));
	}

	// Spec 0039, AC-1: hai giá trị mới của kho tệp được nhận
	@Test
	@Transactional
	void khoTepNhanMucDichVaLoaiVideoMoi() {
		assertThat(this.jdbc.update(chenTep(Map.of("ma_tep", "'TLT90000001'", "muc_dich", "'Minh chứng sự cố'",
				"loai_noi_dung", "'video/mp4'", "khoa_luu_tru", "'2026/12/mp4'"))))
			.isEqualTo(1);
		assertThat(this.jdbc.update(chenTep(Map.of("ma_tep", "'TLT90000002'", "muc_dich", "'Minh chứng sự cố'",
				"loai_noi_dung", "'video/quicktime'", "khoa_luu_tru", "'2026/12/mov'"))))
			.isEqualTo(1);
	}

	// Spec 0039, AC-1: bảng nối tep_dinh_kem
	@Test
	void v37DoiTepDinhKemThanhBangNoi() {
		assertThat(this.jdbc.queryForList(
				"SELECT column_name FROM information_schema.columns WHERE table_name = 'tep_dinh_kem'", String.class))
			.contains("ma_tep_luu_tru")
			.doesNotContain("ten_tep", "dinh_dang", "dung_luong_mb", "duong_dan_luu_tru");
		assertThat(this.jdbc.queryForList("SELECT conname FROM pg_constraint WHERE conrelid = 'tep_dinh_kem'::regclass",
				String.class))
			.contains("fk_tdk_tep_luu_tru", "uq_tdk_tep_luu_tru", "chk_tep_vaitro", "chk_tep_xor")
			.doesNotContain("chk_tep_dungluong");
	}

	@Test
	@Transactional
	void dbTuChoiTepDinhKemTroToiTepKhongCo() {
		String ticket = chenPhieu();
		assertViPham("23503", "fk_tdk_tep_luu_tru", () -> this.jdbc.update(chenTepDinhKem(ticket, "'TLT99999999'")));
	}

	@Test
	@Transactional
	void dbTuChoiHaiTepDinhKemChungMotTep() {
		String ticket = chenPhieu();
		this.jdbc.update(chenTep(Map.of("ma_tep", "'TLT90000001'", "muc_dich", "'Minh chứng sự cố'")));
		this.jdbc.update(chenTepDinhKem(ticket, "'TLT90000001'"));
		assertViPham("23505", "uq_tdk_tep_luu_tru", () -> this.jdbc.update(chenTepDinhKem(ticket, "'TLT90000001'")));
	}

	private String chenPhieu() {
		return this.jdbc.queryForObject("""
				INSERT INTO phieu_yeu_cau_ho_tro (phan_loai_su_co, tieu_de, mo_ta_chi_tiet)
				VALUES ('Kỹ thuật', 'Tiêu đề thử', 'Mô tả thử cho tệp đính kèm') RETURNING ma_ticket""", String.class);
	}

	private static String chenTepDinhKem(String maTicket, String maTepLuuTru) {
		return "INSERT INTO tep_dinh_kem (ma_ticket, vai_tro_tep, ma_tep_luu_tru) VALUES ('" + maTicket
				+ "', 'Ảnh hiện trạng sự cố', " + maTepLuuTru + ")";
	}

	private static String chenTep(Map<String, String> doi) {
		Map<String, String> cot = new LinkedHashMap<>();
		cot.put("muc_dich", "'Ảnh chỉ số'");
		cot.put("loai_noi_dung", "'image/jpeg'");
		cot.put("dung_luong_byte", "1");
		cot.put("sha256", "repeat('a', 64)");
		cot.put("khoa_luu_tru", "'2026/11/thu'");
		cot.put("ma_nguoi_tai", "(SELECT min(ma_nguoi_dung) FROM nguoi_dung_he_thong)");
		cot.put("tai_luc", "now()");
		cot.putAll(doi);
		return "INSERT INTO tep_luu_tru (" + String.join(", ", cot.keySet()) + ") VALUES ("
				+ String.join(", ", cot.values()) + ")";
	}

	// Spec 0023, AC-1, AC-2
	@Test
	void v26CoRangBuocVaIndexCuaBieuPhi() {
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'bieu_phi_dich_vu'::regclass", String.class))
			.contains("chk_bieu_phi_trang_thai", "chk_bieu_phi_loai_dich_vu", "chk_bieu_phi_loai_phuong_tien",
					"chk_bieu_phi_don_gia", "chk_bieu_phi_don_vi_tinh", "chk_bieu_phi_ngay_dau_thang",
					"chk_bieu_phi_huy", "fk_bieu_phi_ke_toan_huy")
			.doesNotContain("chk_bieuphi_dongia", "chk_bieuphi_trangthai");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'bieu_phi_dich_vu'",
				String.class))
			.contains("uq_bieu_phi_khoan_ngay", "idx_bieu_phi_dich_vu_ma_ke_toan_huy");
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'bac_gia_bieu_phi'::regclass", String.class))
			.contains("pk_bac_gia_bieu_phi", "fk_bac_gia_bieu_phi_bieu_phi", "chk_bac_gia_thu_tu",
					"chk_bac_gia_den_muc", "chk_bac_gia_don_gia");
	}

	// Spec 0023, AC-1
	@ParameterizedTest(name = "{0}")
	@MethodSource("bieuPhiSai")
	@Transactional
	void dbTuChoiBieuPhiSai(String truongHop, Map<String, String> doi) {
		assertSqlState(CHECK_VIOLATION, () -> this.jdbc.update(chenBieuPhi(doi)));
	}

	static Stream<Arguments> bieuPhiSai() {
		return Stream.of(Arguments.of("trạng thái lạ", Map.of("trang_thai_hieu_luc", "'Đang áp dụng'")),
				Arguments.of("loại dịch vụ lạ", Map.of("loai_dich_vu", "'Rác'")),
				Arguments.of("gửi xe thiếu loại phương tiện",
						Map.of("loai_dich_vu", "'Gửi xe'", "don_vi_tinh", "'xe'")),
				Arguments.of("phí quản lý có loại phương tiện", Map.of("loai_phuong_tien", "'Ô tô'")),
				Arguments.of("loại phương tiện lạ",
						Map.of("loai_dich_vu", "'Gửi xe'", "don_vi_tinh", "'xe'", "loai_phuong_tien", "'Xe tải'")),
				Arguments.of("đơn giá âm", Map.of("don_gia_dinh_muc", "-1")),
				Arguments.of("đơn giá quá trần", Map.of("don_gia_dinh_muc", "10000001")),
				Arguments.of("đơn giá có phần lẻ", Map.of("don_gia_dinh_muc", "8000.5")),
				Arguments.of("phí quản lý thiếu đơn giá", Map.of("don_gia_dinh_muc", "NULL")),
				Arguments.of("điện có đơn giá", Map.of("loai_dich_vu", "'Điện'", "don_vi_tinh", "'kWh'")),
				Arguments.of("đơn vị tính sai loại", Map.of("don_vi_tinh", "'kWh'")),
				Arguments.of("ngày hiệu lực không phải ngày 1", Map.of("ngay_hieu_luc", "DATE '2040-01-15'")),
				Arguments.of("đã ban hành mà có lý do hủy", Map.of("ly_do_huy", "'x'")),
				Arguments.of("đã hủy thiếu ba cột hủy", Map.of("trang_thai_hieu_luc", "'Đã hủy'")));
	}

	// Spec 0023, AC-1: NULLS NOT DISTINCT chặn hai bản phí quản lý cùng ngày dù
	// loai_phuong_tien cùng NULL
	@Test
	@Transactional
	void haiBanDaBanHanhCungKhoanCungNgayBiChan() {
		this.jdbc.update(chenBieuPhi(Map.of()));
		assertViPham("23505", "uq_bieu_phi_khoan_ngay", () -> this.jdbc.update(chenBieuPhi(Map.of())));
	}

	// Spec 0023, AC-1: bản đã hủy và bản đã ban hành cùng khoản cùng ngày thì được
	@Test
	@Transactional
	void banDaHuyVaBanDaBanHanhCungNgayDuocPhep() {
		this.jdbc.update(chenBieuPhi(Map.of()));
		this.jdbc.update(chenBieuPhi(Map.of("trang_thai_hieu_luc", "'Đã hủy'", "ly_do_huy", "'Nhập nhầm'", "huy_luc",
				"now()", "ma_ke_toan_huy", "(SELECT ma_nv FROM ke_toan LIMIT 1)")));
		assertThat(count("SELECT count(*) FROM bieu_phi_dich_vu WHERE ngay_hieu_luc = DATE '2040-01-01'")).isEqualTo(2);
	}

	// Spec 0023, AC-2
	@ParameterizedTest(name = "{0}")
	@MethodSource("bacGiaSai")
	@Transactional
	void dbTuChoiBacGiaSai(String truongHop, String thuTu, String denMuc, String donGia) {
		this.jdbc
			.update(chenBieuPhi(Map.of("loai_dich_vu", "'Điện'", "don_vi_tinh", "'kWh'", "don_gia_dinh_muc", "NULL")));
		assertSqlState(CHECK_VIOLATION, () -> this.jdbc.update("""
				INSERT INTO bac_gia_bieu_phi (ma_bieu_phi, thu_tu, den_muc, don_gia)
				SELECT ma_bieu_phi, %s, %s, %s FROM bieu_phi_dich_vu WHERE ngay_hieu_luc = DATE '2040-01-01'"""
			.formatted(thuTu, denMuc, donGia)));
	}

	static Stream<Arguments> bacGiaSai() {
		return Stream.of(Arguments.of("thứ tự 0", "0", "NULL", "1000"), Arguments.of("thứ tự 11", "11", "NULL", "1000"),
				Arguments.of("ngưỡng 0", "1", "0", "1000"), Arguments.of("ngưỡng quá trần", "1", "100001", "1000"),
				Arguments.of("giá âm", "1", "50", "-1"), Arguments.of("giá có phần lẻ", "1", "50", "1000.5"));
	}

	// Spec 0023, AC-2: không xóa được bản còn dòng bậc
	@Test
	@Transactional
	void khongXoaDuocBieuPhiConBac() {
		this.jdbc
			.update(chenBieuPhi(Map.of("loai_dich_vu", "'Điện'", "don_vi_tinh", "'kWh'", "don_gia_dinh_muc", "NULL")));
		this.jdbc.update("""
				INSERT INTO bac_gia_bieu_phi (ma_bieu_phi, thu_tu, den_muc, don_gia)
				SELECT ma_bieu_phi, 1, NULL, 1900 FROM bieu_phi_dich_vu WHERE ngay_hieu_luc = DATE '2040-01-01'""");
		assertSqlState(RESTRICT_VIOLATION,
				() -> this.jdbc.update("DELETE FROM bieu_phi_dich_vu WHERE ngay_hieu_luc = DATE '2040-01-01'"));
	}

	private static String chenBieuPhi(Map<String, String> doi) {
		Map<String, String> cot = new LinkedHashMap<>();
		cot.put("ma_ke_toan_cau_hinh", "(SELECT ma_nv FROM ke_toan LIMIT 1)");
		cot.put("ten_bieu_phi", "'Phí quản lý'");
		cot.put("loai_dich_vu", "'Phí quản lý'");
		cot.put("don_gia_dinh_muc", "8000");
		cot.put("don_vi_tinh", "'m²'");
		cot.put("ngay_hieu_luc", "DATE '2040-01-01'");
		cot.putAll(doi);
		return "INSERT INTO bieu_phi_dich_vu (" + String.join(", ", cot.keySet()) + ") VALUES ("
				+ String.join(", ", cot.values()) + ")";
	}

	private void assertViPham(String sqlState, String rangBuoc, ThrowingCallable viec) {
		assertThatThrownBy(viec).satisfies(ex -> {
			assertThat(LoiCoSoDuLieu.sqlState(ex)).contains(sqlState);
			assertThat(LoiCoSoDuLieu.tenRangBuoc(ex)).contains(rangBuoc);
		});
	}

	// AC-1, AC-3; spec 0009 thêm dang_nhap_sai_dinh_danh, spec 0028 thêm
	// yeu_cau_thanh_toan_cong, spec 0031 thêm yeu_cau_dat_lai_ip,
	// spec 0035 thêm canh_bao_ip_da_gui, spec 0037 thêm tom_tat_canh_bao_ip và
	// canh_bao_ip_bi_bo, spec 0038 thêm lich_su_phieu_ho_tro, spec 0041 thêm
	// dot_gop_canh_bao_ip
	@Test
	void flywayTaoDuNamMuoiLamBang() {
		List<String> bang = tenCacBang();
		assertThat(bang).hasSize(57)
			.contains("quan_tri_vien", "nhan_vien_bao_ve", "phien_dang_nhap", "yeu_cau_dat_lai_mat_khau",
					"dang_nhap_sai_dinh_danh", "dang_nhap_sai_ip", "phan_cong_toa_nha", "bac_gia_bieu_phi",
					"yeu_cau_thanh_toan_cong", "yeu_cau_dat_lai_ip", "canh_bao_ip_da_gui", "tom_tat_canh_bao_ip",
					"canh_bao_ip_bi_bo", "lich_su_phieu_ho_tro", "dot_gop_canh_bao_ip");
	}

	// AC-3
	@Test
	void nguoiDungCoCacCotChoXacThuc() {
		List<String> cot = this.jdbc.queryForList("""
				SELECT column_name FROM information_schema.columns
				WHERE table_schema = 'public' AND table_name = 'nguoi_dung_he_thong'""", String.class);
		assertThat(cot).contains("so_lan_dang_nhap_sai", "khoa_tam_den", "dang_nhap_cuoi_luc", "doi_mat_khau_luc",
				"tao_luc", "cap_nhat_luc", "phien_ban");
	}

	// AC-2
	@Test
	void khongCotThoiDiemNaoThieuMuiGio() {
		List<String> cot = this.jdbc.queryForList("""
				SELECT table_name || '.' || column_name FROM information_schema.columns
				WHERE table_schema = 'public' AND data_type = 'timestamp without time zone'
				AND table_name <> 'flyway_schema_history'""", String.class);
		assertThat(cot).isEmpty();
	}

	// AC-2, AC-4: 43 bảng có tiền tố (cả yêu cầu cổng của spec 0028, cảnh báo IP của
	// 0035, hàng chờ và thư tóm tắt của 0037, lịch sử phiếu hỗ trợ của 0038), mỗi bảng
	// một
	// sequence,
	// cộng seq_phieu_thu của spec 0027
	@Test
	void moiBangCoTienToCoMotSequence() {
		assertThat(
				count("SELECT count(*) FROM pg_sequences WHERE schemaname = 'public' AND sequencename LIKE 'seq\\_%'"))
			.isEqualTo(46);
	}

	// AC-2: mục sửa 7, mọi cột khóa ngoại có index bắt đầu bằng nó
	@Test
	void moiCotKhoaNgoaiDeuCoIndex() {
		List<String> thieuIndex = this.jdbc.queryForList("""
				SELECT c.conrelid::regclass || '.' || a.attname
				FROM pg_constraint c
				JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
				WHERE c.contype = 'f' AND c.connamespace = 'public'::regnamespace
				AND NOT EXISTS (
					SELECT 1 FROM pg_index i WHERE i.indrelid = c.conrelid AND i.indkey[0] = c.conkey[1])""",
				String.class);
		assertThat(thieuIndex).isEmpty();
	}

	// AC-2
	@Test
	void cacCotTenVaTieuDeDungCollationTiengViet() {
		List<String> cot = this.jdbc.queryForList("""
				SELECT table_name || '.' || column_name FROM information_schema.columns
				WHERE table_schema = 'public' AND collation_name = 'vi-VN-x-icu'""", String.class);
		assertThat(cot).containsExactlyInAnyOrder("nguoi_dung_he_thong.ho_ten", "toa_nha.ten_toa_nha",
				"khu_vuc_dung_chung.ten_khu_vuc", "bieu_phi_dich_vu.ten_bieu_phi", "chi_tiet_khoan_phi.ten_khoan_muc",
				"chi_tiet_khoan_phi.ghi_chu", "tien_ich_noi_khu.ten_tien_ich", "thiet_bi_ky_thuat.ten_thiet_bi",
				"mau_checklist.ten_checklist", "hang_muc_checklist.ten_hang_muc_kiem_tra",
				"ke_hoach_bao_tri.ten_ke_hoach", "phieu_yeu_cau_ho_tro.tieu_de", "phieu_yeu_cau_ho_tro.vi_tri",
				"thong_bao_van_hanh.tieu_de", "dot_khao_sat.tieu_de", "can_ho.tien_ich_ly_do", "tep_luu_tru.ten_goc",
				"giao_dich_thanh_toan.ghi_chu_doi_soat", "giao_dich_thanh_toan.ly_do_huy");
	}

	// AC-9
	@Test
	@Transactional
	void sapXepTenTiengVietDungThuTu() {
		this.jdbc.execute("CREATE TEMP TABLE thu_sap_xep (ho_ten VARCHAR(100) COLLATE \"vi-VN-x-icu\") ON COMMIT DROP");
		this.jdbc.update("INSERT INTO thu_sap_xep (ho_ten) VALUES ('Đào'), ('Bình'), ('Ánh'), ('Dương'), ('Anh')");
		assertThat(this.jdbc.queryForList("SELECT ho_ten FROM thu_sap_xep ORDER BY ho_ten", String.class))
			.containsExactly("Anh", "Ánh", "Bình", "Dương", "Đào");
	}

	// AC-9: trên chính cột ho_ten, ORDER BY không cần ghi COLLATE
	@Test
	@Transactional
	void sapXepHoTenNguoiDungTheoTiengViet() {
		this.jdbc
			.update("""
					INSERT INTO nguoi_dung_he_thong (ho_ten, so_dien_thoai, email, mat_khau_hash) VALUES
					('Đào', '0922000001', 'z1@chungcu.test', '{noop}x'), ('Bình', '0922000002', 'z2@chungcu.test', '{noop}x'),
					('Ánh', '0922000003', 'z3@chungcu.test', '{noop}x'), ('Dương', '0922000004', 'z4@chungcu.test', '{noop}x'),
					('Anh', '0922000005', 'z5@chungcu.test', '{noop}x')""");
		assertThat(this.jdbc.queryForList(
				"SELECT ho_ten FROM nguoi_dung_he_thong WHERE so_dien_thoai LIKE '0922%' ORDER BY ho_ten",
				String.class))
			.containsExactly("Anh", "Ánh", "Bình", "Dương", "Đào");
	}

	private Map<String, Integer> soDongMoiBang() {
		Map<String, Integer> soDong = new TreeMap<>();
		for (String bang : tenCacBang()) {
			soDong.put(bang, count("SELECT count(*) FROM " + bang));
		}
		return soDong;
	}

	private List<String> tenCacBang() {
		return this.jdbc.queryForList(
				"""
						SELECT table_name FROM information_schema.tables
						WHERE table_schema = 'public' AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history'""",
				String.class);
	}

	private int count(String sql) {
		Integer value = this.jdbc.queryForObject(sql, Integer.class);
		return (value != null) ? value : 0;
	}

	private static void assertSqlState(String expected, Runnable action) {
		assertThatThrownBy(action::run).satisfies((ex) -> assertThat(sqlState(ex)).isEqualTo(expected));
	}

	private static String sqlState(Throwable ex) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sql) {
				return sql.getSQLState();
			}
		}
		return null;
	}

	// Spec 0027, AC-19: V29 thêm cột thu tiền mặt, CHECK, UNIQUE và sequence số phiếu
	@Test
	void v29CoCotThuTienMatRangBuocVaSequencePhieuThu() {
		assertThat(this.jdbc.queryForList(
				"SELECT column_name FROM information_schema.columns WHERE table_name = 'giao_dich_thanh_toan'",
				String.class))
			.contains("ma_ke_toan_thu", "ma_yeu_cau_thu", "phan_loai_luc", "ghi_chu_doi_soat", "ly_do_huy",
					"ma_ke_toan_huy", "huy_luc");
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'giao_dich_thanh_toan'::regclass", String.class))
			.contains("chk_gdt_sotien_nguyen", "chk_gdt_tien_mat", "chk_gdt_tien_mat_thong_bao", "chk_gdt_huy",
					"chk_gdt_thanh_cong_ket_qua", "uq_gdt_yeu_cau_thong_bao");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'giao_dich_thanh_toan'",
				String.class))
			.contains("uq_gdt_phieu_thong_bao", "idx_gdt_tham_chieu", "idx_gdt_trang_thai", "idx_gdt_ketoan_thu",
					"idx_gdt_ketoan_huy");
		assertThat(count("SELECT count(*) FROM pg_sequences WHERE sequencename = 'seq_phieu_thu'")).isEqualTo(1);
	}

	// Spec 0028, AC-18: V30 thêm bảng yêu cầu cổng, CHECK cho giao dịch cổng và mã kiểm
	// tra
	// biên nhận
	@Test
	void v30CoBangYeuCauCongVaRangBuocGiaoDichCong() {
		assertThat(this.jdbc.queryForList(
				"SELECT column_name FROM information_schema.columns WHERE table_name = 'yeu_cau_thanh_toan_cong'",
				String.class))
			.contains("ma_yeu_cau", "ma_thong_bao_phi", "ma_cu_dan", "so_tien", "tao_luc", "het_han_luc", "trang_thai",
					"url_thanh_toan", "ma_giao_dich", "ma_phan_hoi_cong", "ma_giao_dich_cong", "ngan_hang",
					"phan_hoi_luc", "tham_so_phan_hoi");
		assertThat(this.jdbc.queryForList(
				"SELECT conname FROM pg_constraint WHERE conrelid = 'giao_dich_thanh_toan'::regclass", String.class))
			.contains("chk_gdt_cong", "chk_gdt_huy", "chk_gdt_xac_nhan")
			.doesNotContain("chk_gdt_xac_nhan_tien_mat");
		assertThat(this.jdbc.queryForList("SELECT indexname FROM pg_indexes WHERE tablename IN "
				+ "('giao_dich_thanh_toan', 'yeu_cau_thanh_toan_cong')", String.class))
			.contains("uq_gdt_tham_chieu_cong", "uq_yctt_dang_mo", "idx_yctt_thong_bao", "idx_yctt_cu_dan");
		assertThat(this.jdbc.queryForList(
				"SELECT column_name FROM information_schema.columns WHERE table_name = 'bien_nhan_dien_tu'",
				String.class))
			.contains("ma_kiem_tra");
		assertThat(count("SELECT count(*) FROM pg_sequences WHERE sequencename = 'seq_yeu_cau_thanh_toan_cong'"))
			.isEqualTo(1);
	}

}
