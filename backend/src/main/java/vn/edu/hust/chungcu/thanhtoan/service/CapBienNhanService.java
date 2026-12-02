package vn.edu.hust.chungcu.thanhtoan.service;

import java.text.Normalizer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import vn.edu.hust.chungcu.auth.dto.ThongTinCuDan;
import vn.edu.hust.chungcu.auth.service.CuTruDinhDanhService;
import vn.edu.hust.chungcu.thanhtoan.dto.NoiDungBienNhan;
import vn.edu.hust.chungcu.thanhtoan.repository.BienNhanGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichGhi;
import vn.edu.hust.chungcu.thanhtoan.repository.GiaoDichQuery;
import vn.edu.hust.chungcu.thongbaophi.dto.CongNo;

/**
 * Cấp biên nhận trong transaction xác nhận, cho mọi phương thức (spec 0028, AC-12). Lỗi ở
 * đây làm rollback cả xác nhận; họ tên không tìm thấy thì ghi {@code null}.
 * {@code UNIQUE (ma_giao_dich)} chặn cấp hai lần.
 */
@Component
class CapBienNhanService {

	private final BienNhanGhi bienNhan;

	private final GiaoDichQuery query;

	private final CuTruDinhDanhService dinhDanh;

	private final MaHoaBienNhan maHoa;

	private final ApplicationEventPublisher suKien;

	CapBienNhanService(BienNhanGhi bienNhan, GiaoDichQuery query, CuTruDinhDanhService dinhDanh, MaHoaBienNhan maHoa,
			ApplicationEventPublisher suKien) {
		this.bienNhan = bienNhan;
		this.query = query;
		this.dinhDanh = dinhDanh;
		this.maHoa = maHoa;
		this.suKien = suKien;
	}

	/**
	 * @param gd giao dịch vừa thành {@code 'Thành công'}
	 * @param truoc ảnh chụp công nợ dưới khóa (kỳ, căn)
	 * @param sau ảnh chụp do {@code ghiDaThu} trả
	 * @return mã biên nhận
	 */
	String cap(GiaoDichGhi.DongGiaoDich gd, CongNo truoc, CongNo sau, String maKeToan, Instant bayGio) {
		Instant ngayCap = bayGio.truncatedTo(ChronoUnit.SECONDS);
		String ma = this.bienNhan.maMoi();
		String maToaNha = this.query.mot(gd.maGiaoDich()).map(GiaoDichQuery.Dong::maToaNha).orElse(null);
		ThongTinCuDan nguoiNop = this.dinhDanh.chiTietCuDanTheoMa(List.of(gd.maCuDan())).get(gd.maCuDan());
		String hoTenKeToan = this.dinhDanh.hoTenKeToanTheoMa(List.of(maKeToan)).get(maKeToan);
		NoiDungBienNhan noiDung = new NoiDungBienNhan(ma, gd.maGiaoDich(), gd.maThongBaoPhi(), truoc.kyTinhPhi(),
				truoc.maCanHo(), maToaNha, gd.maCuDan(), nfc((nguoiNop == null) ? null : nguoiNop.hoTen()),
				nfc(gd.phuongThuc()), gd.thamChieu(), gd.soTien().longValueExact(), sau.soTienDaThu().longValueExact(),
				sau.duNoConLai().longValueExact(), maKeToan, nfc(hoTenKeToan), ngayCap.toString());
		String chuoi = this.maHoa.chuoi(noiDung);
		this.bienNhan
			.chen(new BienNhanGhi.DongBienNhan(ma, gd.maGiaoDich(), ngayCap, gd.soTien(), chuoi, this.maHoa.ky(chuoi)));
		this.suKien.publishEvent(new BienNhanDaCap(gd.maGiaoDich()));
		return ma;
	}

	private static String nfc(String s) {
		return (s == null) ? null : Normalizer.normalize(s, Normalizer.Form.NFC);
	}

}
