package vn.edu.hust.chungcu.thongbaophi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.auth.AuthApi;

/**
 * Tra cứu thông báo phí trên dữ liệu mẫu (spec 0025). Dữ liệu mẫu: A-0101 kỳ 2026-03 đã
 * thanh toán, A-0101 kỳ 2026-04 đã thu 300.000 (hạn 2026-05-15), A-0201 kỳ 2026-03 gửi
 * thất bại chưa thu (hạn 2026-04-15), A-0201 kỳ 2026-04 bản nháp. Hôm nay mặc định
 * 2026-11-16.
 */
class TraCuuThongBaoPhiIntegrationTest extends TinhPhiTestBase {

	private static final String BASE = "/api/v1/billing-notices";

	private static final String BQT_VA_CU_DAN = "0900000006";

	private static final String CU_DAN_A0201 = "0900000007";

	/** Gọi GET với tham số lặp lại được: {@code kv} là cặp tên, giá trị. */
	private ResultActions lay(String token, String path, String... kv) throws Exception {
		var yeuCau = MockMvcRequestBuilders.get(path).cookie(new Cookie("access_token", token));
		for (int i = 0; i < kv.length; i += 2) {
			yeuCau = yeuCau.param(kv[i], kv[i + 1]);
		}
		return this.mockMvc.perform(yeuCau);
	}

	private String ma(String maCanHo, String ky) {
		return this.jdbc.queryForObject(
				"SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE ma_can_ho = ? AND ky_tinh_phi = ?", String.class,
				maCanHo, ky);
	}

	private String tokenLuc(String soDienThoai, String instant) throws Exception {
		this.clock.set(Instant.parse(instant));
		return new AuthApi(this.mockMvc).accessToken(soDienThoai);
	}

	private List<String> maCanKy(JsonNode data) {
		List<String> ketQua = new ArrayList<>();
		data.get("items").forEach(i -> ketQua.add(i.get("maCanHo").asString() + "/" + i.get("kyTinhPhi").asString()));
		return ketQua;
	}

	// AC-1, AC-3, AC-5, AC-12: kế toán lọc nợ đọng nhận thông báo 2 và 3 của dữ liệu mẫu
	@Test
	void keToanLocNoDongVaTongHop() throws Exception {
		JsonNode trang = data(lay(this.keToan, BASE, "trangThaiThanhToan", "Nợ đọng", "sort", "duNoConLai,desc")
			.andExpect(status().isOk()));
		assertThat(trang.get("totalItems").asInt()).isEqualTo(2);
		assertThat(maCanKy(trang)).containsExactly("A-0201/2026-03", "A-0101/2026-04");
		JsonNode dau = trang.get("items").get(1);
		assertThat(dau.get("trangThaiThanhToan").asString()).isEqualTo("Nợ đọng");
		assertThat(dau.get("soTienDaThu").decimalValue()).isEqualByComparingTo("300000");
		assertThat(dau.get("duNoConLai").decimalValue()).isEqualByComparingTo("304000");
		assertThat(dau.get("soNgayQuaHan").asInt()).isEqualTo(185);
		assertThat(dau.get("maToaNha").asString()).isEqualTo("A");
		JsonNode tong = data(
				lay(this.keToan, BASE + "/summary", "trangThaiThanhToan", "Nợ đọng").andExpect(status().isOk()));
		assertThat(tong.get("soThongBao").asInt()).isEqualTo(2);
		assertThat(tong.get("tongPhaiThu").decimalValue()).isEqualByComparingTo("1208000");
		assertThat(tong.get("tongDaThu").decimalValue()).isEqualByComparingTo("300000");
		assertThat(tong.get("tongDuNo").decimalValue()).isEqualByComparingTo("908000");
		JsonNode tatCa = data(lay(this.keToan, BASE + "/summary").andExpect(status().isOk()));
		assertThat(tatCa.get("soThongBao").asInt()).isEqualTo(4);
		assertThat(tatCa.get("tongDuNo").decimalValue()).isEqualByComparingTo("1512000");
	}

	// AC-6: biên nợ đọng theo Clock cố định
	@Test
	void noDongDungBien() throws Exception {
		// hạn 2026-05-15, hôm nay 2026-05-15: chưa nợ đọng
		String homHan = tokenLuc(KE_TOAN, "2026-05-15T05:00:00Z");
		JsonNode a = data(lay(homHan, BASE, "kyTinhPhi", "2026-04", "maToaNha", "A").andExpect(status().isOk()));
		assertThat(a.get("items").get(0).get("maCanHo").asString()).isEqualTo("A-0101");
		assertThat(a.get("items").get(0).get("trangThaiThanhToan").asString()).isEqualTo("Đã thanh toán một phần");
		assertThat(a.get("items").get(0).get("soNgayQuaHan").isNull()).isTrue();
		// bản nháp quá hạn không bao giờ nợ đọng
		assertThat(a.get("items").get(1).get("trangThaiPhatHanh").asString()).isEqualTo("Bản nháp");
		assertThat(a.get("items").get(1).get("trangThaiThanhToan").asString()).isEqualTo("Chưa thanh toán");
		String hanSau = tokenLuc(KE_TOAN, "2026-05-16T05:00:00Z");
		JsonNode b = data(lay(hanSau, BASE, "kyTinhPhi", "2026-04").andExpect(status().isOk()));
		assertThat(b.get("items").get(0).get("trangThaiThanhToan").asString()).isEqualTo("Nợ đọng");
		assertThat(b.get("items").get(0).get("soNgayQuaHan").asInt()).isEqualTo(1);
		assertThat(b.get("items").get(1).get("trangThaiThanhToan").asString()).isEqualTo("Chưa thanh toán");
		// dư nợ 0 không bao giờ nợ đọng; gửi thất bại quá hạn còn dư nợ là nợ đọng
		JsonNode c = data(lay(hanSau, BASE, "kyTinhPhi", "2026-03").andExpect(status().isOk()));
		assertThat(c.get("items").get(0).get("trangThaiThanhToan").asString()).isEqualTo("Đã thanh toán");
		assertThat(c.get("items").get(1).get("trangThaiPhatHanh").asString()).isEqualTo("Gửi thông báo thất bại");
		assertThat(c.get("items").get(1).get("trangThaiThanhToan").asString()).isEqualTo("Nợ đọng");
		assertThat(this.jdbc
			.queryForObject("SELECT count(*) FROM thong_bao_phi WHERE trang_thai_thanh_toan = 'Nợ đọng'", Long.class))
			.isZero();
	}

	// AC-3: 'Chưa thanh toán' không lẫn nợ đọng; totalItems khớp số dòng ở mọi tổ hợp
	@Test
	void locKhongLanVaTotalItemsKhop() throws Exception {
		JsonNode chua = data(
				lay(this.keToan, BASE, "trangThaiThanhToan", "Chưa thanh toán").andExpect(status().isOk()));
		assertThat(maCanKy(chua)).containsExactly("A-0201/2026-04");
		List<String[]> toHop = List.of(
				new String[] { "trangThaiPhatHanh", "Bản nháp", "trangThaiThanhToan", "Nợ đọng" },
				new String[] { "trangThaiPhatHanh", "Đã phát hành", "trangThaiPhatHanh", "Bản nháp" },
				new String[] { "trangThaiThanhToan", "Đã thanh toán", "trangThaiThanhToan", "Nợ đọng", "q", "a-01" },
				new String[] { "kyTinhPhi", "2026-03", "maToaNha", "A" }, new String[] { "q", "0201" },
				new String[] { "maToaNha", "KHONG-CO" }, new String[] { "trangThaiPhatHanh", " ", "q", "  " });
		for (String[] kv : toHop) {
			JsonNode trang = data(lay(this.keToan, BASE, ghep(kv, "size", "100")).andExpect(status().isOk()));
			assertThat(trang.get("totalItems").asInt()).isEqualTo(trang.get("items").size());
			JsonNode tong = data(lay(this.keToan, BASE + "/summary", kv).andExpect(status().isOk()));
			assertThat(tong.get("soThongBao").asInt()).isEqualTo(trang.get("totalItems").asInt());
		}
		assertThat(data(lay(this.keToan, BASE, "q", "%").andExpect(status().isOk())).get("totalItems").asInt())
			.isZero();
		assertThat(data(lay(this.keToan, BASE, "q", "0201").andExpect(status().isOk())).get("totalItems").asInt())
			.isEqualTo(2);
	}

	private static String[] ghep(String[] kv, String... them) {
		String[] ra = new String[kv.length + them.length];
		System.arraycopy(kv, 0, ra, 0, kv.length);
		System.arraycopy(them, 0, ra, kv.length, them.length);
		return ra;
	}

	// AC-4: sắp theo dư nợ giảm dần qua hai trang không lặp, không mất dòng
	@Test
	void sapTheoDuNoPhanTrangOnDinh() throws Exception {
		List<String> tatCa = new ArrayList<>();
		for (String trang : List.of("1", "2")) {
			tatCa.addAll(maCanKy(data(lay(this.keToan, BASE, "sort", "duNoConLai,desc", "size", "2", "page", trang)
				.andExpect(status().isOk()))));
		}
		assertThat(tatCa).containsExactly("A-0201/2026-04", "A-0201/2026-03", "A-0101/2026-04", "A-0101/2026-03");
		assertThat(maCanKy(data(lay(this.keToan, BASE, "sort", "maCanHo,asc").andExpect(status().isOk()))))
			.containsExactly("A-0101/2026-04", "A-0101/2026-03", "A-0201/2026-04", "A-0201/2026-03");
		assertThat(maCanKy(data(lay(this.keToan, BASE).andExpect(status().isOk())))).containsExactly("A-0101/2026-04",
				"A-0201/2026-04", "A-0101/2026-03", "A-0201/2026-03");
	}

	// AC-2: 400 theo thứ tự tham số
	@Test
	void thamSoSaiTraBadRequestDungThuTu() throws Exception {
		lay(this.keToan, BASE, "cuaToi", "maybe", "q", "x".repeat(21), "trangThaiThanhToan", "Sai", "trangThaiPhatHanh",
				"Sai", "kyTinhPhi", "abc", "sort", "tuyY,asc", "size", "500", "page", "0")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[*].field").value(contains("page", "size", "sort", "kyTinhPhi",
					"trangThaiPhatHanh", "trangThaiThanhToan", "q", "cuaToi")));
		lay(this.keToan, BASE + "/summary", "cuaToi", "maybe", "kyTinhPhi", "2026-13", "page", "0")
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("kyTinhPhi", "cuaToi")));
		lay(this.keToan, BASE + "/" + ma("A-0101", "2026-04"), "cuaToi", "x").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("cuaToi")));
		lay(this.keToan, BASE, "cuaToi", "TRUE", "sort", "kyTinhPhi,asc").andExpect(status().isOk());
	}

	// AC-8: chi tiết thông báo 2 với kế toán
	@Test
	void chiTietCoLichSuNopVaNguoiNop() throws Exception {
		JsonNode ct = data(
				lay(this.keToan, BASE + "/" + ma("A-0101", "2026-04").toLowerCase()).andExpect(status().isOk()));
		assertThat(ct.get("trangThaiThanhToan").asString()).isEqualTo("Nợ đọng");
		assertThat(ct.get("ngayPhatHanh").asString()).isEqualTo("2026-05-01");
		assertThat(ct.get("duNoConLai").decimalValue()).isEqualByComparingTo("304000");
		assertThat(ct.get("soNgayQuaHan").asInt()).isEqualTo(185);
		assertThat(ct.get("hoTenKeToan").isNull()).isFalse();
		JsonNode su = ct.get("lichSuNop");
		assertThat(su.size()).isEqualTo(4);
		assertThat(su.get(0).get("trangThaiGiaoDich").asString()).isEqualTo("Thất bại");
		assertThat(su.get(0).get("ketQuaDoiSoat").asString()).isEqualTo("Chờ đối soát");
		assertThat(su.get(1).get("trangThaiGiaoDich").asString()).isEqualTo("Thành công");
		assertThat(su.get(1).get("soTien").decimalValue()).isEqualByComparingTo(new BigDecimal("300000"));
		assertThat(su.get(1).get("hoTenNguoiNop").asString()).isNotBlank();
		assertThat(su.get(1).get("maCuDan").asString()).startsWith("CD");
		// Spec 0027, AC-16: số phiếu của tiền mặt, giao dịch chờ của phiếu PT90000003 ở
		// cuối
		assertThat(su.get(0).get("soPhieu").isNull()).isTrue();
		assertThat(su.get(1).get("soPhieu").asString()).isEqualTo("PT90000002");
		assertThat(su.get(2).get("soPhieu").asString()).isEqualTo("PT90000003");
		assertThat(su.get(2).get("trangThaiGiaoDich").asString()).isEqualTo("Đang xác minh");
		// Spec 0028, AC-18: giao dịch cổng của dữ liệu mẫu đứng cuối lịch sử
		assertThat(su.get(3).get("trangThaiGiaoDich").asString()).isEqualTo("Đang xác minh");
		assertThat(su.get(3).get("soTien").decimalValue()).isEqualByComparingTo(new BigDecimal("204000"));
		assertThat(
				data(lay(this.keToan, BASE + "/" + ma("A-0201", "2026-04")).andExpect(status().isOk())).get("lichSuNop")
					.isArray())
			.isTrue();
	}

	// AC-7, AC-9, AC-10: cư dân A-0201
	@Test
	void cuDanChiThayThongBaoDaPhatHanhCuaCanMinh() throws Exception {
		String token = new AuthApi(this.mockMvc).accessToken(CU_DAN_A0201);
		assertThat(maCanKy(data(lay(token, BASE).andExpect(status().isOk())))).containsExactly("A-0201/2026-03");
		JsonNode ct = data(lay(token, BASE + "/" + ma("A-0201", "2026-03")).andExpect(status().isOk()));
		assertThat(ct.get("hoTenKeToan").isNull()).isTrue();
		assertThat(ct.get("lichSuNop").size()).isEqualTo(1);
		JsonNode gd = ct.get("lichSuNop").get(0);
		assertThat(gd.get("trangThaiGiaoDich").asString()).isEqualTo("Đang xác minh");
		assertThat(gd.get("ketQuaDoiSoat").isNull()).isTrue();
		assertThat(gd.get("maCuDan").isNull()).isTrue();
		assertThat(gd.get("hoTenNguoiNop").isNull()).isTrue();
		assertThat(ct.get("duNoConLai").decimalValue()).isEqualByComparingTo("604000");
		lay(token, BASE + "/" + ma("A-0201", "2026-04")).andExpect(status().isNotFound());
		lay(token, BASE + "/" + ma("A-0101", "2026-04")).andExpect(status().isNotFound());
		lay(token, BASE, "trangThaiPhatHanh", "Bản nháp").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items").value(empty()))
			.andExpect(jsonPath("$.data.totalItems").value(0));
		lay(token, BASE, "maToaNha", "B").andExpect(status().isOk()).andExpect(jsonPath("$.data.totalItems").value(0));
		JsonNode tong = data(lay(token, BASE + "/summary", "trangThaiPhatHanh", "Bản nháp").andExpect(status().isOk()));
		assertThat(tong.get("soThongBao").asInt()).isZero();
		assertThat(tong.get("tongDuNo").decimalValue()).isEqualByComparingTo("0");
		assertThat(data(lay(token, BASE + "/summary").andExpect(status().isOk())).get("tongDuNo").decimalValue())
			.isEqualByComparingTo("604000");
	}

	// AC-10: cư dân không có căn đang cư trú hôm nay nhận trang rỗng
	@Test
	void cuDanKhongCoCanDangOTraTrangRong() throws Exception {
		String token = new AuthApi(this.mockMvc).accessToken(CU_DAN_A0201);
		String hoSo = this.jdbc.queryForObject("""
				SELECT h.ma_ho_so FROM ho_so_cu_tru h JOIN cu_dan c ON c.ma_cu_dan = h.ma_cu_dan
				JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung
				WHERE n.so_dien_thoai = ? AND h.ma_can_ho = 'A-0201' AND h.trang_thai_ho_so = 'Hợp lệ'""", String.class,
				CU_DAN_A0201);
		this.jdbc.update("UPDATE ho_so_cu_tru SET trang_thai_ho_so = 'Hết hiệu lực', "
				+ "ngay_ket_thuc = DATE '2026-06-01' WHERE ma_ho_so = ?", hoSo);
		try {
			lay(token, BASE).andExpect(status().isOk()).andExpect(jsonPath("$.data.totalItems").value(0));
			assertThat(data(lay(token, BASE + "/summary").andExpect(status().isOk())).get("soThongBao").asInt())
				.isZero();
			lay(token, BASE + "/" + ma("A-0201", "2026-03")).andExpect(status().isNotFound());
		}
		finally {
			this.jdbc.update(
					"UPDATE ho_so_cu_tru SET trang_thai_ho_so = 'Hợp lệ', ngay_ket_thuc = NULL " + "WHERE ma_ho_so = ?",
					hoSo);
		}
	}

	// AC-11: người hai vai trò BQT và cư dân
	@Test
	void nguoiHaiVaiTroTheoCuaToi() throws Exception {
		String token = new AuthApi(this.mockMvc).accessToken(BQT_VA_CU_DAN);
		JsonNode nhanVien = data(lay(token, BASE).andExpect(status().isOk()));
		assertThat(nhanVien.get("totalItems").asInt()).isEqualTo(4);
		assertThat(maCanKy(nhanVien)).contains("A-0201/2026-04");
		JsonNode ctNv = data(lay(token, BASE + "/" + ma("A-0101", "2026-04")).andExpect(status().isOk()));
		assertThat(ctNv.get("hoTenKeToan").isNull()).isFalse();
		assertThat(ctNv.get("lichSuNop").size()).isEqualTo(4);
		assertThat(ctNv.get("lichSuNop").get(0).get("hoTenNguoiNop").isNull()).isFalse();
		JsonNode cuDan = data(lay(token, BASE, "cuaToi", "true").andExpect(status().isOk()));
		assertThat(maCanKy(cuDan)).containsExactly("A-0101/2026-04", "A-0101/2026-03");
		JsonNode ctCd = data(
				lay(token, BASE + "/" + ma("A-0101", "2026-04"), "cuaToi", "true").andExpect(status().isOk()));
		assertThat(ctCd.get("hoTenKeToan").isNull()).isTrue();
		assertThat(ctCd.get("lichSuNop").size()).isEqualTo(3);
		assertThat(ctCd.get("lichSuNop").get(0).get("trangThaiGiaoDich").asString()).isEqualTo("Thành công");
		assertThat(ctCd.get("lichSuNop").get(0).get("hoTenNguoiNop").isNull()).isTrue();
		ctCd.get("doan").forEach(d -> assertThat(d.get("maBanGhi").isNull()).isTrue());
		lay(token, BASE + "/" + ma("A-0201", "2026-03"), "cuaToi", "true").andExpect(status().isNotFound());
		assertThat(data(lay(token, BASE + "/summary", "cuaToi", "true").andExpect(status().isOk())).get("soThongBao")
			.asInt()).isEqualTo(2);
	}

	// AC-11: kế toán không có CU_DAN gửi cuaToi=true
	@Test
	void keToanGuiCuaToiNhanTrangRong() throws Exception {
		lay(this.keToan, BASE, "cuaToi", "true").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(0));
		assertThat(
				data(lay(this.keToan, BASE + "/summary", "cuaToi", "true").andExpect(status().isOk())).get("soThongBao")
					.asInt())
			.isZero();
		lay(this.keToan, BASE + "/" + ma("A-0101", "2026-04"), "cuaToi", "true").andExpect(status().isNotFound());
	}

	// AC-12: bất biến tiền của dữ liệu mẫu
	@Test
	void duLieuMauGiuBatBienTien() {
		Long lech = this.jdbc.queryForObject("""
				SELECT count(*) FROM thong_bao_phi t
				WHERE t.ma_can_ho IN ('A-0101', 'A-0201') AND t.ky_tinh_phi IN ('2026-03', '2026-04')
				  AND (t.so_tien_da_thu <> COALESCE((SELECT SUM(g.so_tien_giao_dich) FROM giao_dich_thanh_toan g
				       WHERE g.ma_thong_bao_phi = t.ma_thong_bao_phi AND g.trang_thai_giao_dich = 'Thành công'), 0)
				       OR t.du_no_con_lai <> t.tong_tien_phai_thu - t.so_tien_da_thu)""", Long.class);
		assertThat(lech).isZero();
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM giao_dich_thanh_toan
				WHERE ma_tham_chieu_hoa_don LIKE 'SEED-GD-%' OR ma_tham_chieu_hoa_don LIKE 'PT9%'""", Long.class))
			.isEqualTo(6);
		// Spec 0027, AC-19: không có tham chiếu nào lặp trên cùng một thông báo
		assertThat(this.jdbc.queryForObject("""
				SELECT count(*) FROM (SELECT 1 FROM giao_dich_thanh_toan WHERE ma_thong_bao_phi IS NOT NULL
				GROUP BY ma_thong_bao_phi, ma_tham_chieu_hoa_don HAVING count(*) > 1) x""", Long.class)).isZero();
	}

}
