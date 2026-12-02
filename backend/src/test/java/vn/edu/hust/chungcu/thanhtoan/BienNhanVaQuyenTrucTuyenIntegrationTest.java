package vn.edu.hust.chungcu.thanhtoan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.common.email.EmailGui;
import vn.edu.hust.chungcu.common.email.EmailSender;

/**
 * Biên nhận, email biên nhận và phân quyền của UC05 (spec 0028, AC-2, AC-10 tới AC-15).
 */
class BienNhanVaQuyenTrucTuyenIntegrationTest extends ThanhToanTrucTuyenTestBase {

	@MockitoBean
	EmailSender sender;

	// AC-12, AC-13, AC-14, AC-15: biên nhận cho tiền mặt, sửa tay, hủy sau gạch
	@Test
	void xacNhanTienMatCapBienNhanVaGuiEmail() throws Exception {
		String tbp = thongBao();
		String gd = lapMotDong(tbp, 300000);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"));
		xacNhan(gd, "Chênh lệch", "Nộp một phần").andExpect(status().isOk());
		String cuDan = cuDan();
		xem(cuDan, "/api/v1/payments/" + gd + "/receipt").andExpect(status().isOk())
			.andExpect(jsonPath("$.message").value("Lấy biên nhận điện tử thành công"))
			.andExpect(jsonPath("$.data.maBienNhan").value(org.hamcrest.Matchers.matchesPattern("^BN[0-9]{8}$")))
			.andExpect(jsonPath("$.data.hopLe").value(true))
			.andExpect(jsonPath("$.data.trangThaiGiaoDich").value("Thành công"))
			.andExpect(jsonPath("$.data.noiDung.maGiaoDich").value(gd))
			.andExpect(jsonPath("$.data.noiDung.phuongThuc").value("Tiền mặt"))
			.andExpect(jsonPath("$.data.noiDung.soTien").value(300000))
			.andExpect(jsonPath("$.data.noiDung.soTienDaThuSau").value(300000))
			.andExpect(jsonPath("$.data.noiDung.duNoConLaiSau").value(304000))
			.andExpect(jsonPath("$.data.noiDung.maCanHo").value(CAN))
			.andExpect(jsonPath("$.data.noiDung.hoTenNguoiNop").value("Đặng Ban Quản Trị"))
			.andExpect(jsonPath("$.data.noiDung.hoTenKeToanXacNhan").value("Phạm Kế Toán"))
			.andExpect(jsonPath("$.data.noiDung.ngayCap").value("2026-11-16T01:00:00Z"));
		assertThat(cot("SELECT chi_tiet_thay_doi->>'maBienNhan' FROM nhat_ky_he_thong WHERE "
				+ "loai_thao_tac = 'THANHTOAN_XAC_NHAN_GACH_NO' AND doi_tuong_tac_dong = ? ORDER BY thoi_gian_ghi DESC "
				+ "LIMIT 1", "GiaoDichThanhToan:" + gd))
			.matches("^BN[0-9]{8}$");
		ArgumentCaptor<EmailGui> thu = ArgumentCaptor.forClass(EmailGui.class);
		verify(this.sender, timeout(5000)).gui(thu.capture());
		assertThat(thu.getValue().nguoiNhan()).isEqualTo("bqt@chungcu.test");
		assertThat(thu.getValue().tieuDe()).startsWith("Biên nhận thanh toán BN");
		assertThat(thu.getValue().chuThuong()).contains("300.000 đ", "2031-01", CAN,
				"http://localhost:3000/bien-nhan/" + gd);

		huy(gd, "Thu nhầm").andExpect(status().isOk());
		xem(cuDan, "/api/v1/payments/" + gd + "/receipt")
			.andExpect(jsonPath("$.data.trangThaiGiaoDich").value("Đã hủy"))
			.andExpect(jsonPath("$.data.hopLe").value(true));
		this.jdbc.update("""
				UPDATE bien_nhan_dien_tu SET noi_dung_bien_nhan = replace(noi_dung_bien_nhan, '"soTien":300000',
				    '"soTien":3000000') WHERE ma_giao_dich = ?""", gd);
		xem(this.keToan, "/api/v1/payments/" + gd + "/receipt").andExpect(jsonPath("$.data.hopLe").value(false))
			.andExpect(jsonPath("$.data.noiDung.soTien").value(3000000));
	}

	// AC-12: giao dịch đã thành công trước tính năng này không có biên nhận
	@Test
	void giaoDichCuKhongCoBienNhan() throws Exception {
		String cu = cot("SELECT ma_giao_dich FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = 'PT90000001'");
		xem(this.keToan, "/api/v1/payments/" + cu + "/receipt").andExpect(status().isNotFound());
		xem(this.keToan, "/api/v1/payments/GD99999999/receipt").andExpect(status().isNotFound());
		xem(this.keToan, "/api/v1/payments/khong-hop-le/receipt").andExpect(status().isNotFound());
	}

	// AC-14: gửi lỗi không ảnh hưởng gạch nợ
	@Test
	void emailLoiVanGachNo() throws Exception {
		doThrow(new IllegalStateException("smtp")).when(this.sender).gui(any());
		String tbp = thongBao();
		String gd = lapMotDong(tbp, 604000);
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"));
		xacNhan(gd, "Khớp", null).andExpect(status().isOk());
		verify(this.sender, timeout(5000)).gui(any());
		assertThat(tien(tbp)).isEqualTo("604000/0/Đã thanh toán");
	}

	// AC-2, AC-10, AC-11, AC-13: ngoài phạm vi 404, sai vai trò 403
	@Test
	void phanQuyenTheoVaiTroVaPhamViCan() throws Exception {
		String tbp = thongBao();
		String ma = taoYeuCau(tbp);
		String cuDanKhac = new AuthApi(this.mockMvc).accessToken(CU_DAN);
		taoYeuCau(cuDanKhac, tbp).andExpect(status().isNotFound());
		xem(cuDanKhac, "/api/v1/payments/status/" + ma).andExpect(status().isNotFound());
		gui(post("/api/v1/payments/simulator/" + ma), cuDanKhac, Map.of("ketQua", "THANH_CONG"))
			.andExpect(status().isNotFound());
		assertThat(ipn(ma, 604000, true)).isEqualTo("00");
		String gd = maGiaoDichCua(ma);
		xacNhanSau(gd);
		xem(cuDanKhac, "/api/v1/payments/" + gd + "/receipt").andExpect(status().isNotFound());
		xem(cuDanKhac, "/api/v1/resident/billing-notices/unpaid").andExpect(status().isOk())
			.andExpect(jsonPath("$.data.thongBao[?(@.maThongBaoPhi == '" + tbp + "')]").isEmpty());

		taoYeuCau(this.keToan, tbp).andExpect(status().isForbidden());
		xem(this.keToan, "/api/v1/payments/status/" + ma).andExpect(status().isOk());
		xem(this.keToan, "/api/v1/payments/" + gd + "/receipt").andExpect(status().isOk());
		String bql = new AuthApi(this.mockMvc).accessToken(BQL);
		xem(bql, "/api/v1/payments/status/" + ma).andExpect(status().isForbidden());
		xem(this.keToan, "/api/v1/payments/status/TT99999999").andExpect(status().isNotFound());
	}

	private void xacNhanSau(String gd) throws Exception {
		chayDoiSoat(Map.of("kyTinhPhi", "2031-01"));
		xacNhan(gd, "Khớp", null).andExpect(status().isOk());
		verify(this.sender, timeout(5000)).gui(any());
		verify(this.sender, never()).gui(org.mockito.ArgumentMatchers.argThat(e -> e.nguoiNhan().isBlank()));
	}

}
