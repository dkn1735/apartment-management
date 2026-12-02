package vn.edu.hust.chungcu.thanhtoan.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.chungcu.auth.phanquyen.CongKhai;
import vn.edu.hust.chungcu.thanhtoan.dto.PhanHoiIpn;
import vn.edu.hust.chungcu.thanhtoan.service.XuLyIpnService;

/**
 * Webhook IPN của cổng thanh toán (spec 0028, AC-6).
 * <p>
 * <b>Ngoại lệ có chủ đích của quy ước response</b>: luôn trả HTTP 200 với
 * {@code {"RspCode", "Message"}}, không bọc {@code ApiResponse} và không đi qua
 * {@code GlobalExceptionHandler}. Controller tự bắt mọi lỗi và trả {@code 99}
 * (transaction đã rollback, VNPAY sẽ gửi lại). Đừng "sửa cho đúng quy ước": VNPAY coi mọi
 * phản hồi khác là lỗi và gửi lại mãi.
 */
@Tag(name = "Thanh toán")
@RestController
public class WebhookController {

	private static final Logger log = LoggerFactory.getLogger(WebhookController.class);

	private final XuLyIpnService ipn;

	public WebhookController(XuLyIpnService ipn) {
		this.ipn = ipn;
	}

	@Operation(summary = "Webhook nhận kết quả từ cổng thanh toán (API-UC05-03)",
			description = "IPN của VNPAY gọi bằng GET với các tham số vnp_* trên query. Xác thực bằng chữ ký HMAC "
					+ "SHA512. Luôn trả 200 với RspCode: 00, 01, 02, 04, 97 hoặc 99.")
	@CongKhai
	@GetMapping("/api/v1/payments/webhook")
	public ResponseEntity<PhanHoiIpn> nhan(HttpServletRequest request) {
		try {
			return ResponseEntity.ok(this.ipn.xuLy(request.getParameterMap()));
		}
		catch (Exception ex) {
			log.error("Lỗi khi xử lý IPN, trả 99: loi={}", ex.getClass().getName(), ex);
			return ResponseEntity.ok(PhanHoiIpn.LOI_KHAC);
		}
	}

}
