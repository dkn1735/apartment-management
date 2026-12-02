package vn.edu.hust.chungcu.thongbaophi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Chạy tính phí, xem bản nháp và chạy lại (spec 0024, AC-1 tới AC-10, AC-12, AC-15,
 * AC-16).
 */
class TinhPhiIntegrationTest extends TinhPhiTestBase {

	private long soNhatKy() {
		return this.jdbc.queryForObject(
				"SELECT count(*) FROM nhat_ky_he_thong WHERE loai_thao_tac = 'THONGBAOPHI_TINH'", Long.class);
	}

	// AC-1, AC-5, AC-6, AC-7, AC-8, AC-9, AC-12
	@Test
	void chayTaoBanNhapDayDuDongVaGhiNhatKy() throws Exception {
		String can = canHo();
		String xeMay1 = xe(can, "Xe máy", "Đang hoạt động");
		String xeMay2 = xe(can, "Xe máy", "Đang hoạt động");
		String xeDap = xe(can, "Xe đạp", "Đang hoạt động");
		for (String x : List.of(xeMay1, xeMay2, xeDap)) {
			lichSu(x, "Đang hoạt động", "2026-01-01", "08:00:00");
		}
		// Điện 180 kWh qua hai đồng hồ: đồng hồ cũ tháo ngày 15 đọc được 100, đồng hồ mới
		// đọc 80
		String cu = dongHo(can, "Điện");
		banGhi(cu, KY, "0", null, LOI);
		ngung(cu, "2026-10-15", "100");
		String moi = dongHo(can, "Điện", "2026-10-15");
		String banGhiMoi = banGhi(moi, KY, "0", "80", GHI_NHAN);
		String nuoc = dongHo(can, "Nước");
		banGhi(nuoc, KY, "0", "0", GHI_NHAN);
		long nhatKy = soNhatKy();

		JsonNode kq = data(chayKy(KY).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Chạy tính toán tự động thông báo phí kỳ thành công"))
			.andExpect(jsonPath("$.data.kyTinhPhi").value(KY))
			.andExpect(jsonPath("$.data.hanThanhToan").value(HAN)));

		assertThat(kq.get("soTao").asInt()).isGreaterThanOrEqualTo(1);
		assertThat(kq.get("soCapNhat").asInt()).isZero();
		assertThat(kq.get("soXoa").asInt()).isZero();
		String ma = maThongBao(can);
		assertThat(dong(ma)).containsExactly("PHI_QUAN_LY=480000", "GUI_XE_MAY=200000", "GUI_XE_DAP=0", "DIEN:1=95000",
				"DIEN:2=100000", "DIEN:3=184000", "NUOC:1=0");
		Map<String, Object> tbp = this.jdbc.queryForMap("SELECT * FROM thong_bao_phi WHERE ma_thong_bao_phi = ?", ma);
		assertThat((BigDecimal) tbp.get("tong_tien_phai_thu")).isEqualByComparingTo("1059000");
		assertThat((BigDecimal) tbp.get("du_no_con_lai")).isEqualByComparingTo("1059000");
		assertThat((BigDecimal) tbp.get("so_tien_da_thu")).isEqualByComparingTo("0");
		assertThat(tbp.get("trang_thai_phat_hanh")).isEqualTo("Bản nháp");
		assertThat(tbp.get("trang_thai_thanh_toan")).isEqualTo("Chưa thanh toán");
		assertThat(tbp.get("ngay_phat_hanh")).isNull();
		assertThat(tbp.get("tinh_luc")).isNotNull();
		assertThat(this.jdbc.queryForList(
				"SELECT ten_khoan_muc || '|' || so_luong_tieu_thu::bigint || '|' || don_gia_ap_dung::bigint FROM "
						+ "chi_tiet_khoan_phi WHERE ma_thong_bao_phi = ? AND khoan_phi = 'DIEN' ORDER BY thu_tu",
				String.class, ma))
			.containsExactly("Điện sinh hoạt bậc 1|50|1900", "Điện sinh hoạt bậc 2|50|2000",
					"Điện sinh hoạt bậc 3|80|2300");
		assertThat(this.jdbc.queryForObject(
				"SELECT count(*) FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi = ? AND ma_bieu_phi IS NOT NULL",
				Long.class, ma))
			.isEqualTo(7);
		// Hai đoạn hợp lệ: đoạn ngừng của đồng hồ cũ và bản ghi của đồng hồ mới
		assertThat(this.jdbc.queryForList(
				"SELECT ma_dong_ho || ':' || nguon || ':' || coalesce(ma_ban_ghi_chi_so, '-') || ':' || luong_tieu_thu::bigint"
						+ " FROM doan_tinh_phi WHERE ma_thong_bao_phi = ? ORDER BY nguon, ma_dong_ho",
				String.class, ma))
			.containsExactlyInAnyOrder(moi + ":BAN_GHI:" + banGhiMoi + ":80", cu + ":DOAN_NGUNG:-:100",
					nuoc + ":BAN_GHI:" + this.jdbc.queryForObject(
							"SELECT ma_ban_ghi FROM bang_ghi_chi_so WHERE ma_dong_ho = ?", String.class, nuoc) + ":0");
		assertThat(soNhatKy()).isEqualTo(nhatKy + 1);
		assertThat(this.jdbc.queryForObject("""
				SELECT doi_tuong_tac_dong FROM nhat_ky_he_thong WHERE loai_thao_tac = 'THONGBAOPHI_TINH'
				ORDER BY thoi_gian_ghi DESC LIMIT 1""", String.class)).isEqualTo("KyTinhPhi:" + KY);

		// Xem danh sách và chi tiết (AC-15, AC-16)
		xem(this.keToan, "/api/v1/billing-notices?kyTinhPhi=" + KY + "&size=100").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Tra cứu danh sách thông báo phí thành công"))
			.andExpect(jsonPath("$.data.items[?(@.maCanHo=='" + can + "')].maToaNha").value(contains(this.toa)))
			.andExpect(jsonPath("$.data.items[?(@.maCanHo=='" + can + "')].coGhiChu").value(contains(false)));
		xem(this.keToan, "/api/v1/billing-notices/" + ma.toLowerCase()).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy chi tiết thông báo phí thành công"))
			.andExpect(jsonPath("$.data.maCanHo").value(can))
			.andExpect(jsonPath("$.data.hoTenKeToan").isNotEmpty())
			.andExpect(jsonPath("$.data.dong[0].khoanPhi").value("PHI_QUAN_LY"))
			.andExpect(jsonPath("$.data.dong[0].donViTinh").value("m²"))
			.andExpect(jsonPath("$.data.dong[0].soLuong").value(60.0))
			.andExpect(jsonPath("$.data.dong[3].bac").value(1))
			.andExpect(jsonPath("$.data.dong[3].donViTinh").value("kWh"))
			.andExpect(jsonPath("$.data.doan.length()").value(3))
			.andExpect(jsonPath("$.data.doan[0].loaiDongHo").value("Điện"))
			.andExpect(jsonPath("$.data.doan[2].loaiDongHo").value("Nước"));
	}

	// AC-2, AC-3, AC-7
	@Test
	void canBoQuaChoXacMinhConChuaGhiVanCoBanNhapGhiChu() throws Exception {
		String cho = canHo();
		banGhi(dongHo(cho, "Điện"), KY, "0", "90", CHO);
		String chuaGhi = canHo();
		dongHo(chuaGhi, "Điện");
		String trong = canHo();
		this.jdbc.update("UPDATE can_ho SET trang_thai_su_dung = 'Trống' WHERE ma_can_ho = ?", trong);
		String khongDoc = canHo();
		String dh = dongHo(khongDoc, "Điện");
		banGhi(dh, KY, "0", null, LOI);
		ngung(dh, "2026-10-15", "10");
		this.jdbc.update("UPDATE dong_ho_tieu_thu SET chi_so_cuoi = NULL WHERE ma_dong_ho = ?", dh);
		String moi = dongHo(khongDoc, "Điện", "2026-10-15");
		banGhi(moi, KY, "0", "7", GHI_NHAN);

		JsonNode kq = data(chayKy(KY).andExpect(status().isOk()));

		assertThat(canBoQuaCuaToa(kq)).containsExactly(cho + ":CHO_XAC_MINH");
		assertThat(coThongBao(cho)).isFalse();
		assertThat(coThongBao(trong)).isFalse();
		assertThat(dong(maThongBao(chuaGhi))).containsExactly("PHI_QUAN_LY=480000", "DIEN:1=0");
		assertThat(this.jdbc.queryForList(
				"SELECT ghi_chu FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi = ? " + "AND khoan_phi = 'DIEN'",
				String.class, maThongBao(chuaGhi)))
			.containsExactly(
					"Chưa có đủ chỉ số hợp lệ của kỳ này, phần tiêu thụ còn thiếu sẽ được tính vào kỳ ghi được tiếp theo.");
		assertThat(this.jdbc.queryForList(
				"SELECT ghi_chu FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi = ? " + "AND khoan_phi = 'DIEN'",
				String.class, maThongBao(khongDoc)))
			.containsExactly("Có đồng hồ đã tháo mà không đọc được chỉ số cuối, phần tiêu thụ đó không được tính.");
		assertThat(kq.get("soCoGhiChu").asInt()).isGreaterThanOrEqualTo(2);
		xem(this.keToan, "/api/v1/billing-notices?kyTinhPhi=" + KY + "&size=100")
			.andExpect(jsonPath("$.data.items[?(@.maCanHo=='" + chuaGhi + "')].coGhiChu").value(contains(true)));
	}

	// AC-2, AC-3, AC-10
	@Test
	void chayLaiGiuMaCapNhatXoaVaKhongChamBanDaPhatHanh() throws Exception {
		String giu = canHo();
		String thanhTrong = canHo();
		String choSau = canHo();
		String phatHanh = canHo();
		String dhGiu = dongHo(giu, "Điện");
		banGhi(dhGiu, KY, "0", "10", GHI_NHAN);
		chayKy(KY).andExpect(status().isOk());
		String maGiu = maThongBao(giu);
		String maPhatHanh = maThongBao(phatHanh);
		this.jdbc.update(
				"UPDATE thong_bao_phi SET trang_thai_phat_hanh = 'Đã phát hành', ngay_phat_hanh = DATE '2026-11-10', phat_hanh_luc = now(), "
						+ "ma_ke_toan_phat_hanh = ma_ke_toan, "
						+ "tong_tien_phai_thu = 777000, du_no_con_lai = 777000 WHERE ma_thong_bao_phi = ?",
				maPhatHanh);
		this.jdbc.update("UPDATE can_ho SET trang_thai_su_dung = 'Trống' WHERE ma_can_ho = ?", thanhTrong);
		banGhi(dongHo(choSau, "Điện"), KY, "0", "5", CHO);
		this.jdbc.update("UPDATE bang_ghi_chi_so SET chi_so_hien_tai = chi_so_hien_tai WHERE ma_dong_ho = ?", dhGiu);
		this.jdbc.update("UPDATE bang_ghi_chi_so SET chi_so_hien_tai = 20, luong_tieu_thu = 20 WHERE ma_dong_ho = ?",
				dhGiu);

		JsonNode kq = data(
				chay(this.keToan, Map.of("kyTinhPhi", KY, "hanThanhToan", "2026-12-05")).andExpect(status().isOk()));

		assertThat(maThongBao(giu)).isEqualTo(maGiu);
		assertThat(dong(maGiu)).containsExactly("PHI_QUAN_LY=480000", "DIEN:1=38000");
		assertThat(this.jdbc.queryForObject("SELECT han_thanh_toan::text FROM thong_bao_phi WHERE ma_thong_bao_phi = ?",
				String.class, maGiu))
			.isEqualTo("2026-12-05");
		assertThat(this.jdbc.queryForObject(
				"SELECT tong_tien_phai_thu::bigint FROM thong_bao_phi WHERE " + "ma_thong_bao_phi = ?", Long.class,
				maGiu))
			.isEqualTo(518000L);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi = ?",
				Long.class, maGiu))
			.isEqualTo(2);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM doan_tinh_phi WHERE ma_thong_bao_phi = ?", Long.class,
				maGiu))
			.isEqualTo(1);
		assertThat(coThongBao(thanhTrong)).isFalse();
		assertThat(coThongBao(choSau)).isFalse();
		assertThat(kq.get("soXoa").asInt()).isEqualTo(2);
		assertThat(kq.get("soCapNhat").asInt()).isGreaterThanOrEqualTo(1);
		assertThat(canBoQuaCuaToa(kq)).containsExactlyInAnyOrder(choSau + ":CHO_XAC_MINH", phatHanh + ":DA_PHAT_HANH");
		// Thông báo đã phát hành giữ nguyên
		assertThat(this.jdbc.queryForObject(
				"SELECT tong_tien_phai_thu::bigint FROM thong_bao_phi WHERE " + "ma_thong_bao_phi = ?", Long.class,
				maPhatHanh))
			.isEqualTo(777000L);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM chi_tiet_khoan_phi WHERE ma_thong_bao_phi = ?",
				Long.class, maPhatHanh))
			.isEqualTo(1);

		// Chạy lần nữa với cùng dữ liệu: cùng dòng, cùng số tiền, cùng mã
		List<String> truoc = dong(maGiu);
		data(chayKy(KY).andExpect(status().isOk()));
		assertThat(dong(maGiu)).isEqualTo(truoc);
		assertThat(maThongBao(giu)).isEqualTo(maGiu);
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM thong_bao_phi WHERE ma_can_ho = ?", Long.class, giu))
			.isEqualTo(1);
	}

	// AC-10: bản nháp bị xóa mà đã có giao dịch thanh toán thì 409 và hoàn tác cả lần
	// chạy
	@Test
	void xoaBanNhapCoGiaoDichThanhToanTra409VaHoanTac() throws Exception {
		String can = canHo();
		String khac = canHo();
		chayKy(KY).andExpect(status().isOk());
		String ma = maThongBao(can);
		this.jdbc.update("""
				INSERT INTO giao_dich_thanh_toan (ma_thong_bao_phi, ma_cu_dan, ma_tham_chieu_hoa_don,
				    phuong_thuc_thanh_toan, so_tien_giao_dich)
				SELECT ?, ma_cu_dan, 'THU-1', 'Chuyển khoản', 1000 FROM cu_dan LIMIT 1""", ma);
		this.jdbc.update("UPDATE can_ho SET trang_thai_su_dung = 'Trống' WHERE ma_can_ho = ?", can);
		this.jdbc.update("UPDATE can_ho SET dien_tich = 100 WHERE ma_can_ho = ?", khac);

		chayKy(KY).andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("CONFLICT"));

		assertThat(coThongBao(can)).isTrue();
		assertThat(dong(maThongBao(khac))).containsExactly("PHI_QUAN_LY=480000");
	}

	// AC-4
	@Test
	void thieuBieuPhiTra422KhongGhiGiVaCheckBaoKhoanThieu() throws Exception {
		canHo();
		this.clock.set(java.time.Instant.parse("2025-12-15T03:00:00Z"));
		this.keToan = new vn.edu.hust.chungcu.auth.AuthApi(this.mockMvc).accessToken(KE_TOAN);
		long truoc = this.jdbc.queryForObject("SELECT count(*) FROM thong_bao_phi", Long.class);
		long nhatKy = soNhatKy();

		chay(this.keToan, Map.of("kyTinhPhi", "2025-11", "hanThanhToan", "2026-01-10"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THONGBAOPHI_THIEU_BIEU_PHI"))
			.andExpect(jsonPath("$.message").value("Chưa có biểu phí kỳ 11/2025 cho: Phí quản lý"));
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM thong_bao_phi", Long.class)).isEqualTo(truoc);
		assertThat(soNhatKy()).isEqualTo(nhatKy);
		xem(this.keToan, "/api/v1/billing-notices/calculate/check?kyTinhPhi=2025-11").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.khoanThieuGia[0]").value("PHI_QUAN_LY"));
	}

	// AC-14
	@Test
	void kiemTraKhopChayThatVaKhongGhiGi() throws Exception {
		String cho = canHo();
		banGhi(dongHo(cho, "Điện"), KY, "0", "9", CHO);
		String ok = canHo();
		dongHo(ok, "Nước");
		long truoc = this.jdbc.queryForObject("SELECT count(*) FROM thong_bao_phi", Long.class);
		long nhatKy = soNhatKy();

		JsonNode check = data(
				xem(this.keToan, "/api/v1/billing-notices/calculate/check?kyTinhPhi=" + KY).andExpect(status().isOk())
					.andExpect(jsonPath("$.message").value("Kiểm tra dữ liệu tính phí thành công"))
					.andExpect(jsonPath("$.data.khoanThieuGia").value(empty())));
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM thong_bao_phi", Long.class)).isEqualTo(truoc);
		assertThat(soNhatKy()).isEqualTo(nhatKy);
		assertThat(check.get("soCanCanLap").asInt()).isGreaterThanOrEqualTo(2);
		assertThat(check.get("soCanDuocTinh").asInt())
			.isEqualTo(check.get("soCanCanLap").asInt() - check.get("canBoQua").size());
		assertThat(check.get("soBanNhap").asInt()).isZero();
		assertThat(canBoQuaCuaToa(check)).containsExactly(cho + ":CHO_XAC_MINH");

		JsonNode chay = data(chayKy(KY).andExpect(status().isOk()));
		assertThat(chay.get("canBoQua")).isEqualTo(check.get("canBoQua"));
		assertThat(chay.get("soTao").asInt()).isEqualTo(check.get("soCanDuocTinh").asInt());
		assertThat(chay.get("soCoGhiChu").asInt()).isEqualTo(check.get("soCoGhiChu").asInt());
		xem(this.keToan, "/api/v1/billing-notices/calculate/check?kyTinhPhi=" + KY)
			.andExpect(jsonPath("$.data.soBanNhap").value(chay.get("soTao").asInt()));
	}

	// AC-1, AC-14, AC-15, AC-16: thứ tự kiểm và phân quyền
	@Test
	void kiemThamSoVaPhanQuyen() throws Exception {
		chay(this.keToan, Map.of("kyTinhPhi", " ", "hanThanhToan", HAN)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn kỳ tính phí"));
		chay(this.keToan, Map.of("kyTinhPhi", "2026-13", "hanThanhToan", "2026-11-16"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Kỳ tính phí không hợp lệ"))
			.andExpect(jsonPath("$.errors[1].message").value("Hạn thanh toán phải sau hôm nay"));
		chay(this.keToan, Map.of("kyTinhPhi", KY)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Vui lòng chọn hạn thanh toán"));
		chay(this.keToan, Map.of("kyTinhPhi", KY, "hanThanhToan", "30/11/2026")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Hạn thanh toán không hợp lệ"));
		chay(this.keToan, Map.of("kyTinhPhi", KY, "hanThanhToan", "2027-02-15")).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].message").value("Hạn thanh toán không quá 90 ngày kể từ hôm nay"));
		chayKy("2026-11").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THONGBAOPHI_KY_CHUA_KET_THUC"))
			.andExpect(jsonPath("$.message").value("Chỉ tính phí cho kỳ đã kết thúc (trước 11/2026)"));
		// Hạn đúng 90 ngày thì được; 400 trước 422
		chay(this.keToan, Map.of("kyTinhPhi", "2026-11", "hanThanhToan", "2027-02-14"))
			.andExpect(status().isUnprocessableContent());
		chay(this.keToan, Map.of("kyTinhPhi", "2026-11", "hanThanhToan", "2020-01-01"))
			.andExpect(status().isBadRequest());
		xem(this.keToan, "/api/v1/billing-notices/calculate/check").andExpect(status().isBadRequest());
		xem(this.keToan, "/api/v1/billing-notices/calculate/check?kyTinhPhi=2026-11")
			.andExpect(status().isUnprocessableContent());
		xem(this.keToan, "/api/v1/billing-notices?kyTinhPhi=abc&page=0&size=500").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("page", "size", "kyTinhPhi")));
		xem(this.keToan, "/api/v1/billing-notices?kyTinhPhi=2030-01").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.items").value(empty()));
		for (String loi : List.of("TBP1", "tbp99999999", "XYZ")) {
			xem(this.keToan, "/api/v1/billing-notices/" + loi).andExpect(status().isNotFound());
		}
		AuthApi_forbidden();
	}

	private void AuthApi_forbidden() throws Exception {
		vn.edu.hust.chungcu.auth.AuthApi auth = new vn.edu.hust.chungcu.auth.AuthApi(this.mockMvc);
		// Tính phí chỉ KE_TOAN; xem thông báo mở cho BQT và cư dân (spec 0025), còn lại
		// 403
		for (String so : List.of("0900000001", BQL, "0900000003", "0900000005", "0900000006", "0900000007")) {
			String token = auth.accessToken(so);
			chay(token, Map.of("kyTinhPhi", KY, "hanThanhToan", HAN)).andExpect(status().isForbidden());
			xem(token, "/api/v1/billing-notices/calculate/check?kyTinhPhi=" + KY).andExpect(status().isForbidden());
		}
		for (String so : List.of(BQL, "0900000003", "0900000005")) {
			String token = auth.accessToken(so);
			xem(token, "/api/v1/billing-notices").andExpect(status().isForbidden());
			xem(token, "/api/v1/billing-notices/summary").andExpect(status().isForbidden());
			xem(token, "/api/v1/billing-notices/TBP00000001").andExpect(status().isForbidden());
		}
		this.mockMvc
			.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/billing-notices"))
			.andExpect(status().isUnauthorized());
	}

	// AC-1: người gọi có vai trò nhưng không có dòng ke_toan
	@Test
	void keToanThieuDongKeToanNhan403TruocKhiKiemBody() throws Exception {
		String phan = this.jdbc.queryForObject(
				"SELECT n.so_dien_thoai FROM nguoi_dung_he_thong n JOIN ke_toan k ON k.ma_nguoi_dung = n.ma_nguoi_dung "
						+ "WHERE n.so_dien_thoai = ?",
				String.class, KE_TOAN);
		assertThat(phan).isEqualTo(KE_TOAN);
		String maNguoiDung = this.jdbc.queryForObject(
				"SELECT ma_nguoi_dung FROM nguoi_dung_he_thong WHERE so_dien_thoai = ?", String.class, KE_TOAN);
		String maNv = this.jdbc.queryForObject("SELECT ma_nv FROM ke_toan WHERE ma_nguoi_dung = ?", String.class,
				maNguoiDung);
		this.jdbc.update("UPDATE ke_toan SET ma_nguoi_dung = (SELECT ma_nguoi_dung FROM nguoi_dung_he_thong "
				+ "WHERE so_dien_thoai = '0900000001') WHERE ma_nv = ?", maNv);
		try {
			chay(this.keToan, "không phải object").andExpect(status().isForbidden());
		}
		finally {
			this.jdbc.update("UPDATE ke_toan SET ma_nguoi_dung = ? WHERE ma_nv = ?", maNguoiDung, maNv);
		}
	}

	// AC-17 (kiểm chứng đường ghi của phân hệ phuongtien)
	@Test
	void hangHoaDonThanhChiTietCoHopLeBangLichSu() throws Exception {
		String can = canHo();
		String dong = maThongBaoSauChay(can);
		xem(this.keToan, "/api/v1/billing-notices/" + dong).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.dong[*].khoanPhi").value(hasItem("PHI_QUAN_LY")));
	}

	private String maThongBaoSauChay(String can) throws Exception {
		chayKy(KY).andExpect(status().isOk());
		return maThongBao(can);
	}

}
