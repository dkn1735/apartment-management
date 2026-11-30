package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.chiso.dto.GhiChiSoRequest;
import vn.edu.hust.chungcu.chiso.dto.SuaChiSoRequest;

/**
 * Chuẩn hóa và kiểm body ghi, sửa chỉ số (spec 0018, AC-4, AC-7). Mỗi trường một lỗi, xếp
 * theo thứ tự body.
 */
final class NhapLieuChiSo {

	private static final Pattern KY = Pattern.compile("^[0-9]{4}-(0[1-9]|1[0-2])$");

	private static final Pattern MA_BAN_GHI = Pattern.compile("^BG[0-9]{8}$");

	private static final int DAI_TOI_DA = 500;

	/** {@code maDongHo} đã viết hoa nhưng chưa kiểm mẫu: sai mẫu ra 404 ở bước tìm. */
	record Ghi(String maDongHo, String kyGhiChiSo, BigDecimal chiSoHienTai, String ghiChu, boolean xacNhanBatThuong,
			String maTepAnh) {
	}

	record Sua(BigDecimal chiSoHienTai, String ghiChu, String lyDo, boolean xacNhanBatThuong, String maTepAnh) {
	}

	private NhapLieuChiSo() {
	}

	/** Mã bản ghi đã chuẩn hóa; sai mẫu thì {@code null}. */
	static String maBanGhi(String raw) {
		String ma = NhapLieuDongHo.maTrenDuongDan(raw);
		return MA_BAN_GHI.matcher(ma).matches() ? ma : null;
	}

	static Sua sua(SuaChiSoRequest request) {
		DocTruong doc = new DocTruong();
		BigDecimal chiSo = doc.chiSo(request.chiSoHienTai(), "chiSoHienTai");
		String ghiChu = ghiChu(doc, request.ghiChu(), request.xacNhanBatThuong());
		String lyDo = doc.chuoiBatBuoc(request.lyDo(), "lyDo", DAI_TOI_DA, "Vui lòng nhập lý do sửa");
		boolean xacNhan = co(doc, request.xacNhanBatThuong());
		String maTepAnh = doc.maTepAnh(request.maTepAnh());
		doc.kiemTra();
		return new Sua(chiSo, ghiChu, lyDo, xacNhan, maTepAnh);
	}

	static Ghi ghi(GhiChiSoRequest request) {
		DocTruong doc = new DocTruong();
		String maDongHo = doc.chuoiBatBuoc(request.maDongHo(), "maDongHo", Integer.MAX_VALUE, "Vui lòng chọn đồng hồ");
		String ky = ky(doc, request.kyGhiChiSo());
		BigDecimal chiSo = doc.chiSo(request.chiSoHienTai(), "chiSoHienTai");
		String ghiChu = ghiChu(doc, request.ghiChu(), request.xacNhanBatThuong());
		boolean xacNhan = co(doc, request.xacNhanBatThuong());
		String maTepAnh = doc.maTepAnh(request.maTepAnh());
		doc.kiemTra();
		return new Ghi(maDongHo.toUpperCase(Locale.ROOT), ky, chiSo, ghiChu, xacNhan, maTepAnh);
	}

	static String ky(DocTruong doc, JsonNode raw) {
		if (!DocTruong.vang(raw) && !raw.isString()) {
			doc.loi("kyGhiChiSo", "Giá trị không hợp lệ");
			return null;
		}
		String ky = DocTruong.vang(raw) ? "" : DocTruong.nfc(raw.stringValue());
		if (!KY.matcher(ky).matches()) {
			doc.loi("kyGhiChiSo", "Kỳ ghi không hợp lệ");
			return null;
		}
		return ky;
	}

	/** Bắt buộc khi người gửi xác nhận bất thường. */
	private static String ghiChu(DocTruong doc, JsonNode raw, JsonNode xacNhanRaw) {
		boolean batBuoc = !DocTruong.vang(xacNhanRaw) && xacNhanRaw.isBoolean() && xacNhanRaw.booleanValue();
		return batBuoc ? doc.chuoiBatBuoc(raw, "ghiChu", DAI_TOI_DA, "Vui lòng ghi chú lý do bất thường")
				: doc.chuoi(raw, "ghiChu", DAI_TOI_DA);
	}

	/** Vắng là {@code false}. */
	private static boolean co(DocTruong doc, JsonNode raw) {
		if (DocTruong.vang(raw)) {
			return false;
		}
		if (!raw.isBoolean()) {
			doc.loi("xacNhanBatThuong", "Giá trị không hợp lệ");
			return false;
		}
		return raw.booleanValue();
	}

}
