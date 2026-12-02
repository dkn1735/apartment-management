package vn.edu.hust.chungcu.thongbaophi.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Số liệu trước khi phát hành và tiến độ gửi của lô (spec 0026, AC-10). */
public record KiemTraPhatHanhResponse(
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-10") String kyTinhPhi,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) String maToaNha,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soBanNhap,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED,
				description = "Tổng các bản nháp của lô, đồng") BigDecimal tongTienPhaiThu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soCoGhiChu,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soHanDaQua,
		@Schema(requiredMode = Schema.RequiredMode.NOT_REQUIRED, nullable = true) LocalDate hanSomNhat,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soKhongNguoiNhan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soNguoiNhan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soDaPhatHanh,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soGuiThatBai,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soThatBaiKhongNguoiNhan,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soGuiLaiDuoc,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soDangGui,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) TienDoGuiThu guiThu) {

	/** Số thư của mọi thông báo kỳ của lô, qua mọi lần gửi, theo trạng thái. */
	public record TienDoGuiThu(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soChoGui,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soDaGui,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soThatBai,
			@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int soBoQua) {
	}

}
