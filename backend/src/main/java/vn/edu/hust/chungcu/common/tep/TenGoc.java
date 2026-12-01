package vn.edu.hust.chungcu.common.tep;

import java.text.Normalizer;
import java.util.regex.Pattern;

/** Làm sạch tên tệp client gửi, chỉ để hiển thị (spec 0021, AC-2). */
final class TenGoc {

	private static final int DAI_TOI_DA = 255;

	private static final Pattern DIEU_KHIEN = Pattern.compile("\\p{Cc}");

	private TenGoc() {
	}

	/** Bỏ đường dẫn và ký tự điều khiển, NFC, cắt 255 ký tự; rỗng thì {@code null}. */
	static String lamSach(String raw) {
		if (raw == null) {
			return null;
		}
		String ten = raw.substring(Math.max(raw.lastIndexOf('/'), raw.lastIndexOf('\\')) + 1);
		ten = Normalizer.normalize(DIEU_KHIEN.matcher(ten).replaceAll(""), Normalizer.Form.NFC).strip();
		// Cắt theo ký tự Unicode, cùng cách đếm của VARCHAR
		if (ten.codePointCount(0, ten.length()) > DAI_TOI_DA) {
			ten = ten.substring(0, ten.offsetByCodePoints(0, DAI_TOI_DA));
		}
		return ten.isEmpty() ? null : ten;
	}

}
