package vn.edu.hust.chungcu.thanhtoan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.auth.AuthApi;

/**
 * Lập phiếu thu, chạy đối soát, xác nhận và hủy (spec 0027). Hôm nay của test là
 * 2026-11-16; người nộp là chủ căn {@code A-0101}.
 */
class ThuTienDoiSoatIntegrationTest extends ThanhToanTestBase {

	// AC-1, AC-6, AC-10, AC-17, AC-18: hai kỳ, một đủ một thiếu
	@Test
	void duongChinhLapPhieuDoiSoatXacNhanVaGachNo() throws Exception {
		String du = thongBao();
		String thieu = thongBao();
		long thuTruoc = soNhatKy("THANHTOAN_THU_TIEN_MAT");
		long xacNhanTruoc = soNhatKy("THANHTOAN_XAC_NHAN_GACH_NO");

		lap(phieu(UUID.randomUUID(), List.of(dong(du, 604000), dong(thieu, 300000)))).andExpect(status().isCreated())
			.andExpect(jsonPath("$.message").value("Ghi nhận thu tiền mặt tại quầy thành công"))
			.andExpect(jsonPath("$.data.soPhieu").value(org.hamcrest.Matchers.matchesPattern("PT[0-9]{8}")))
			.andExpect(jsonPath("$.data.tongTien").value(904000));
		List<String> gd = this.jdbc.queryForList(
				"SELECT ma_giao_dich FROM giao_dich_thanh_toan WHERE ma_thong_bao_phi IN (?, ?) ORDER BY ma_thong_bao_phi",
				String.class, du, thieu);
		assertThat(gd).hasSize(2);
		assertThat(tien(du)).isEqualTo("0/604000/Chưa thanh toán");

		JsonNode kq = data(chayDoiSoat(java.util.Map.of("kyTinhPhi", "2031-01")));
		assertThat(kq.get("soGiaoDich").asInt()).isEqualTo(1);
		kq = data(chayDoiSoat(java.util.Map.of()));
		assertThat(kq.get("khop").asInt()).isGreaterThanOrEqualTo(1);
		assertThat(this.jdbc.queryForObject("SELECT ket_qua_doi_soat FROM giao_dich_thanh_toan WHERE ma_giao_dich = ?",
				String.class, gd.get(0)))
			.isEqualTo("Khớp");
		assertThat(this.jdbc.queryForObject("SELECT ket_qua_doi_soat FROM giao_dich_thanh_toan WHERE ma_giao_dich = ?",
				String.class, gd.get(1)))
			.isEqualTo("Chênh lệch");
		assertThat(tien(du)).isEqualTo("0/604000/Chưa thanh toán");

		xacNhan(gd.get(0), "Khớp", null).andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Xác nhận đối soát và gạch nợ công nợ thành công"))
			.andExpect(jsonPath("$.data.soTienDaThu").value(604000))
			.andExpect(jsonPath("$.data.duNoConLai").value(0))
			.andExpect(jsonPath("$.data.trangThaiThanhToan").value("Đã thanh toán"));
		xacNhan(gd.get(1), "Chênh lệch", "Cư dân trả trước một phần").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.trangThaiThanhToan").value("Đã thanh toán một phần"));

		assertThat(tien(du)).isEqualTo("604000/0/Đã thanh toán");
		assertThat(tien(thieu)).isEqualTo("300000/304000/Đã thanh toán một phần");
		assertThat(soNhatKy("THANHTOAN_THU_TIEN_MAT")).isEqualTo(thuTruoc + 1);
		assertThat(soNhatKy("THANHTOAN_XAC_NHAN_GACH_NO")).isEqualTo(xacNhanTruoc + 2);
		// Xác nhận lặp không gạch nợ hai lần
		xacNhan(gd.get(0), "Khớp", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_DA_XU_LY"));
		assertThat(tien(du)).isEqualTo("604000/0/Đã thanh toán");
	}

	// AC-4: chặn nộp thừa tính cả số đang chờ
	@Test
	void chanNopThuaTinhCaSoDangCho() throws Exception {
		String tbp = thongBao();
		lapMotDong(tbp, 300000);

		lap(phieu(UUID.randomUUID(), List.of(dong(tbp, 400000)))).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_VUOT_DU_NO"))
			.andExpect(jsonPath("$.message").value("Số tiền vượt quá dư nợ còn có thể thu"))
			.andExpect(jsonPath("$.errors[*].field").value(contains("dong[0].soTien")));
		lap(phieu(UUID.randomUUID(), List.of(dong(tbp, 304000)))).andExpect(status().isCreated());
	}

	// AC-5: gửi lại cùng khóa, cùng nội dung trả phiếu cũ kể cả khi đã dùng hết có thể
	// thu
	@Test
	void guiLaiCungKhoaTraPhieuCuVaKhacNoiDungBi409() throws Exception {
		String tbp = thongBao();
		UUID khoa = UUID.randomUUID();
		String so = data(lap(phieu(khoa, List.of(dong(tbp, 604000))))).get("soPhieu").asString();

		lap(phieu(khoa, List.of(dong(tbp, 604000)))).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.soPhieu").value(so));
		lap(phieu(khoa, List.of(dong(tbp, 500000)))).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_KHOA_TRUNG"));
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM giao_dich_thanh_toan WHERE ma_thong_bao_phi = ?",
				Long.class, tbp))
			.isEqualTo(1);
	}

	// AC-2, AC-3: lỗi đầu vào theo thứ tự trường, lỗi nghiệp vụ không chèn dòng nào
	@Test
	void kiemDauVaoVaNghiepVu() throws Exception {
		String tbp = thongBao();
		String nhap = thongBao(604000, "Bản nháp");
		String tongKhong = thongBao(0, "Đã phát hành");
		lap(java.util.Map.of("khoaYeuCau", "x", "maCanHo", "", "maCuDan", "", "dong", List.of()))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field").value(contains("khoaYeuCau", "maCanHo", "maCuDan", "dong")));
		lap(phieu(UUID.randomUUID(),
				List.of(dong(tbp, 0), java.util.Map.of("maThongBaoPhi", "TBP1", "soTien", 5), dong(tbp, 1000))))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[*].field")
				.value(contains("dong[0].soTien", "dong[1].maThongBaoPhi", "dong[2].maThongBaoPhi")));

		lap(phieu(UUID.randomUUID(), List.of(dong("TBP99999999", 1000)))).andExpect(status().isNotFound());
		lap(phieu(UUID.randomUUID(), List.of(dong(nhap, 1000)))).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_CHUA_PHAT_HANH"));
		lap(phieu(UUID.randomUUID(), List.of(dong(tongKhong, 1000)))).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_CHUA_PHAT_HANH"));
		String khacCan = this.jdbc.queryForObject(
				"SELECT ma_thong_bao_phi FROM thong_bao_phi WHERE ma_can_ho = 'A-0201' LIMIT 1", String.class);
		lap(phieu(UUID.randomUUID(), List.of(dong(khacCan, 1000)))).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_KHAC_CAN_HO"));
		String khongOCan = this.jdbc.queryForObject(
				"SELECT ma_cu_dan FROM cu_dan WHERE ma_cu_dan <> ? ORDER BY ma_cu_dan LIMIT 1", String.class,
				this.maCuDan);
		lap(java.util.Map.of("khoaYeuCau", UUID.randomUUID().toString(), "maCanHo", CAN, "maCuDan", khongOCan, "dong",
				List.of(dong(tbp, 1000))))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_NGUOI_NOP_KHONG_O_CAN"));
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM giao_dich_thanh_toan WHERE ma_thong_bao_phi = ?",
				Long.class, tbp))
			.isZero();
	}

	// AC-9: kết quả đã đổi, vượt dư nợ, chưa đối soát, kết quả theo dư nợ mới
	@Test
	void xacNhanPhanLoaiLaiDuoiKhoa() throws Exception {
		String a = thongBao(604000, "Đã phát hành");
		String gd = lapMotDong(a, 300000);
		xacNhan(gd, "Khớp", null).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_CHUA_DOI_SOAT"));
		chayDoiSoat(java.util.Map.of("soPhieu", soPhieu(gd))).andExpect(status().isOk());
		// kết quả cũ Chênh lệch, dư nợ đổi thành 300000: thành Khớp thì xác nhận theo
		// Khớp
		this.jdbc.update("UPDATE thong_bao_phi SET du_no_con_lai = 300000 WHERE ma_thong_bao_phi = ?", a);
		xacNhan(gd, "Chênh lệch", "đã xem").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.giaoDich.ketQuaDoiSoat").value("Khớp"));

		String b = thongBao(604000, "Đã phát hành");
		String gdB = lapMotDong(b, 604000);
		chayDoiSoat(java.util.Map.of("soPhieu", soPhieu(gdB))).andExpect(status().isOk());
		this.jdbc.update("UPDATE thong_bao_phi SET tong_tien_phai_thu = 700000, du_no_con_lai = 700000"
				+ " WHERE ma_thong_bao_phi = ?", b);
		xacNhan(gdB, "Khớp", null).andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_KET_QUA_DA_DOI"));
		this.jdbc.update("UPDATE thong_bao_phi SET du_no_con_lai = 500000 WHERE ma_thong_bao_phi = ?", b);
		xacNhan(gdB, "Khớp", null).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_VUOT_DU_NO"));
		assertThat(this.jdbc.queryForObject(
				"SELECT trang_thai_giao_dich FROM giao_dich_thanh_toan WHERE ma_giao_dich = ?", String.class, gdB))
			.isEqualTo("Đang xác minh");
	}

	// AC-6, AC-9, AC-19: dữ liệu mẫu, giao dịch không gắn thông báo
	@Test
	void doiSoatPhanLoaiDuLieuMau() throws Exception {
		JsonNode kq = data(chayDoiSoat(java.util.Map.of()));
		assertThat(kq.get("soGiaoDich").asInt()).isEqualTo(4);
		assertThat(kq.get("khop").asInt()).isEqualTo(1);
		assertThat(kq.get("chenhLech").asInt()).isEqualTo(2);
		assertThat(kq.get("khongTimThay").asInt()).isEqualTo(1);
		assertThat(ketQuaCuaThamChieu("SEED-GD-005")).isEqualTo("Không tìm thấy hóa đơn");
		assertThat(ketQuaCuaThamChieu("PT90000003")).isEqualTo("Chênh lệch");
		assertThat(ketQuaCuaThamChieu("TT90000001")).isEqualTo("Chênh lệch");
		assertThat(ketQuaCuaThamChieu("SEED-GD-004")).isEqualTo("Khớp");
		String khongHoaDon = this.jdbc.queryForObject(
				"SELECT ma_giao_dich FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = 'SEED-GD-005'",
				String.class);
		xacNhan(khongHoaDon, "Khớp", null).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_KHONG_TIM_THAY_HOA_DON"));
		// AC-7: chạy lại không đổi gì
		JsonNode lai = data(chayDoiSoat(java.util.Map.of()));
		assertThat(lai.get("khop").asInt()).isEqualTo(1);
		assertThat(lai.get("chenhLech").asInt()).isEqualTo(2);
	}

	// Spec 0028, AC-18: dữ liệu mẫu có yêu cầu cổng TT90000001 gắn kỳ 2026-04 của A-0101
	@Test
	void duLieuMauCoYeuCauCongTrenCanA0101() {
		java.util.Map<String, Object> yc = this.jdbc.queryForMap("""
				SELECT y.trang_thai, y.so_tien, t.ma_can_ho, t.ky_tinh_phi, g.trang_thai_giao_dich,
				       g.so_tien_giao_dich, n.so_dien_thoai
				FROM yeu_cau_thanh_toan_cong y
				JOIN thong_bao_phi t ON t.ma_thong_bao_phi = y.ma_thong_bao_phi
				JOIN giao_dich_thanh_toan g ON g.ma_giao_dich = y.ma_giao_dich
				JOIN cu_dan c ON c.ma_cu_dan = g.ma_cu_dan
				JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = c.ma_nguoi_dung
				WHERE y.ma_yeu_cau = 'TT90000001'""");
		assertThat(yc.get("trang_thai")).isEqualTo("Đã thanh toán");
		assertThat(yc.get("ma_can_ho")).isEqualTo("A-0101");
		assertThat(yc.get("ky_tinh_phi")).isEqualTo("2026-04");
		assertThat(yc.get("trang_thai_giao_dich")).isEqualTo("Đang xác minh");
		assertThat(((java.math.BigDecimal) yc.get("so_tien"))).isEqualByComparingTo("204000");
		assertThat(((java.math.BigDecimal) yc.get("so_tien_giao_dich"))).isEqualByComparingTo("204000");
		assertThat(yc.get("so_dien_thoai")).isEqualTo("0900000006");
	}

	// AC-12, AC-18: hủy sau gạch nợ, hủy lần hai, hủy chuyển khoản
	@Test
	void huyKeCaSauGachNo() throws Exception {
		String tbp = thongBao();
		String gd = lapMotDong(tbp, 604000);
		chayDoiSoat(java.util.Map.of("soPhieu", soPhieu(gd))).andExpect(status().isOk());
		xacNhan(gd, "Khớp", null).andExpect(status().isOk());
		assertThat(tien(tbp)).isEqualTo("604000/0/Đã thanh toán");

		huy(gd, "Thu nhầm căn").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Hủy giao dịch thanh toán thành công"))
			.andExpect(jsonPath("$.data.giaoDich.trangThaiGiaoDich").value("Đã hủy"))
			.andExpect(jsonPath("$.data.duNoConLai").value(604000));
		assertThat(tien(tbp)).isEqualTo("0/604000/Chưa thanh toán");
		huy(gd, "Lần hai").andExpect(status().isConflict())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_DA_XU_LY"));

		String cho = lapMotDong(tbp, 100000);
		huy(cho, "Lập sai").andExpect(status().isOk());
		String chuyenKhoan = this.jdbc.queryForObject(
				"SELECT ma_giao_dich FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = 'SEED-GD-004'",
				String.class);
		huy(chuyenKhoan, "Thử").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_KHONG_PHAI_TIEN_MAT"));
		gui(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
			.post("/api/v1/reconciliation/" + cho + "/cancel"), this.keToan, java.util.Map.of("lyDo", " "))
			.andExpect(status().isBadRequest());
	}

	// AC-13, AC-14, AC-15: danh sách, số tổng, phiếu, chuẩn bị
	@Test
	void traCuuDanhSachPhieuVaChuanBi() throws Exception {
		String tbp = thongBao();
		String gd = lapMotDong(tbp, 100000);
		String so = soPhieu(gd);
		xem(this.keToan, "/api/v1/reconciliation/transactions?soPhieu=" + so + "&trangThaiGiaoDich=Đang xác minh")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(1))
			.andExpect(jsonPath("$.data.items[0].soPhieu").value(so))
			.andExpect(jsonPath("$.data.items[0].duNoHienTai").value(604000));
		xem(this.keToan, "/api/v1/reconciliation/transactions/summary?soPhieu=" + so).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.soGiaoDich").value(1))
			.andExpect(jsonPath("$.data.tongTien").value(100000));
		xem(this.keToan, "/api/v1/reconciliation/transactions?tuNgay=2026-12-02&denNgay=2026-12-01")
			.andExpect(status().isBadRequest());
		xem(this.keToan, "/api/v1/payments/cash-collection/" + so).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.maCanHo").value(CAN))
			.andExpect(jsonPath("$.data.dong[0].maThongBaoPhi").value(tbp));
		xem(this.keToan, "/api/v1/payments/cash-collection/prepare?maCanHo=" + CAN).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.thongBao[?(@.maThongBaoPhi=='" + tbp + "')].soDangCho").value(100000))
			.andExpect(jsonPath("$.data.thongBao[?(@.maThongBaoPhi=='" + tbp + "')].coTheThu").value(504000));
		xem(this.keToan, "/api/v1/payments/cash-collection/prepare?maCanHo=KHONGCO").andExpect(status().isNotFound());
		xem(this.keToan, "/api/v1/payments/cash-collection/PT99999999").andExpect(status().isNotFound());
	}

	// AC-13: trang không có dòng nào mang mã kế toán (chỉ chuyển khoản) vẫn đọc được
	@Test
	void danhSachChiCoChuyenKhoanKhongCoKeToan() throws Exception {
		xem(this.keToan, "/api/v1/reconciliation/transactions?trangThaiGiaoDich=Thất bại").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.totalItems").value(1))
			.andExpect(jsonPath("$.data.items[0].thamChieu").value("SEED-GD-002"))
			.andExpect(jsonPath("$.data.items[0].hoTenKeToanThu").value(org.hamcrest.Matchers.nullValue()));
	}

	// AC-2, AC-8, AC-14: mã viết thường, có khoảng trắng được chuẩn hóa như 0024
	@Test
	void maVietThuongDuocChuanHoa() throws Exception {
		String tbp = thongBao();
		JsonNode phieu = data(lap(java.util.Map.of("khoaYeuCau", UUID.randomUUID().toString(), "maCanHo",
				" " + CAN.toLowerCase() + " ", "maCuDan", this.maCuDan.toLowerCase(), "dong",
				List.of(dong(" " + tbp.toLowerCase() + " ", 1000))))
			.andExpect(status().isCreated()));
		String so = phieu.get("soPhieu").asString();
		String gd = phieu.get("dong").get(0).get("maGiaoDich").asString();
		xem(this.keToan, "/api/v1/payments/cash-collection/" + so.toLowerCase()).andExpect(status().isOk());
		xem(this.keToan, "/api/v1/payments/cash-collection/prepare?maCanHo=" + CAN.toLowerCase())
			.andExpect(status().isOk());
		chayDoiSoat(java.util.Map.of("soPhieu", so.toLowerCase())).andExpect(status().isOk());
		xacNhan(gd.toLowerCase(), "Chênh lệch", "nộp một phần").andExpect(status().isOk());
		huy(gd.toLowerCase(), "Thử chuẩn hóa").andExpect(status().isOk());
	}

	// Phân quyền: chỉ kế toán
	@Test
	void chiKeToanDuocGoi() throws Exception {
		for (String sdt : new String[] { BQL, BQT_VA_CU_DAN, CU_DAN }) {
			String token = new AuthApi(this.mockMvc).accessToken(sdt);
			xem(token, "/api/v1/reconciliation/transactions").andExpect(status().isForbidden());
			xem(token, "/api/v1/payments/cash-collection/prepare?maCanHo=" + CAN).andExpect(status().isForbidden());
			gui(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/v1/reconciliation/run"),
					token, java.util.Map.of())
				.andExpect(status().isForbidden());
		}
	}

	private String soPhieu(String maGiaoDich) {
		return this.jdbc.queryForObject("SELECT ma_tham_chieu_hoa_don FROM giao_dich_thanh_toan WHERE ma_giao_dich = ?",
				String.class, maGiaoDich);
	}

	private String ketQuaCuaThamChieu(String thamChieu) {
		return this.jdbc.queryForObject(
				"SELECT ket_qua_doi_soat FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = ?", String.class,
				thamChieu);
	}

}
