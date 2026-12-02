package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import vn.edu.hust.chungcu.bieuphi.dto.KhoanBieuPhi;

/**
 * Chi tiết một thông báo phí gồm dòng chi tiết và đoạn tiêu thụ đã tính (spec 0024,
 * AC-16), dư nợ và lịch sử nộp (spec 0025, AC-7), lúc và người phát hành cùng các thư đã
 * gửi (spec 0026, AC-17). Cư dân nhận {@code hoTenKeToan}, {@code hoTenKeToanPhatHanh} và
 * mọi {@code maBanGhi} là {@code null}, {@code guiThu} là danh sách rỗng.
 */
public record ThongBaoPhiChiTiet(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "TBP00000001") String maThongBaoPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A-0101") String maCanHo,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "A") String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-11") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal tongTienPhaiThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soTienDaThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal duNoConLai,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) LocalDate ngayPhatHanh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate hanThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThaiPhatHanh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String trangThaiThanhToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean coGhiChu,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Integer soNgayQuaHan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant tinhLuc,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenKeToan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DongChiTiet> dong,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DoanDaTinh> doan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<GiaoDichDaNop> lichSuNop,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Instant phatHanhLuc,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String hoTenKeToanPhatHanh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<ThuDaGui> guiThu) {

	/** Một dòng của thông báo. */
	public record DongChiTiet(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int thuTu,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) KhoanBieuPhi khoanPhi,
			@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) Integer bac,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String tenKhoanMuc,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal soLuong,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String donViTinh,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal donGia,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal thanhTien,
			@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String ghiChu) {
	}

	/** Một đoạn tiêu thụ đã dùng để lập phí. */
	public record DoanDaTinh(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String maDongHo,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {
					"Điện", "Nước" }) String loaiDongHo,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
					allowableValues = { "BAN_GHI", "DOAN_NGUNG" }) String nguon,
			@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maBanGhi,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) BigDecimal luongTieuThu){
	}

}
