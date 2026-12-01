package vn.edu.hust.chungcu.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import vn.edu.hust.chungcu.auth.service.AuthCookies;

/**
 * Backend không khởi động khi {@code JWT_SECRET} sai; cờ {@code Secure} theo cấu hình
 * (AC-11).
 */
class AppPropertiesTest {

	private static final String KHOA_HOP_LE = "app.security.jwt-secret=" + "k".repeat(32);

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
		.withUserConfiguration(Config.class)
		.withPropertyValues("app.timezone=Asia/Ho_Chi_Minh", "app.security.access-token-ttl=PT15M",
				"app.security.refresh-token-ttl=P7D", "app.security.bcrypt-cost=12", "app.security.cookie-secure=true",
				"app.security.session-max-lifetime=P30D", "app.security.refresh-reuse-grace=PT30S",
				"app.security.session-retention=P30D", "app.security.session-cleanup-cron=0 0 3 * * *",
				"app.security.password-reset-ttl=PT30M", "app.public-url=http://localhost:3000",
				"app.mail.from=chungcu@localhost", "app.tep.thu-muc=tep", "app.tep.cron-don=0 17 * * * *");

	@Test
	void thieuJwtSecretThiKhongKhoiDong() {
		this.runner.run(
				context -> assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("JWT_SECRET"));
		this.runner.withPropertyValues("app.security.jwt-secret=")
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("JWT_SECRET"));
	}

	@Test
	void jwtSecret31ByteThiKhongKhoiDong() {
		this.runner.withPropertyValues("app.security.jwt-secret=" + "k".repeat(31))
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("JWT_SECRET phải dài ít nhất 32 byte"));
	}

	@Test
	void jwtSecretDemTheoByteUtf8() {
		// 11 ký tự "ệ" là 33 byte UTF-8
		this.runner.withPropertyValues("app.security.jwt-secret=" + "ệ".repeat(11))
			.run(context -> assertThat(context).hasNotFailed());
	}

	@Test
	void jwtSecretLaChuoiMauThiKhongKhoiDong() {
		this.runner.withPropertyValues("app.security.jwt-secret=" + AppProperties.Security.JWT_SECRET_MAU)
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("JWT_SECRET đang là chuỗi mẫu"));
	}

	// Spec 0005: dòng đã xoay vòng phải sống ít nhất bằng tuổi tối đa của họ phiên
	@Test
	void sessionRetentionNhoHonMaxLifetimeThiKhongKhoiDong() {
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.security.session-retention=P29D")
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("session-retention phải không nhỏ hơn"));
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.security.session-retention=P30D")
			.run(context -> assertThat(context).hasNotFailed());
	}

	@Test
	void refreshReuseGraceNgoaiKhoangThiKhongKhoiDong() {
		for (String grace : new String[] { "PT0S", "PT61S", "-PT1S" }) {
			this.runner.withPropertyValues(KHOA_HOP_LE, "app.security.refresh-reuse-grace=" + grace)
				.run(context -> assertThat(context).hasFailed()
					.getFailure()
					.rootCause()
					.hasMessageContaining("refresh-reuse-grace phải lớn hơn 0"));
		}
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.security.refresh-reuse-grace=PT60S")
			.run(context -> assertThat(context).hasNotFailed());
	}

	@Test
	void cookieSecureMacDinhCoCoSecure() {
		this.runner.withPropertyValues(KHOA_HOP_LE).withBean(AuthCookies.class).run(context -> {
			assertThat(context.getBean(AuthCookies.class).dat("a", "r", Duration.ofDays(7)).get("Set-Cookie"))
				.hasSize(3)
				.allSatisfy(cookie -> assertThat(cookie).contains("; Secure"));
		});
	}

	@Test
	void cookieSecureFalseThiKhongCoCoSecure() {
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.security.cookie-secure=false")
			.withBean(AuthCookies.class)
			.run(context -> {
				assertThat(context.getBean(AuthCookies.class).dat("a", "r", Duration.ofDays(7)).get("Set-Cookie"))
					.hasSize(3)
					.allSatisfy(cookie -> assertThat(cookie).doesNotContain("Secure"));
				assertThat(context.getBean(AuthCookies.class).xoa().get("Set-Cookie")).hasSize(3)
					.allSatisfy(cookie -> assertThat(cookie).contains("Max-Age=0"));
			});
	}

	// Spec 0010, AC-14: thiếu URL gốc hay người gửi thì không khởi động, thông báo nêu
	// tên
	@Test
	void thieuPublicUrlHoacMailFromThiKhongKhoiDong() {
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.public-url=")
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("APP_PUBLIC_URL"));
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.mail.from=")
			.run(context -> assertThat(context).hasFailed().getFailure().rootCause().hasMessageContaining("MAIL_FROM"));
	}

	@Test
	void publicUrlPhaiLaHttpVaBoDauGachCuoi() {
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.public-url=ftp://x")
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("APP_PUBLIC_URL phải bắt đầu bằng http:// hoặc https://"));
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.public-url=https://x.vn/")
			.run(context -> assertThat(context.getBean(AppProperties.class).publicUrl()).isEqualTo("https://x.vn"));
	}

	// Spec 0021, AC-10: prod để trống thì không khởi động
	@Test
	void thieuThuMucTepThiKhongKhoiDong() {
		this.runner.withPropertyValues(KHOA_HOP_LE, "app.tep.thu-muc=")
			.run(context -> assertThat(context).hasFailed()
				.getFailure()
				.rootCause()
				.hasMessageContaining("Thiếu APP_TEP_THU_MUC (thư mục lưu tệp)"));
	}

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties(AppProperties.class)
	static class Config {

	}

}
