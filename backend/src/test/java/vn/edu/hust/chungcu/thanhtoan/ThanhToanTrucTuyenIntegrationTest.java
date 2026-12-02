package vn.edu.hust.chungcu.thanhtoan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.common.email.EmailSender;

/**
 * Tạo yêu cầu, IPN, giả lập, giữ chỗ và IPN trễ (spec 0028, AC-1 tới AC-11, AC-15 tới
 * AC-17).
 */
class ThanhToanTrucTuyenIntegrationTest extends ThanhToanTrucTuyenTestBase {

	@MockitoBean
	EmailSender sender;

	// AC-1, AC-2, AC-3, AC-8, AC-10, AC-11, AC-16, AC-17: đường thông tới gạch nợ
	@Test
	void cuDanTraQuaCongGiaLapRoiKeToanXacNhanGachNo() throws Exception {
		String tbp = thongBao();
		String cuDan = cuDan();
		long taoTruoc = soNhatKy("THANHTOAN_TAO_YEU_CAU");
		long ipnTruoc = soNhatKy("THANHTOAN_NHAN_IPN");
		xem(cuDan, "/api/v1/resident/billing-notices/unpaid").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy danh sách thông báo phí chưa thanh toán thành công"))
			.andExpect(jsonPath("$.data.thongBao[?(@.maThongBaoPhi == '" + tbp + "')].coTheTra").value(604000))
			.andExpect(jsonPath("$.data.thongBao[?(@.maThongBaoPhi == '" + tbp + "')].yeuCauDangMo")
				.value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.nullValue())));
		JsonNode yc = data(taoYeuCau(cuDan, tbp).andExpect(status().isCreated())
			.andExpect(jsonPath("$.message").value("Khởi tạo giao dịch thanh toán cổng điện tử thành công")));
		String ma = yc.get("maYeuCau").asString();
		assertThat(ma).matches("^TT[0-9]{8}$");
		assertThat(yc.get("soTien").asLong()).isEqualTo(604000);
		assertThat(yc.get("trangThai").asString()).isEqualTo("Chờ thanh toán");
		assertThat(yc.get("urlThanhToan").asString())
			.isEqualTo("http://localhost:3000/thanh-toan/gia-lap?maYeuCau=" + ma);
		xem(cuDan, "/api/v1/resident/billing-notices/unpaid").andExpect(
				jsonPath("$.data.thongBao[?(@.maThongBaoPhi == '" + tbp + "')].yeuCauDangMo.maYeuCau").value(ma));

		gui(post("/api/v1/payments/simulator/" + ma), cuDan, Map.of("ketQua", "THANH_CONG")).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.rspCode").value("00"))
			.andExpect(jsonPath("$.data.urlQuayVe").value(
					"http://localhost:3000/phi-cua-toi/ket-qua-thanh-toan?vnp_TxnRef=" + ma + "&vnp_ResponseCode=00"));
		assertThat(tien(tbp)).isEqualTo("0/604000/Chưa thanh toán");
		String gd = maGiaoDichCua(ma);
		xem(cuDan, "/api/v1/payments/status/" + ma.toLowerCase()).andExpect(status().isOk())
			.andExpect(jsonPath("$.data.trangThai").value("Đã thanh toán"))
			.andExpect(jsonPath("$.data.maGiaoDich").value(gd))
			.andExpect(jsonPath("$.data.trangThaiGiaoDich").value("Đang xác minh"))
			.andExpect(jsonPath("$.data.coBienNhan").value(false))
			.andExpect(jsonPath("$.data.maCanHo").value(CAN));

		chayDoiSoat(Map.of("kyTinhPhi", "2031-01")).andExpect(status().isOk());
		assertThat(cot("SELECT ket_qua_doi_soat FROM giao_dich_thanh_toan WHERE ma_giao_dich = ?", gd))
			.isEqualTo("Khớp");
		xacNhan(gd, "Khớp", null).andExpect(status().isOk());
		assertThat(tien(tbp)).isEqualTo("604000/0/Đã thanh toán");
		xem(cuDan, "/api/v1/payments/status/" + ma).andExpect(jsonPath("$.data.coBienNhan").value(true))
			.andExpect(jsonPath("$.data.trangThaiGiaoDich").value("Thành công"));
		assertThat(soNhatKy("THANHTOAN_TAO_YEU_CAU")).isEqualTo(taoTruoc + 1);
		assertThat(soNhatKy("THANHTOAN_NHAN_IPN")).isEqualTo(ipnTruoc + 1);
		assertThat(cot("""
				SELECT chi_tiet_thay_doi->>'ketQua' FROM nhat_ky_he_thong
				WHERE loai_thao_tac = 'THANHTOAN_NHAN_IPN' AND doi_tuong_tac_dong = ?""", "YeuCauThanhToanCong:" + ma))
			.isEqualTo("THANH_CONG");
	}

	// AC-3, AC-4: giữ chỗ chặn tiền mặt, bấm lại trả cùng yêu cầu, hết hạn thì nhả chỗ
	@Test
	void yeuCauMoGiuChoTrong15PhutRoiHetHan() throws Exception {
		String tbp = thongBao();
		String cuDan = cuDan();
		JsonNode dau = data(taoYeuCau(cuDan, tbp).andExpect(status().isCreated()));
		String ma = dau.get("maYeuCau").asString();
		lap(phieu(java.util.UUID.randomUUID(), List.of(dong(tbp, 1000)))).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_VUOT_DU_NO"));
		xem(this.keToan, "/api/v1/payments/cash-collection/prepare?maCanHo=" + CAN)
			.andExpect(jsonPath("$.data.thongBao[?(@.maThongBaoPhi == '" + tbp + "')].soDangCho").value(604000));
		this.clock.advance(Duration.ofMinutes(5));
		JsonNode lai = data(taoYeuCau(cuDan, tbp).andExpect(status().isOk()));
		assertThat(lai.get("maYeuCau").asString()).isEqualTo(ma);
		assertThat(lai.get("urlThanhToan").asString()).isEqualTo(dau.get("urlThanhToan").asString());

		this.clock.advance(Duration.ofMinutes(11));
		cuDan = dangNhapLai();
		xem(cuDan, "/api/v1/payments/status/" + ma).andExpect(jsonPath("$.data.trangThai").value("Hết hạn"));
		lapMotDong(tbp, 4000);
		JsonNode moi = data(taoYeuCau(cuDan, tbp).andExpect(status().isCreated()));
		assertThat(moi.get("maYeuCau").asString()).isNotEqualTo(ma);
		assertThat(moi.get("soTien").asLong()).isEqualTo(600000);
		assertThat(trangThaiYeuCau(ma)).isEqualTo("Hết hạn");
	}

	// AC-2, AC-3: không còn khoản nào cần trả
	@Test
	void khongConNoThi422() throws Exception {
		String cuDan = cuDan();
		taoYeuCau(cuDan, thongBao(0, "Đã phát hành")).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_KHONG_CON_NO"))
			.andExpect(jsonPath("$.message").value("Kỳ phí này không còn khoản nào cần thanh toán"));
		String tbp = thongBao();
		lapMotDong(tbp, 604000);
		taoYeuCau(cuDan, tbp).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_KHONG_CON_NO"));
		taoYeuCau(cuDan, thongBao(604000, "Bản nháp")).andExpect(status().isNotFound());
		taoYeuCau(cuDan, "TBP99999999").andExpect(status().isNotFound());
		taoYeuCau(cuDan, "khong-hop-le").andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"));
	}

	// AC-6, AC-7: chữ ký, mã merchant, tham chiếu, số tiền
	@Test
	void ipnSaiChuKySaiMerchantSaiSoTienKhongTaoGiaoDich() throws Exception {
		String tbp = thongBao();
		String ma = taoYeuCau(tbp);
		long ipnTruoc = soNhatKy("THANHTOAN_NHAN_IPN");
		assertThat(ipn(thamSoIpn(ma, 604000, true), Map.of("vnp_Amount", "100"))).isEqualTo("97");
		assertThat(ipn(thamSoIpn(ma, 604000, true), Map.of("vnp_SecureHash", "00"))).isEqualTo("97");
		Map<String, String> khacMerchant = thamSoIpn(ma, 604000, true);
		khacMerchant.put("vnp_TmnCode", "KHAC0001");
		assertThat(ipn(khacMerchant, Map.of())).isEqualTo("97");
		var lap = get("/api/v1/payments/webhook").queryParam("vnp_TxnRef", ma, ma);
		assertThat(this.mockMvc.perform(lap).andReturn().getResponse().getContentAsString())
			.isEqualTo("{\"RspCode\":\"97\",\"Message\":\"Invalid Checksum\"}");
		assertThat(
				dem("SELECT count(*) FROM yeu_cau_thanh_toan_cong WHERE ma_yeu_cau = ? AND phan_hoi_luc IS NULL", ma))
			.isEqualTo(1);
		assertThat(ipn("TT99999999", 604000, true)).isEqualTo("01");
		assertThat(ipn("PT00000001", 604000, true)).isEqualTo("01");

		assertThat(ipn(ma, 1000, true)).isEqualTo("04");
		assertThat(trangThaiYeuCau(ma)).isEqualTo("Chờ thanh toán");
		assertThat(cot("SELECT tham_so_phan_hoi->>'vnp_Amount' FROM yeu_cau_thanh_toan_cong WHERE ma_yeu_cau = ?", ma))
			.isEqualTo("100000");
		assertThat(ipn(ma, 2000, true)).isEqualTo("04");
		assertThat(cot("SELECT tham_so_phan_hoi->>'vnp_Amount' FROM yeu_cau_thanh_toan_cong WHERE ma_yeu_cau = ?", ma))
			.as("lần gửi lại không ghi đè dấu vết đầu")
			.isEqualTo("100000");
		assertThat(
				cot("SELECT tham_so_phan_hoi->>'vnp_SecureHash' FROM yeu_cau_thanh_toan_cong WHERE ma_yeu_cau = ?", ma))
			.isNull();
		assertThat(soGiaoDichCong(ma)).isZero();
		assertThat(soNhatKy("THANHTOAN_NHAN_IPN")).isEqualTo(ipnTruoc + 2);
	}

	// AC-8, AC-9: bảng xử lý và IPN lặp tuần tự
	@Test
	void ipnThatBaiRoiThanhCongRoiLapKhongTaoThem() throws Exception {
		String tbp = thongBao();
		String ma = taoYeuCau(tbp);
		assertThat(ipn(ma, 604000, false)).isEqualTo("00");
		assertThat(trangThaiYeuCau(ma)).isEqualTo("Thất bại");
		assertThat(tien(tbp)).isEqualTo("0/604000/Chưa thanh toán");
		assertThat(ipn(ma, 604000, false)).isEqualTo("02");
		String moi = taoYeuCau(tbp);
		assertThat(moi).as("thất bại nhả chỗ ngay").isNotEqualTo(ma);

		assertThat(ipn(ma, 604000, true)).as("tiền về trễ sau thất bại vẫn được ghi").isEqualTo("00");
		assertThat(trangThaiYeuCau(ma)).isEqualTo("Đã thanh toán");
		assertThat(ipn(ma, 604000, true)).isEqualTo("02");
		assertThat(ipn(ma, 604000, false)).isEqualTo("02");
		assertThat(soGiaoDichCong(ma)).isEqualTo(1);
		assertThat(cot("SELECT trang_thai_giao_dich || '/' || ket_qua_doi_soat || '/' || so_tien_giao_dich::bigint "
				+ "FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = ?", ma))
			.isEqualTo("Đang xác minh/Chờ đối soát/604000");
		assertThat(tien(tbp)).isEqualTo("0/604000/Chưa thanh toán");
	}

	// AC-9: hai IPN thành công song song chỉ tạo một giao dịch
	@Test
	void haiIpnSongSongChiTaoMotGiaoDich() throws Exception {
		String ma = taoYeuCau(thongBao());
		ExecutorService luong = Executors.newFixedThreadPool(2);
		try {
			Callable<String> goi = () -> ipn(ma, 604000, true);
			Future<String> a = luong.submit(goi);
			Future<String> b = luong.submit(goi);
			assertThat(List.of(a.get(), b.get())).containsExactlyInAnyOrder("00", "02");
		}
		finally {
			luong.shutdownNow();
		}
		assertThat(soGiaoDichCong(ma)).isEqualTo(1);
	}

	// AC-8, AC-15, AC-17: IPN trễ sau khi đã thu đủ tiền mặt, kế toán hủy giao dịch cổng
	@Test
	void ipnTreSauKhiThuDuTienMatRoiHuyGiaoDichCong() throws Exception {
		String tbp = thongBao();
		String ma = taoYeuCau(tbp);
		this.clock.advance(Duration.ofMinutes(16));
		dangNhapLai();
		String tienMat = lapMotDong(tbp, 604000);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"));
		xacNhan(tienMat, "Khớp", null).andExpect(status().isOk());
		assertThat(ipn(ma, 604000, true)).isEqualTo("00");
		String gd = maGiaoDichCua(ma);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"));
		assertThat(cot("SELECT ket_qua_doi_soat FROM giao_dich_thanh_toan WHERE ma_giao_dich = ?", gd))
			.isEqualTo("Chênh lệch");
		xacNhan(gd, "Chênh lệch", "Đã thu tiền mặt").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.errorCode").value("THANHTOAN_VUOT_DU_NO"));
		huy(gd, "Hoàn tiền trên trang merchant VNPAY").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.giaoDich.trangThaiGiaoDich").value("Đã hủy"));
		assertThat(tien(tbp)).isEqualTo("604000/0/Đã thanh toán");
		assertThat(trangThaiYeuCau(ma)).isEqualTo("Đã thanh toán");
		xem(cuDan(), "/api/v1/payments/status/" + ma).andExpect(jsonPath("$.data.trangThaiGiaoDich").value("Đã hủy"));
	}

}
