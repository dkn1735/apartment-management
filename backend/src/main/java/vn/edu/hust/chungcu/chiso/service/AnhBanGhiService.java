package vn.edu.hust.chungcu.chiso.service;

import java.io.InputStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoDong;
import vn.edu.hust.chungcu.chiso.repository.BanGhiChiSoQuery;
import vn.edu.hust.chungcu.chiso.repository.DongHoDong;
import vn.edu.hust.chungcu.chiso.repository.DongHoQuery;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.NoiDungTep;
import vn.edu.hust.chungcu.common.tep.TepDaTaiLen;
import vn.edu.hust.chungcu.common.tep.TepService;

/** Tải lên và xem ảnh minh chứng chỉ số (spec 0021, AC-2, AC-8). */
@Service
public class AnhBanGhiService {

	/** Ảnh đang gắn của một bản ghi, đã mở để trả. */
	public record AnhBanGhi(String maBanGhi, NoiDungTep tep) {
	}

	private record Anh(String maBanGhi, String maTep) {
	}

	private final TepService tep;

	private final BanGhiChiSoQuery banGhi;

	private final DongHoQuery dongHoQuery;

	private final TraNoiLap traNoiLap;

	private final NguoiGhiChiSo nguoiGhi;

	private final TransactionTemplate chiDoc;

	AnhBanGhiService(TepService tep, BanGhiChiSoQuery banGhi, DongHoQuery dongHoQuery, TraNoiLap traNoiLap,
			NguoiGhiChiSo nguoiGhi, PlatformTransactionManager transactionManager) {
		this.tep = tep;
		this.banGhi = banGhi;
		this.dongHoQuery = dongHoQuery;
		this.traNoiLap = traNoiLap;
		this.nguoiGhi = nguoiGhi;
		this.chiDoc = new TransactionTemplate(transactionManager);
		this.chiDoc.setReadOnly(true);
	}

	public TepDaTaiLen taiLen(PhamViTruyCap phamVi, String tenGoc, InputStream noiDung) {
		return this.tep.taiLen(MucDichTep.ANH_CHI_SO, tenGoc, noiDung, phamVi.maNguoiDung());
	}

	/**
	 * Sai mã, ngoài phạm vi tòa và không có ảnh cùng trả 404, để không lộ bản ghi ngoài
	 * phạm vi. Nội dung được mở sau khi transaction đọc đã kết thúc.
	 */
	public AnhBanGhi xem(PhamViTruyCap phamVi, String readingId) {
		Anh anh = this.chiDoc.execute(status -> anhTrongPhamVi(phamVi, readingId));
		return new AnhBanGhi(anh.maBanGhi(), this.tep.moNoiDung(anh.maTep()));
	}

	private Anh anhTrongPhamVi(PhamViTruyCap phamVi, String readingId) {
		String ma = NhapLieuChiSo.maBanGhi(readingId);
		if (ma == null) {
			throw DongHoLoi.khongThay();
		}
		BanGhiChiSoDong dong = this.banGhi.theoMa(ma).orElseThrow(DongHoLoi::khongThay);
		DongHoDong dongHo = this.dongHoQuery.cua(dong.maDongHo(), this.nguoiGhi.kyHienTai())
			.orElseThrow(DongHoLoi::khongThay);
		this.traNoiLap.trongPhamVi(phamVi, dongHo.maCanHo(), dongHo.maKhuVuc());
		if (dong.maTepAnh() == null) {
			throw DongHoLoi.khongThay();
		}
		return new Anh(ma, dong.maTepAnh());
	}

}
