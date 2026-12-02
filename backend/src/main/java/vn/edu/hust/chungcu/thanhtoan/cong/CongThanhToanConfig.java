package vn.edu.hust.chungcu.thanhtoan.cong;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.edu.hust.chungcu.common.config.AppProperties;

/**
 * Chọn cổng theo {@code app.thanh-toan.cong} (spec 0028, Decision). Cổng dựng bằng một
 * phương thức nhận {@link ThanhToanCongProperties}, để cấu hình sai luôn báo bằng thông
 * báo của validate thay vì "không có bean".
 */
@Configuration(proxyBeanMethods = false)
public class CongThanhToanConfig {

	@Bean
	@ConditionalOnProperty(name = "app.thanh-toan.cong", havingValue = ThanhToanCongProperties.GIA_LAP)
	KhoaGiaLap khoaGiaLap() {
		return new KhoaGiaLap();
	}

	@Bean
	CongThanhToan congThanhToan(ThanhToanCongProperties properties, AppProperties app,
			org.springframework.beans.factory.ObjectProvider<KhoaGiaLap> khoaGiaLap) {
		if (properties.laVnpay()) {
			return new VnpayCong(properties.vnpay(), app.publicUrl());
		}
		return new GiaLapCong(khoaGiaLap.getObject(), app.publicUrl());
	}

}
