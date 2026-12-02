package vn.edu.hust.chungcu.thanhtoan.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Số tiền trả ra luôn là số nguyên đồng, scale 0 (spec 0027, AC-13). */
final class TienNguyen {

	private TienNguyen() {
	}

	static BigDecimal dong(BigDecimal v) {
		return (v == null) ? null : v.setScale(0, RoundingMode.UNNECESSARY);
	}

}
