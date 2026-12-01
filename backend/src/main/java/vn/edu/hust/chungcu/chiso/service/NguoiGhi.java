package vn.edu.hust.chungcu.chiso.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;

/** Người đang ghi và các mốc thời gian của thao tác (spec 0017, Thuật ngữ). */
@Component
class NguoiGhi {

	/** {@code maNvbql} cho cột người cập nhật, {@code maNguoiDung} cho nhật ký. */
	record PhienGhi(String maNguoiDung, String maNvbql, LocalDate homNay, Instant bayGio) {

		String ky() {
			return YearMonth.from(this.homNay).toString();
		}

	}

	private final CuTruDinhDanhService dinhDanh;

	private final Clock clock;

	NguoiGhi(CuTruDinhDanhService dinhDanh, Clock clock) {
		this.dinhDanh = dinhDanh;
		this.clock = clock;
	}

	/** Ném 403 khi người gọi không còn dòng {@code nhan_vien_bql} (AC-14). */
	PhienGhi cua(PhamViTruyCap phamVi) {
		String maNv = this.dinhDanh.maNvbqlCua(phamVi.maNguoiDung()).orElseThrow(DongHoLoi::khongCoQuyen);
		return new PhienGhi(phamVi.maNguoiDung(), maNv, LocalDate.now(this.clock),
				Instant.now(this.clock).truncatedTo(ChronoUnit.MICROS));
	}

}
