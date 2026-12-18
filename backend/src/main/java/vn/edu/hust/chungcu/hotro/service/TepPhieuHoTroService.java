package vn.edu.hust.chungcu.hotro.service;

import java.io.InputStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.chungcu.auth.dto.PhamViTruyCap;
import vn.edu.hust.chungcu.common.tep.MucDichTep;
import vn.edu.hust.chungcu.common.tep.NoiDungTep;
import vn.edu.hust.chungcu.common.tep.TepDaTaiLen;
import vn.edu.hust.chungcu.common.tep.TepService;
import vn.edu.hust.chungcu.hotro.repository.TepPhieuHoTroQuery;

/**
 * Tải lên, bỏ và xem tệp đính kèm phiếu (spec 0039, AC-5, AC-6a, AC-11). Kho tệp không
 * biết gì về phiếu; việc kiểm phạm vi nằm ở đây.
 */
@Service
public class TepPhieuHoTroService {

	/** Nội dung đã mở cùng mã {@code TEP} để dựng tên tải về. */
	public record TepXem(String maTep, NoiDungTep noiDung) {
	}

	private final TepService tep;

	private final TepPhieuHoTroQuery query;

	private final TransactionTemplate chiDoc;

	TepPhieuHoTroService(TepService tep, TepPhieuHoTroQuery query, PlatformTransactionManager transactionManager) {
		this.tep = tep;
		this.query = query;
		this.chiDoc = new TransactionTemplate(transactionManager);
		this.chiDoc.setReadOnly(true);
	}

	/** Gọi một lần, trước khi đọc body của request tải lên. */
	public void kiemConChoTai(PhamViTruyCap phamVi) {
		this.tep.kiemConChoTai(MucDichTep.MINH_CHUNG_SU_CO, phamVi.maNguoiDung());
	}

	public TepDaTaiLen taiLen(PhamViTruyCap phamVi, String tenGoc, InputStream noiDung) {
		return this.tep.taiLen(MucDichTep.MINH_CHUNG_SU_CO, tenGoc, noiDung, phamVi.maNguoiDung());
	}

	/** Mọi ca khớp dạng mã đều thành công, kể cả khi không xóa gì; sai dạng thì 404. */
	public void boTepChuaGan(PhamViTruyCap phamVi, String maTepTho) {
		String ma = NhapLieuPhieuHoTro.maTepChuaGan(maTepTho);
		if (ma == null) {
			throw PhieuHoTroLoi.khongThay();
		}
		this.tep.xoaChuaGanCuaToi(ma, MucDichTep.MINH_CHUNG_SU_CO, phamVi.maNguoiDung());
	}

	/**
	 * Phiếu ngoài phạm vi, tệp không thuộc phiếu và mã sai dạng cùng trả 404. Nội dung
	 * được mở sau khi transaction đọc đã kết thúc.
	 */
	public TepXem xem(PhamViTruyCap phamVi, String maTicketTho, String maTepTho) {
		String maTicket = NhapLieuPhieuHoTro.maTicket(maTicketTho);
		String maTep = NhapLieuPhieuHoTro.maTepDinhKemTrenDuong(maTepTho);
		if (maTicket == null || maTep == null) {
			throw PhieuHoTroLoi.khongThay();
		}
		String maTepLuuTru = this.chiDoc
			.execute(status -> this.query.maTepLuuTru(maTicket, maTep, TraCuuPhieuHoTroService.phamViPhieu(phamVi))
				.orElseThrow(PhieuHoTroLoi::khongThay));
		return new TepXem(maTep, this.tep.moNoiDung(maTepLuuTru));
	}

}
