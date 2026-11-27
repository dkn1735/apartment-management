package vn.edu.hust.chungcu.chiso.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.chungcu.chiso.dto.LapDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.NgungDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.SuaDongHoRequest;
import vn.edu.hust.chungcu.chiso.dto.ThayDongHoRequest;

/**
 * Chuẩn hóa và kiểm body các API ghi đồng hồ (spec 0017, AC-8, AC-10 đến AC-12). Lỗi xếp
 * theo thứ tự trường của body; sai thì ném 400.
 */
final class NhapLieuDongHo {

	private static final Pattern MA_DONG_HO = Pattern.compile("^DH[0-9]{8}$");

	private NhapLieuDongHo() {
	}

	/** Đúng một trong {@code maCanHo}, {@code maKhuVuc} khác null. */
	record Lap(String maCanHo, String maKhuVuc, String loaiDongHo, String viTriLapDat, String soSeri,
			BigDecimal chiSoBanDau, LocalDate ngayLapDat) {
	}

	record Sua(String viTriLapDat, String soSeri, BigDecimal chiSoBanDau, LocalDate ngayLapDat) {
	}

	/** {@code chiSoCuoi} là {@code null} khi và chỉ khi {@code khongDocDuoc}. */
	record Ngung(LocalDate ngayNgung, BigDecimal chiSoCuoi, boolean khongDocDuoc, String lyDo) {
	}

	/** {@code viTriLapDat} là {@code null} khi kế thừa của đồng hồ cũ. */
	record Thay(Ngung ngung, BigDecimal chiSoBanDau, String soSeri, String viTriLapDat) {
	}

	static String maTrenDuongDan(String raw) {
		return (raw != null) ? DocTruong.nfc(raw).toUpperCase(Locale.ROOT) : "";
	}

	/** Mã đồng hồ đã chuẩn hóa; sai mẫu thì {@code null}. */
	static String maDongHo(String raw) {
		String ma = maTrenDuongDan(raw);
		return MA_DONG_HO.matcher(ma).matches() ? ma : null;
	}

	static Lap lap(LapDongHoRequest request, LocalDate homNay) {
		DocTruong doc = new DocTruong();
		String maCanHo = maNoiLap(request.maCanHo());
		String maKhuVuc = maNoiLap(request.maKhuVuc());
		if ((maCanHo == null) == (maKhuVuc == null)) {
			doc.loi("maCanHo", "Vui lòng chọn đúng một nơi lắp");
		}
		JsonNode loaiRaw = request.loaiDongHo();
		String loai = (loaiRaw != null && loaiRaw.isString()) ? DocTruong.nfc(loaiRaw.stringValue()) : null;
		if (loai == null || !GiaTriDongHo.LOAI.contains(loai)) {
			doc.loi("loaiDongHo", "Loại đồng hồ không hợp lệ");
		}
		String viTri = doc.chuoiBatBuoc(request.viTriLapDat(), "viTriLapDat", 150, "Vui lòng nhập vị trí lắp đặt");
		String soSeri = doc.soSeri(request.soSeri());
		BigDecimal chiSo = doc.chiSo(request.chiSoBanDau(), "chiSoBanDau");
		LocalDate ngay = doc.ngay(request.ngayLapDat(), "ngayLapDat", homNay, homNay);
		doc.kiemTra();
		return new Lap(maCanHo, maKhuVuc, loai, viTri, soSeri, chiSo, ngay);
	}

	static Sua sua(SuaDongHoRequest request, LocalDate homNay) {
		DocTruong doc = new DocTruong();
		String viTri = doc.chuoiBatBuoc(request.viTriLapDat(), "viTriLapDat", 150, "Vui lòng nhập vị trí lắp đặt");
		String soSeri = doc.soSeri(request.soSeri());
		BigDecimal chiSo = doc.chiSo(request.chiSoBanDau(), "chiSoBanDau");
		LocalDate ngay = doc.ngay(request.ngayLapDat(), "ngayLapDat", homNay, null);
		doc.kiemTra();
		return new Sua(viTri, soSeri, chiSo, ngay);
	}

	static Ngung ngung(NgungDongHoRequest request, LocalDate homNay) {
		DocTruong doc = new DocTruong();
		Ngung ngung = phanNgung(doc, "ngayNgung", request.ngayNgung(), request.chiSoCuoi(), request.khongDocDuoc(),
				homNay, request.lyDo());
		doc.kiemTra();
		return ngung;
	}

	static Thay thay(ThayDongHoRequest request, LocalDate homNay) {
		DocTruong doc = new DocTruong();
		Ngung ngung = phanNgung(doc, "ngayThay", request.ngayThay(), request.chiSoCuoi(), request.khongDocDuoc(),
				homNay, request.lyDo());
		BigDecimal chiSo = doc.chiSo(request.chiSoBanDau(), "chiSoBanDau");
		String soSeri = doc.soSeri(request.soSeri());
		String viTri = doc.chuoi(request.viTriLapDat(), "viTriLapDat", 150);
		doc.kiemTra();
		return new Thay(ngung, chiSo, soSeri, viTri);
	}

	/** Bốn trường chung của ngừng và thay, theo thứ tự body. */
	private static Ngung phanNgung(DocTruong doc, String truongNgay, JsonNode ngayRaw, JsonNode chiSoRaw,
			JsonNode khongDocRaw, LocalDate homNay, JsonNode lyDoRaw) {
		LocalDate ngay = doc.ngay(ngayRaw, truongNgay, homNay, homNay);
		boolean coCo = !DocTruong.vang(khongDocRaw);
		boolean khongDoc = coCo && khongDocRaw.isBoolean() && khongDocRaw.booleanValue();
		BigDecimal chiSo = null;
		if (!khongDoc) {
			chiSo = doc.chiSo(chiSoRaw, "chiSoCuoi");
		}
		else if (!DocTruong.vang(chiSoRaw)) {
			doc.loi("chiSoCuoi", "Không nhập chỉ số cuối khi đồng hồ không đọc được");
		}
		if (coCo && !khongDocRaw.isBoolean()) {
			doc.loi("khongDocDuoc", "Giá trị không hợp lệ");
		}
		String lyDo = doc.chuoiBatBuoc(lyDoRaw, "lyDo", 500, "Vui lòng nhập lý do");
		return new Ngung(ngay, chiSo, khongDoc, lyDo);
	}

	/**
	 * Mã viết hoa; rỗng coi như vắng. Giá trị không phải chuỗi vẫn tính là đã gửi và ra
	 * 404 ở bước tra cứu.
	 */
	private static String maNoiLap(JsonNode raw) {
		if (DocTruong.vang(raw)) {
			return null;
		}
		if (!raw.isString()) {
			return "";
		}
		String ma = DocTruong.nfc(raw.stringValue()).toUpperCase(Locale.ROOT);
		return ma.isEmpty() ? null : ma;
	}

}
