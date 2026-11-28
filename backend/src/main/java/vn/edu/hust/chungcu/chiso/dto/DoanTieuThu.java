package vn.edu.hust.chungcu.chiso.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Một đoạn tiêu thụ của một đồng hồ trong kỳ (spec 0020, AC-2, AC-3). */
public record DoanTieuThu(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
		"BAN_GHI", "DOAN_NGUNG" }) String nguon,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "DH00000001") String maDongHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String soSeri,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String maBanGhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				allowableValues = { "Hợp lệ", "Chưa ghi", "Chờ xác minh", "Không ghi được",
						"Không đọc được" }) String tinhTrang,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal chiSoDau,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal chiSoCuoi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) BigDecimal luongTieuThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) LocalDate ngayNgung,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean tangBatThuong,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean daSua,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean biTuChoi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
				allowableValues = { "Chấp nhận số đọc", "Quay vòng số", "Thay đồng hồ",
						"Điều chỉnh" }) String loaiNgoaiLe,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true,
				allowableValues = { "Đồng hồ hỏng", "Đứt niêm phong", "Không tiếp cận được" }) String loaiSuCo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true) String ghiChuXacMinh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, nullable = true, example = "2026-09") String kyChoTinhLai){
}
