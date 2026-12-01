package vn.edu.hust.chungcu.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * Tòa phụ trách của một tài khoản (spec 0022, AC-4).
 *
 * @param apDung {@code true} khi tài khoản có ít nhất một vai trò theo tòa
 * @param toaNha mọi tòa trong hệ thống, tăng dần theo mã
 */
public record TaiKhoanToaNhaResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean apDung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ToaNhaGan> toaNha) {

	/**
	 * @param ganLuc {@code null} khi chưa gán
	 */
	public record ToaNhaGan(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maToaNha,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tenToaNha,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean duocGan,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) Instant ganLuc) {
	}

}
