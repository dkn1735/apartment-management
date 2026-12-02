package vn.edu.hust.chungcu.bieuphi.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;

/**
 * Một lần đọc giờ của một request (spec 0023, thuật ngữ): {@code homNay} và
 * {@code thangHienTai} theo múi giờ của {@code Clock}, {@code bayGio} cắt về micro giây.
 */
record ThoiDiem(Instant bayGio, LocalDate homNay, YearMonth thangHienTai) {

	static ThoiDiem cua(Clock clock) {
		Instant bayGio = Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
		LocalDate homNay = bayGio.atZone(clock.getZone()).toLocalDate();
		return new ThoiDiem(bayGio, homNay, YearMonth.from(homNay));
	}

}
