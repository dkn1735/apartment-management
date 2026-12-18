package vn.edu.hust.chungcu.hotro.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * Chi tiết một phiếu kèm dòng thời gian (spec 0038, AC-8). Các trường do điều phối (UC07)
 * điền là null ở lát này.
 */
public record ChiTietPhieuHoTro(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maTicket,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String phanLoaiSuCo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tieuDe,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String moTaChiTiet,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String viTri,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String mucDoUuTien,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant thoiGianGui,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String nguoiGui,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String kyThuatVien,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Instant hanHoanThanhSla,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Instant thoiGianHoanThanh,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String ketQuaTuanThuSla,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String lyDoTuChoiHoacTamHoan,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String ketQuaNghiemThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<BuocDongThoiGian> dongThoiGian,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<TepDinhKemPhieu> tepDinhKem) {

	/** Bản sao có danh sách tệp đính kèm (spec 0039, AC-10). */
	public ChiTietPhieuHoTro voiTepDinhKem(List<TepDinhKemPhieu> tep) {
		return new ChiTietPhieuHoTro(this.maTicket, this.maCanHo, this.maToaNha, this.phanLoaiSuCo, this.tieuDe,
				this.moTaChiTiet, this.viTri, this.trangThai, this.mucDoUuTien, this.thoiGianGui, this.nguoiGui,
				this.kyThuatVien, this.hanHoanThanhSla, this.thoiGianHoanThanh, this.ketQuaTuanThuSla,
				this.lyDoTuChoiHoacTamHoan, this.ketQuaNghiemThu, this.dongThoiGian, tep);
	}

}
