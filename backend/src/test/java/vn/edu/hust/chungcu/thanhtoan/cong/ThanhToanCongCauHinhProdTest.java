package vn.edu.hust.chungcu.thanhtoan.cong;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import vn.edu.hust.chungcu.common.config.AppProperties;

/**
 * Profile {@code prod} thiếu biến của thanh toán trực tuyến thì backend dừng lúc khởi
 * động, thông báo nêu tên biến (spec 0028, Configuration required).
 */
class ThanhToanCongCauHinhProdTest {

	private static final String KHOA = "app.thanh-toan.bien-nhan.khoa=khoa-bien-nhan-thu-nghiem-0123456789";

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
		.withUserConfiguration(CauHinh.class)
		.withPropertyValues("app.timezone=Asia/Ho_Chi_Minh", "app.security.jwt-secret=" + "k".repeat(32),
				"app.security.access-token-ttl=PT15M", "app.security.refresh-token-ttl=P7D",
				"app.security.bcrypt-cost=12", "app.security.cookie-secure=true",
				"app.security.session-max-lifetime=P30D", "app.security.refresh-reuse-grace=PT30S",
				"app.security.session-retention=P30D", "app.security.session-cleanup-cron=0 0 3 * * *",
				"app.security.password-reset-ttl=PT30M", "app.public-url=http://localhost:3000",
				"app.mail.from=chungcu@localhost", "app.tep.thu-muc=tep", "app.tep.cron-don=0 17 * * * *");

	@Test
	void prodKhongCoGiaTriMacDinh() throws Exception {
		List<PropertySource<?>> nguon = new YamlPropertySourceLoader().load("prod",
				new ClassPathResource("application-prod.yml"));
		assertThat(nguon).singleElement().satisfies(n -> {
			assertThat(n.getProperty("app.thanh-toan.cong")).hasToString("${APP_THANH_TOAN_CONG:}");
			assertThat(n.getProperty("app.thanh-toan.bien-nhan.khoa")).hasToString("${APP_BIEN_NHAN_KHOA:}");
		});
	}

	@Test
	void thieuCongThiKhongKhoiDong() {
		this.runner.withPropertyValues("app.thanh-toan.cong=", KHOA)
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("APP_THANH_TOAN_CONG"));
	}

	@Test
	void vnpayThieuBiMatThiKhongKhoiDong() {
		this.runner
			.withPropertyValues("app.thanh-toan.cong=vnpay", "app.thanh-toan.vnpay.tmn-code=TMN",
					"app.thanh-toan.vnpay.pay-url=https://sandbox.vnpayment.vn/paymentv2/vpcpay.html", KHOA)
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("VNPAY_HASH_SECRET"));
	}

	@Test
	void thieuKhoaBienNhanThiKhongKhoiDong() {
		this.runner.withPropertyValues("app.thanh-toan.cong=gia-lap", "app.thanh-toan.bien-nhan.khoa=")
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("APP_BIEN_NHAN_KHOA"));
	}

	@Test
	void giaLapDuCauHinhThiKhoiDongVoiCongGiaLap() {
		this.runner.withPropertyValues("app.thanh-toan.cong=gia-lap", KHOA)
			.run(context -> assertThat(context).hasNotFailed()
				.getBean(CongThanhToan.class)
				.isInstanceOf(GiaLapCong.class));
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties({ ThanhToanCongProperties.class, AppProperties.class })
	@Import(CongThanhToanConfig.class)
	static class CauHinh {

	}

}
