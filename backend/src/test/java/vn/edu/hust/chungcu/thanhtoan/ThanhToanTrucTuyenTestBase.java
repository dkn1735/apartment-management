package vn.edu.hust.chungcu.thanhtoan;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.auth.AuthApi;
import vn.edu.hust.chungcu.thanhtoan.cong.KhoaGiaLap;

/**
 * Nền chung của test thanh toán trực tuyến (spec 0028), cổng {@code gia-lap}. Cư dân thử
 * là 0900000006 ở căn {@code A-0101}; IPN được ký bằng khóa giả lập của tiến trình.
 */
abstract class ThanhToanTrucTuyenTestBase extends ThanhToanTestBase {

	@Autowired
	KhoaGiaLap khoaGiaLap;

	/** Access token sống 15 phút: tiến đồng hồ xa hơn thì đăng nhập lại cả kế toán. */
	String dangNhapLai() throws Exception {
		this.keToan = new AuthApi(this.mockMvc).accessToken(KE_TOAN);
		return cuDan();
	}

	String cuDan() throws Exception {
		return new AuthApi(this.mockMvc).accessToken(BQT_VA_CU_DAN);
	}

	ResultActions taoYeuCau(String token, String maThongBaoPhi) throws Exception {
		return gui(post("/api/v1/payments/create-intent"), token, Map.of("maThongBaoPhi", maThongBaoPhi));
	}

	/** Tạo yêu cầu bằng cư dân thử, trả mã yêu cầu. */
	String taoYeuCau(String maThongBaoPhi) throws Exception {
		return data(taoYeuCau(cuDan(), maThongBaoPhi)).get("maYeuCau").asString();
	}

	/** Tham số IPN đúng định dạng VNPAY, chưa ký. */
	Map<String, String> thamSoIpn(String maYeuCau, long soTien, boolean thanhCong) {
		String ma = thanhCong ? "00" : "24";
		Map<String, String> p = new HashMap<>();
		p.put("vnp_TmnCode", "GIALAP01");
		p.put("vnp_TxnRef", maYeuCau);
		p.put("vnp_Amount", String.valueOf(soTien * 100));
		p.put("vnp_ResponseCode", ma);
		p.put("vnp_TransactionStatus", ma);
		p.put("vnp_TransactionNo", "14000001");
		p.put("vnp_BankCode", "NCB");
		p.put("vnp_OrderInfo", "Thanh toan phi");
		p.put("vnp_PayDate", "20261116080500");
		return p;
	}

	/** Gửi IPN đã ký; {@code suaSau} đổi tham số sau khi ký (để thử sai chữ ký). */
	String ipn(Map<String, String> p, Map<String, String> suaSau) throws Exception {
		Map<String, String> gui = new HashMap<>(p);
		gui.put("vnp_SecureHash", this.khoaGiaLap.ky(p));
		gui.putAll(suaSau);
		MockHttpServletRequestBuilder r = get("/api/v1/payments/webhook");
		gui.forEach((k, v) -> r.queryParam(k, v));
		JsonNode body = JSON.readTree(this.mockMvc.perform(r).andReturn().getResponse().getContentAsString());
		return body.get("RspCode").asString();
	}

	String ipn(String maYeuCau, long soTien, boolean thanhCong) throws Exception {
		return ipn(thamSoIpn(maYeuCau, soTien, thanhCong), Map.of());
	}

	String cot(String sql, Object... thamSo) {
		return this.jdbc.queryForObject(sql, String.class, thamSo);
	}

	long dem(String sql, Object... thamSo) {
		return this.jdbc.queryForObject(sql, Long.class, thamSo);
	}

	String trangThaiYeuCau(String maYeuCau) {
		return cot("SELECT trang_thai FROM yeu_cau_thanh_toan_cong WHERE ma_yeu_cau = ?", maYeuCau);
	}

	long soGiaoDichCong(String maYeuCau) {
		return dem("SELECT count(*) FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = ?", maYeuCau);
	}

	String maGiaoDichCua(String maYeuCau) {
		return cot("SELECT ma_giao_dich FROM giao_dich_thanh_toan WHERE ma_tham_chieu_hoa_don = ?", maYeuCau);
	}

}
