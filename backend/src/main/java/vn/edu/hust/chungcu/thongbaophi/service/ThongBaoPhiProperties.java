package vn.edu.hust.chungcu.thongbaophi.service;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Cấu hình tác vụ gửi thư báo phí (spec 0026, Configuration required).
 *
 * @param chuKy khoảng nghỉ giữa hai lần job lưới an toàn chạy
 * @param lo số thư đọc mỗi đợt
 * @param nghiGiuaThu nghỉ giữa hai thư, để hạ tốc độ khi nhà cung cấp SMTP giới hạn
 */
@Validated
@ConfigurationProperties("app.thongbaophi.gui-thu")
public record ThongBaoPhiProperties(@NotNull(message = "Thiếu app.thongbaophi.gui-thu.chu-ky") Duration chuKy,
		@Min(value = 1, message = "app.thongbaophi.gui-thu.lo phải từ 1 trở lên") int lo,
		@NotNull(message = "Thiếu app.thongbaophi.gui-thu.nghi-giua-thu") Duration nghiGiuaThu) {
}
