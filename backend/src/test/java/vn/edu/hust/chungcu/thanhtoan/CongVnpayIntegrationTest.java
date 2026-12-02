package vn.edu.hust.chungcu.thanhtoan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.thanhtoan.cong.KyVnpay;

/**
 * Cổng {@code vnpay} (spec 0028, AC-5, AC-7, AC-10): URL trỏ sang VNPAY, IPN ký bằng
 * {@code VNPAY_HASH_SECRET} được nhận, đường giả lập không tồn tại.
 */
@TestPropertySource(properties = { "app.thanh-toan.cong=vnpay", "app.thanh-toan.vnpay.tmn-code=TESTTMN1",
		"app.thanh-toan.vnpay.hash-secret=bi-mat-vnpay-chi-dung-trong-test",
		"app.thanh-toan.vnpay.pay-url=https://sandbox.vnpayment.vn/paymentv2/vpcpay.html" })
class CongVnpayIntegrationTest extends ThanhToanTestBase {

	@Test
	void taoUrlVnpayNhanIpnDungChuKyVaKhongCoDuongGiaLap() throws Exception {
		String cuDan = new AuthApi(this.mockMvc).accessToken(BQT_VA_CU_DAN);
		JsonNode yc = data(gui(post("/api/v1/payments/create-intent"), cuDan, Map.of("maThongBaoPhi", thongBao()))
			.andExpect(status().isCreated()));
		String ma = yc.get("maYeuCau").asString();
		assertThat(yc.get("urlThanhToan").asString()).startsWith("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?")
			.contains("vnp_TmnCode=TESTTMN1", "vnp_TxnRef=" + ma, "vnp_Amount=60400000", "vnp_SecureHash=");
		gui(post("/api/v1/payments/simulator/" + ma), cuDan, Map.of("ketQua", "THANH_CONG"))
			.andExpect(status().isNotFound());

		Map<String, String> p = new HashMap<>();
		p.put("vnp_TmnCode", "TESTTMN1");
		p.put("vnp_TxnRef", ma);
		p.put("vnp_Amount", "60400000");
		p.put("vnp_ResponseCode", "00");
		p.put("vnp_TransactionStatus", "00");
		p.put("vnp_TransactionNo", "14123456");
		p.put("vnp_OrderInfo", "Thanh toan phi");
		p.put("vnp_SecureHashType", "HmacSHA512");
		p.put("vnp_SecureHash", KyVnpay.ky(p, "bi-mat-vnpay-chi-dung-trong-test".getBytes(StandardCharsets.UTF_8)));
		var r = get("/api/v1/payments/webhook");
		p.forEach((k, v) -> r.queryParam(k, v));
		assertThat(this.mockMvc.perform(r).andReturn().getResponse().getContentAsString())
			.isEqualTo("{\"RspCode\":\"00\",\"Message\":\"Confirm Success\"}");
		assertThat(this.jdbc.queryForObject("SELECT count(*) FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = ?",
				Long.class, ma))
			.isEqualTo(1);
	}

	// Spec 0029, AC-2: vnp_IpAddr là IP kết nối, bỏ qua X-Forwarded-For
	@Test
	void vnpIpAddrLaDiaChiKetNoiKhongPhaiXForwardedFor() throws Exception {
		String cuDan = new AuthApi(this.mockMvc).accessToken(BQT_VA_CU_DAN);
		var yeuCau = post("/api/v1/payments/create-intent").header("X-Forwarded-For", "9.9.9.9").with(request -> {
			request.setRemoteAddr("10.0.0.5");
			return request;
		});
		JsonNode yc = data(gui(yeuCau, cuDan, Map.of("maThongBaoPhi", thongBao())).andExpect(status().isCreated()));
		assertThat(yc.get("urlThanhToan").asString()).contains("vnp_IpAddr=10.0.0.5").doesNotContain("9.9.9.9");
	}

}
