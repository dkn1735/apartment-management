package vn.edu.hust.chungcu.chiso.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import vn.edu.hust.chungcu.common.error.ErrorResponse.FieldError;

/** Công thức lượng theo loại ngoại lệ (spec 0019, AC-7, AC-8). */
class LuongNgoaiLeTest {

	// covers: AC-8
	@Test
	void tinhDungTungLoai() {
		assertThat(tinh("Chấp nhận số đọc", "900", "960", null, null, null, null).luong()).isEqualByComparingTo("60");
		assertThat(tinh("Quay vòng số", "5000", "40", "10000", null, null, null).luong()).isEqualByComparingTo("5040");
		assertThat(tinh("Thay đồng hồ", "100", "30", null, "120.5", "5", null).luong()).isEqualByComparingTo("45.5");
		assertThat(tinh("Điều chỉnh", "100", "95", null, null, null, "0").luong()).isEqualByComparingTo("0");
	}

	// covers: AC-7
	@Test
	void dieuKienSaiGanDungTruong() {
		assertThat(tinh("Chấp nhận số đọc", "1000", "999.5", null, null, null, null).loi())
			.containsExactly(new FieldError("loaiNgoaiLe",
					"Chỉ số 999,5 nhỏ hơn chỉ số kỳ trước (1.000), không chấp nhận nguyên số được"));
		assertThat(tinh("Quay vòng số", "100", "100", "100", null, null, null).loi()).containsExactly(
				new FieldError("loaiNgoaiLe",
						"Chỉ số 100 không nhỏ hơn chỉ số kỳ trước (100), không phải quay vòng số"),
				new FieldError("giaTriQuayVong", "Giá trị quay vòng phải lớn hơn chỉ số kỳ trước (100)"));
		assertThat(tinh("Thay đồng hồ", "100", "30", null, "99", "31", null).loi()).containsExactly(
				new FieldError("chiSoCuoiCu", "Chỉ số cuối của đồng hồ cũ không được nhỏ hơn chỉ số kỳ trước (100)"),
				new FieldError("chiSoDauMoi", "Chỉ số đầu của đồng hồ mới không được lớn hơn chỉ số hiện tại (30)"));
	}

	// covers: AC-7: chỉ thay đồng hồ cộng được hai đoạn lớn hơn giới hạn
	@Test
	void luongVuotGioiHanBiChan() {
		LuongNgoaiLe.KetQua ketQua = tinh("Thay đồng hồ", "0", "9999999999.99", null, "9999999999.99", "0", null);
		assertThat(ketQua.luong()).isNull();
		assertThat(ketQua.loi()).containsExactly(
				new FieldError("loaiNgoaiLe", "Lượng tiêu thụ tính ra (19.999.999.999,98) vượt 9999999999,99"));
		assertThat(tinh("Quay vòng số", "0.01", "0", "10000000000", null, null, null).luong())
			.isEqualByComparingTo("9999999999.99");
	}

	// covers: AC-7: đúng bằng biên thì được duyệt
	@Test
	void giaTriDungBienVanHopLe() {
		assertThat(tinh("Chấp nhận số đọc", "100", "100", null, null, null, null).luong()).isEqualByComparingTo("0");
		assertThat(tinh("Thay đồng hồ", "100", "30", null, "100", "30", null).luong()).isEqualByComparingTo("0");
		assertThat(tinh("Quay vòng số", "100", "40", "100.01", null, null, null).luong()).isEqualByComparingTo("40.01");
	}

	private static LuongNgoaiLe.KetQua tinh(String loai, String t, String v, String quayVong, String cuoiCu,
			String dauMoi, String luong) {
		return LuongNgoaiLe.tinh(loai, so(t), so(v),
				new LuongNgoaiLe.DauVao(so(quayVong), so(cuoiCu), so(dauMoi), so(luong)));
	}

	private static BigDecimal so(String value) {
		return (value != null) ? new BigDecimal(value) : null;
	}

}
