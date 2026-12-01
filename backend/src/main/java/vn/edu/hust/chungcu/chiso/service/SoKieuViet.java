package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Số trong câu lỗi theo kiểu Việt Nam, ví dụ {@code 1.234,5} (spec 0017, AC-11). */
final class SoKieuViet {

	private SoKieuViet() {
	}

	static String in(BigDecimal so) {
		DecimalFormatSymbols kyHieu = new DecimalFormatSymbols(Locale.ROOT);
		kyHieu.setGroupingSeparator('.');
		kyHieu.setDecimalSeparator(',');
		return new DecimalFormat("#,##0.##", kyHieu).format(so);
	}

}
