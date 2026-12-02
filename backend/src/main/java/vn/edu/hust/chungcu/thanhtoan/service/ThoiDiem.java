package vn.edu.hust.chungcu.thanhtoan.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Một lần đọc giờ: {@code bayGio} cắt về micro giây, {@code homNay} theo múi giờ của
 * Clock.
 */
record ThoiDiem(Instant bayGio, LocalDate homNay) {

	static ThoiDiem cua(Clock clock) {
		Instant bayGio = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
		return new ThoiDiem(bayGio, bayGio.atZone(clock.getZone()).toLocalDate());
	}

}
