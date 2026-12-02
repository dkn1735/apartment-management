package vn.edu.hust.chungcu.thanhtoan.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.chungcu.thanhtoan.cong.ThanhToanCongProperties;
import vn.edu.hust.chungcu.thanhtoan.dto.NoiDungBienNhan;

/**
 * Tuần tự hóa và ký nội dung biên nhận (spec 0028, AC-12, AC-13). Dùng một
 * {@link JsonMapper} riêng, không dùng mapper chung của Spring, để chuỗi đã ký không đổi
 * khi cấu hình chung đổi. Mã kiểm tra là HMAC SHA256 hex thường trên các byte UTF-8 của
 * đúng chuỗi đã lưu.
 */
@Component
class MaHoaBienNhan {

	private final JsonMapper json = JsonMapper.builder().disable(MapperFeature.SORT_PROPERTIES_ALPHABETICALLY).build();

	private final byte[] khoa;

	MaHoaBienNhan(ThanhToanCongProperties properties) {
		this.khoa = properties.bienNhan().khoa().getBytes(StandardCharsets.UTF_8);
	}

	String chuoi(NoiDungBienNhan noiDung) {
		return this.json.writeValueAsString(noiDung);
	}

	NoiDungBienNhan doc(String chuoi) {
		return this.json.readValue(chuoi, NoiDungBienNhan.class);
	}

	String ky(String chuoi) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(this.khoa, "HmacSHA256"));
			return HexFormat.of().formatHex(mac.doFinal(chuoi.getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException ex) {
			throw new IllegalStateException("Không tính được HMAC SHA256", ex);
		}
	}

	boolean hopLe(String chuoi, String maKiemTra) {
		return MessageDigest.isEqual(ky(chuoi).getBytes(StandardCharsets.US_ASCII),
				maKiemTra.getBytes(StandardCharsets.US_ASCII));
	}

}
