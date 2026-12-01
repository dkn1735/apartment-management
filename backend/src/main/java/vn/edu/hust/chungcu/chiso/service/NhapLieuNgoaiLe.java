package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.chiso.dto.BaoSuCoRequest;
import vn.edu.hust.chungcu.chiso.dto.XacMinhNgoaiLeRequest;

/**
 * Chuẩn hóa và kiểm body báo sự cố, xác minh (spec 0019, AC-3, AC-6). Mỗi trường một lỗi,
 * xếp theo thứ tự body.
 */
final class NhapLieuNgoaiLe {

	private static final int DAI_TOI_DA = 500;

	private static final BigDecimal QUAY_VONG_TOI_DA = new BigDecimal("10000000000");

	private static final BigDecimal LUONG_TOI_DA = new BigDecimal("9999999999.99");

	private static final String CAU_QUAY_VONG = "Giá trị quay vòng phải lớn hơn 0, tối đa 10000000000 "
			+ "và tối đa 2 chữ số thập phân";

	private static final String CAU_LUONG = "Lượng tiêu thụ phải từ 0 đến 9999999999,99 và tối đa 2 chữ số thập phân";

	/** {@code maDongHo} đã viết hoa; {@code chiSoHienTai} chỉ có khi đứt niêm phong. */
	record BaoSuCo(String maDongHo, String kyGhiChiSo, String loaiSuCo, String ghiChu, BigDecimal chiSoHienTai,
			String maTepAnh) {
	}

	/** {@code loaiNgoaiLe} là {@code null} khi từ chối. */
	record XacMinh(boolean duyet, String loaiNgoaiLe, LuongNgoaiLe.DauVao dauVao, String ghiChu) {
	}

	private NhapLieuNgoaiLe() {
	}

	static BaoSuCo baoSuCo(BaoSuCoRequest request) {
		DocTruong doc = new DocTruong();
		String maDongHo = doc.chuoiBatBuoc(request.maDongHo(), "maDongHo", Integer.MAX_VALUE, "Vui lòng chọn đồng hồ");
		String ky = NhapLieuChiSo.ky(doc, request.kyGhiChiSo());
		String loai = chon(doc, request.loaiSuCo(), "loaiSuCo", GiaTriNgoaiLe.LOAI_SU_CO, "Vui lòng chọn loại sự cố",
				"Loại sự cố không hợp lệ");
		String ghiChu = doc.chuoiBatBuoc(request.ghiChu(), "ghiChu", DAI_TOI_DA, "Vui lòng mô tả sự cố");
		BigDecimal chiSo = chiSoSuCo(doc, request.chiSoHienTai(), loai);
		String maTepAnh = doc.maTepAnh(request.maTepAnh());
		doc.kiemTra();
		return new BaoSuCo(maDongHo.toUpperCase(Locale.ROOT), ky, loai, ghiChu, chiSo, maTepAnh);
	}

	static XacMinh xacMinh(XacMinhNgoaiLeRequest request) {
		DocTruong doc = new DocTruong();
		String ketQua = chon(doc, request.ketQua(), "ketQua", List.of(GiaTriNgoaiLe.DUYET, GiaTriNgoaiLe.TU_CHOI),
				"Vui lòng chọn kết quả xác minh", "Vui lòng chọn kết quả xác minh");
		String loai = loaiNgoaiLe(doc, request.loaiNgoaiLe(), ketQua);
		// Chưa biết kết quả hoặc loại thì không biết trường số nào được dùng
		boolean biet = GiaTriNgoaiLe.TU_CHOI.equals(ketQua) || (ketQua != null && loai != null);
		String dung = GiaTriNgoaiLe.DUYET.equals(ketQua) ? loai : null;
		BigDecimal quayVong = so(doc, request.giaTriQuayVong(), "giaTriQuayVong", biet,
				GiaTriNgoaiLe.QUAY_VONG.equals(dung));
		BigDecimal cuoiCu = so(doc, request.chiSoCuoiCu(), "chiSoCuoiCu", biet,
				GiaTriNgoaiLe.THAY_DONG_HO.equals(dung));
		BigDecimal dauMoi = so(doc, request.chiSoDauMoi(), "chiSoDauMoi", biet,
				GiaTriNgoaiLe.THAY_DONG_HO.equals(dung));
		BigDecimal luong = so(doc, request.luongTieuThu(), "luongTieuThu", biet, GiaTriNgoaiLe.DIEU_CHINH.equals(dung));
		String ghiChu = doc.chuoiBatBuoc(request.ghiChuXacMinh(), "ghiChuXacMinh", DAI_TOI_DA,
				"Vui lòng nhập ghi chú xác minh");
		doc.kiemTra();
		return new XacMinh(GiaTriNgoaiLe.DUYET.equals(ketQua), dung,
				new LuongNgoaiLe.DauVao(quayVong, cuoiCu, dauMoi, luong), ghiChu);
	}

	/** Trả giá trị thuộc danh sách; sai hoặc vắng thì ghi lỗi và trả {@code null}. */
	private static String chon(DocTruong doc, JsonNode raw, String truong, List<String> hopLe, String cauThieu,
			String cauSai) {
		if (!DocTruong.vang(raw) && !raw.isString()) {
			doc.loi(truong, "Giá trị không hợp lệ");
			return null;
		}
		String value = DocTruong.vang(raw) ? "" : DocTruong.nfc(raw.stringValue());
		if (!hopLe.contains(value)) {
			doc.loi(truong, value.isEmpty() ? cauThieu : cauSai);
			return null;
		}
		return value;
	}

	/** Loại sự cố sai thì chỉ kiểm miền giá trị, không kiểm có hay không. */
	private static BigDecimal chiSoSuCo(DocTruong doc, JsonNode raw, String loai) {
		if (GiaTriNgoaiLe.DUT_NIEM_PHONG.equals(loai)) {
			return doc.chiSo(raw, "chiSoHienTai");
		}
		if (DocTruong.vang(raw)) {
			return null;
		}
		if (loai != null) {
			doc.loi("chiSoHienTai", "Chỉ nhập chỉ số khi đồng hồ đứt niêm phong");
			return null;
		}
		return doc.chiSo(raw, "chiSoHienTai");
	}

	private static String loaiNgoaiLe(DocTruong doc, JsonNode raw, String ketQua) {
		boolean vang = DocTruong.vang(raw) || (raw.isString() && raw.stringValue().isBlank());
		if (GiaTriNgoaiLe.TU_CHOI.equals(ketQua)) {
			if (!vang) {
				doc.loi("loaiNgoaiLe", "Chỉ chọn loại ngoại lệ khi duyệt");
			}
			return null;
		}
		if (vang && ketQua == null) {
			return null;
		}
		return chon(doc, raw, "loaiNgoaiLe", GiaTriNgoaiLe.LOAI_NGOAI_LE, "Vui lòng chọn loại ngoại lệ",
				"Loại ngoại lệ không hợp lệ");
	}

	/**
	 * @param biet đã biết trường này có được dùng hay không
	 * @param can trường được kết quả đã chọn dùng
	 */
	private static BigDecimal so(DocTruong doc, JsonNode raw, String truong, boolean biet, boolean can) {
		if (DocTruong.vang(raw)) {
			if (can) {
				doc.loi(truong, "Vui lòng nhập giá trị");
			}
			return null;
		}
		if (biet && !can) {
			doc.loi(truong, "Trường này không dùng cho kết quả đã chọn");
			return null;
		}
		return switch (truong) {
			case "giaTriQuayVong" -> doc.soThapPhan(raw, truong, QUAY_VONG_TOI_DA, false, CAU_QUAY_VONG);
			case "luongTieuThu" -> doc.soThapPhan(raw, truong, LUONG_TOI_DA, true, CAU_LUONG);
			default -> doc.chiSo(raw, truong);
		};
	}

}
