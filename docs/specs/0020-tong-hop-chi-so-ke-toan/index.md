# 0020. Tổng hợp chỉ số cho kế toán: tính lúc đọc theo căn và loại, mỗi dòng gồm các đoạn của từng đồng hồ, đoạn ngừng không lưu, khóa sau tính phí để UC04 giữ

**Date**: 2026-11-28
**Status**: Accepted

## Summary

Spec này cho kế toán xem lượng điện, nước của mọi căn hộ trong một kỳ trên trang mới `/chi-so/tong-hop`, để chuyển sang tính phí ở UC04. Mỗi dòng là một căn và một loại đồng hồ. Dòng gồm các đoạn tiêu thụ: bản ghi của kỳ, và đoạn cuối của đồng hồ đã ngừng hoặc đã thay trong kỳ. Chỉ bản ghi `'Đã ghi nhận'` được cộng vào lượng. Mỗi dòng có một tình trạng (đủ số, chưa ghi, chờ xác minh, không ghi được) và các nhãn cảnh báo. Mọi thứ được tính lúc đọc (không lưu bảng mới, không có migration). UC04 dùng cùng phép tính qua một service công khai của `chiso`. Việc khóa số liệu đã tính phí do UC04 làm, theo hợp đồng ghi ở đây.

## Requirements

**User stories**:
- Là kế toán, tôi muốn thấy lượng điện, nước hợp lệ của từng căn trong một kỳ và một tòa, để lập phí đúng số đã được ghi nhận.
- Là kế toán, tôi muốn biết ngay căn nào còn thiếu số, đang chờ BQL xác minh hoặc có số có thể bị tính lại, để không phát hành phí trên số chưa chốt.
- Là kế toán, tôi muốn xem từng đoạn tiêu thụ của một căn (đồng hồ thay giữa tháng, đoạn cuối lúc tháo, bản ghi bị sửa hay bị từ chối), để trả lời khi cư dân thắc mắc.

**Thuật ngữ** (dùng lại `homNay`, `kyHienTai`, `chiSoGanNhat` của 0017; `chiSoKyTruoc` của 0018; loại ngoại lệ, kết quả xác minh, loại sự cố, dây chuyền của 0019):
- *Kỳ M*: chuỗi `YYYY-MM`. `dauKy` là ngày 1, `cuoiKy` là ngày cuối của tháng M.
- *Đồng hồ của kỳ M*: đồng hồ có `ma_can_ho` khác `null` (bỏ khu vực dùng chung), `ngay_lap_dat <= cuoiKy`, và `ngay_ngung` là `null` hoặc `ngay_ngung >= dauKy`. Gồm cả đồng hồ đã ngừng.
- *Ngừng trong kỳ*: `ngay_ngung` nằm trong `[dauKy, cuoiKy]`. *Còn chạy tới cuối kỳ*: `ngay_ngung` là `null` hoặc `ngay_ngung > cuoiKy`.
- *Bản ghi kỳ M* của một đồng hồ: dòng `bang_ghi_chi_so` có `(ma_dong_ho, ky_ghi_chi_so = M)`, tối đa một dòng.
- *`R(M)`* của một đồng hồ: kỳ lớn nhất trong các bản ghi `'Đã ghi nhận'` có `chi_so_hien_tai` khác `null` và kỳ nhỏ hơn M; `null` khi không có. *`R`*: cùng định nghĩa nhưng không giới hạn kỳ (nguồn của `chiSoGanNhat`). Cả hai lấy bằng `SqlBanGhi.ghiNhanGanNhat`, chỉ khác điều kiện truyền vào (`" AND b.ky_ghi_chi_so < :ky"` hoặc rỗng). `V23` đã buộc `'Đã ghi nhận'` có số, nên điều kiện `chi_so_hien_tai` chỉ để hai bản không lệch nhau.
- *Tình trạng đoạn*: `'Hợp lệ'`, `'Chưa ghi'`, `'Chờ xác minh'`, `'Không ghi được'`, `'Không đọc được'`.
- *Tình trạng dòng*: `'Chưa ghi'`, `'Chờ xác minh'`, `'Không ghi được'`, `'Đủ số'`, theo mức ưu tiên giảm dần như thứ tự vừa viết.
- *Tạm tính*: kỳ M bằng `kyHienTai` (kỹ thuật vẫn ghi và sửa được).

**Acceptance criteria**:

*Tập dòng và đoạn*

- **AC-1**: Mỗi dòng là một cặp `(maCanHo, loaiDongHo)` có ít nhất một đồng hồ của kỳ M, chỉ trong các tòa được chọn (AC-7). Căn không có đồng hồ loại đó trong kỳ thì không có dòng loại đó. Đồng hồ khu vực dùng chung không bao giờ xuất hiện. Trạng thái sử dụng của căn không ảnh hưởng.
- **AC-2**: Với mỗi đồng hồ của kỳ M, các đoạn của nó theo thứ tự `BAN_GHI` rồi `DOAN_NGUNG`:
  - Đoạn `BAN_GHI` có khi đồng hồ có bản ghi kỳ M, hoặc khi đồng hồ còn chạy tới cuối kỳ (khi đó thiếu bản ghi là `'Chưa ghi'`). Đồng hồ ngừng trong kỳ mà không có bản ghi kỳ M thì không có đoạn `BAN_GHI`.
    - `'Đã ghi nhận'`: `'Hợp lệ'`, `maBanGhi`, `chiSoDau = chi_so_ky_truoc`, `chiSoCuoi = chi_so_hien_tai`, `luongTieuThu = luong_tieu_thu`.
    - `'Chờ xác minh ngoại lệ'`: `'Chờ xác minh'`, `maBanGhi`, `chiSoDau`, `chiSoCuoi` (có thể `null` với dòng seed cũ), `luongTieuThu = null`.
    - `'Chưa ghi nhận/Đồng hồ lỗi'`: `'Không ghi được'`, `maBanGhi`, `chiSoDau`, `chiSoCuoi` (số bị từ chối, hoặc `null`), `luongTieuThu = null`.
    - Không có bản ghi: `'Chưa ghi'`, `maBanGhi`, `chiSoDau`, `chiSoCuoi`, `luongTieuThu` đều `null`.
  - Đoạn `DOAN_NGUNG` có khi đồng hồ ngừng trong kỳ, kèm `ngayNgung`, `maBanGhi = null`, `chiSoDau = chiSoGanNhat` (tính lúc đọc, như 0017), `chiSoCuoi = chi_so_cuoi`:
    - `chi_so_cuoi` là `null`: `'Không đọc được'`, `luongTieuThu = null`.
    - Không thế, nếu đồng hồ có bản ghi `'Chờ xác minh ngoại lệ'` có kỳ lớn hơn `R` (mọi bản ghi chờ khi `R` là `null`): `'Chờ xác minh'`, `luongTieuThu = null`, `kyChoTinhLai` là kỳ nhỏ nhất của các bản ghi chờ đó. Khi bản ghi chờ đó chính là bản ghi kỳ M, dòng có cả đoạn `BAN_GHI` lẫn đoạn `DOAN_NGUNG` cùng `'Chờ xác minh'`; đây là có chủ ý, vì duyệt bản ghi đó đổi cả hai đoạn.
    - Còn lại: `'Hợp lệ'`, `luongTieuThu = chi_so_cuoi - chiSoGanNhat` (luôn `>= 0` nhờ luật ngừng của 0017 và AC-7 của 0019).
  - Mọi đoạn có `maDongHo`, `soSeri?`, `nguon`. Các đoạn của dòng xếp theo `ngay_lap_dat` của đồng hồ, rồi `ma_dong_ho`, rồi `nguon`.
- **AC-3**: Nhãn trên đoạn `BAN_GHI` có bản ghi, lấy từ cột của bản ghi: `tangBatThuong`; `loaiNgoaiLe?`; `daSua` (`ma_nguoi_sua` khác `null`); `biTuChoi` (`ket_qua_xac_minh = 'Từ chối'`) kèm `ghiChuXacMinh?` khi bị từ chối; `loaiSuCo?`. Đoạn `'Hợp lệ'` có `kyChoTinhLai` khi đồng hồ có bản ghi `'Chờ xác minh ngoại lệ'` có kỳ K với `R(M) < K < M` (mọi `K < M` khi `R(M)` là `null`), lấy K nhỏ nhất. Đây đúng là trường hợp đoạn nằm trong dây chuyền của K ở 0019, nên duyệt K sẽ đổi lượng của nó. Đoạn không thuộc trường hợp này có `kyChoTinhLai = null`, trừ đoạn ngừng chờ ở AC-2.
- **AC-4**: Mỗi dòng có:
  - `luongTieuThu`: tổng `luongTieuThu` của các đoạn `'Hợp lệ'` (bằng 0 khi không có đoạn nào).
  - `tinhTrang`: tình trạng nặng nhất theo thứ tự ưu tiên của Thuật ngữ. `'Chưa ghi'`, `'Chờ xác minh'` lấy từ đoạn cùng tên. `'Không ghi được'` lấy từ đoạn `'Không ghi được'` hoặc `'Không đọc được'`. Không có đoạn nào như vậy thì là `'Đủ số'`. Ngoại lệ: đoạn `BAN_GHI` `'Không ghi được'` của một đồng hồ có đoạn `DOAN_NGUNG` `'Hợp lệ'` trong cùng kỳ không được tính, vì đoạn ngừng đã bao lượng của kỳ đó. Có chủ ý, không có lối thoát khác:
    - Đoạn `'Không đọc được'` luôn làm dòng `'Không ghi được'`, kể cả khi đồng hồ thay thế ghi bình thường, vì lượng đó mất thật và UC04 phải quyết định.
    - Kỳ ghi nhận ngay sau một kỳ lỗi hay chưa ghi mang lượng dồn của kỳ đó, vẫn là `'Hợp lệ'` và không có nhãn riêng.
  - `coTheTinhLai`: có ít nhất một đoạn `'Hợp lệ'` có `kyChoTinhLai`.
  - `maCanHo`, `maToaNha`, `loaiDongHo`, `doan`.

*API danh sách (API-UC03-06)*

- **AC-5**: `GET /api/v1/meter-readings/batch`, `@ChoPhep(KE_TOAN)`, trả `PageResponse<DongTongHop>`, `message` `"Tổng hợp chỉ số tiêu thụ phục vụ tính phí thành công"`. Tham số:
  - Mọi tham số chuỗi đổi NFC và cắt hai đầu trước khi kiểm; chuỗi rỗng sau đó coi như không gửi.
  - `kyGhiChiSo`: bắt buộc (`"Vui lòng chọn kỳ"`), khớp `^[0-9]{4}-(0[1-9]|1[0-2])$` (`"Kỳ không hợp lệ"`), không lớn hơn `kyHienTai` (`"Kỳ không được sau kỳ hiện tại"`).
  - `maToaNha`: không bắt buộc, viết hoa `Locale.ROOT`; vắng là mọi tòa trong phạm vi. Giá trị không có trong `PhamViTruyCap.maToaNha()` (kể cả sai định dạng) trả 404.
  - `loaiDongHo`: đúng chữ `'Điện'` hoặc `'Nước'`.
  - `tinhTrang`: lặp được, mỗi giá trị đúng chữ một trong bốn tình trạng dòng; giá trị lặp gộp làm một.
  - `coTheTinhLai`: boolean, vắng là không lọc; `true` chỉ giữ dòng có `coTheTinhLai`, `false` chỉ giữ dòng không có.
  - `q`: đổi NFC, cắt hai đầu, tối đa 100 ký tự; giữ dòng có `maCanHo` chứa `q`, không phân biệt hoa thường (so trong bộ nhớ, không qua `LIKE`).
  - `page`, `size` như spec 0001 (mặc định 20, tối đa 100). `sort` có dạng `truong` hoặc `truong,asc|desc`, `truong` là `maCanHo` hoặc `luongTieuThu`, vắng chiều là `asc`; mặc định `maCanHo,asc`. Khóa phụ cố định (luôn tăng dần): sắp theo `maCanHo` thì thêm `loaiDongHo` (`'Điện'` trước); sắp theo `luongTieuThu` thì thêm `maCanHo` rồi `loaiDongHo`. `maCanHo` là khóa chính của `can_ho` nên không trùng giữa các tòa, và so bằng thứ tự chuỗi thường (`chk_can_ho_ma` chỉ cho chữ hoa ASCII, số và một dấu gạch, nên khớp thứ tự của database).
  - Giá trị sai gộp vào một 400 `VALIDATION_FAILED`. 404 `NOT_FOUND` của `maToaNha` kiểm sau 400.
  - Lọc `loaiDongHo`, `tinhTrang`, `coTheTinhLai`, `q` trước khi phân trang; `totalItems` đếm dòng sau lọc.
- **AC-6**: `GET /api/v1/meter-readings/batch/summary`, `@ChoPhep(KE_TOAN)`, tham số `kyGhiChiSo` và `maToaNha` (cùng luật kiểm, cùng thứ tự lỗi như AC-5, trừ một điểm: `kyGhiChiSo` không bắt buộc, vắng thì là kỳ liền trước `kyHienTai`), `message` `"Lấy tóm tắt chỉ số kỳ thành công"`.
  - Trả `TomTatKy { kyGhiChiSo, kyHienTai, tamTinh, theoLoai }`: `kyGhiChiSo` là kỳ đã dùng (kể cả khi lấy mặc định), `kyHienTai` từ `Clock`.
  - `theoLoai` luôn có đúng hai phần tử, `'Điện'` rồi `'Nước'`. Mỗi phần tử `{ loaiDongHo, tongLuongTieuThu, tongLuongDuSo, soDong, soDongTheoTinhTrang: { chuaGhi, choXacMinh, khongGhiDuoc, duSo }, soDongCoTheTinhLai }`.
  - `tongLuongTieuThu` cộng `luongTieuThu` của mọi dòng (gồm phần đã hợp lệ của dòng chưa đủ); `tongLuongDuSo` chỉ cộng dòng `'Đủ số'`. `soDongCoTheTinhLai` đếm mọi dòng có `coTheTinhLai`, ở bất kỳ tình trạng nào.
  - Đếm trên mọi dòng của kỳ và tòa (không theo `tinhTrang`, `coTheTinhLai`, `q`). Mọi lượng là số JSON, tối đa 2 chữ số thập phân, như 0018.
  - Số liệu khớp đúng với tổng các dòng AC-5 trả cho cùng kỳ và tòa khi dữ liệu không đổi giữa hai lần gọi. Danh sách và tóm tắt là hai request, mỗi request một ảnh chụp riêng.

*Service cho UC04 và đọc dữ liệu*

- **AC-7**: Service công khai `TongHopKyService.theoKy(YearMonth ky, Collection<String> maToaNha)` trả `List<DongTongHop>` của mọi dòng của kỳ trong các tòa đó, theo thứ tự mặc định của AC-5, không phân trang, không nhận `PhamViTruyCap`. Hai endpoint đều đi qua hàm này, nên API và UC04 thấy cùng một số liệu. Tập rỗng thì trả danh sách rỗng, không truy vấn. `ky` lớn hơn `kyHienTai` thì ném `IllegalArgumentException` (người gọi phải kiểm trước, như AC-5).
- **AC-8**: Đồng hồ của kỳ, bản ghi kỳ M và số tổng hợp theo đồng hồ (`R(M)`, `R` kèm số của nó, các kỳ chờ của AC-2, AC-3) lấy bằng **một** câu SQL, nên luôn thấy một ảnh chụp dữ liệu dù người gọi đang ở trong transaction nào (một bản ghi chuyển từ chờ sang đã duyệt giữa hai câu không thể làm lệch dòng). Tập mã căn truyền bằng một mảng (`ma_can_ho = ANY(:maCanHo)`), không dựng `IN (...)`. Truyền `String[]` chứ không truyền `List`, vì `JdbcClient` với tham số có tên sẽ bung một `Collection` thành danh sách cách nhau bằng dấu phẩy và làm hỏng `ANY`; test với vài nghìn mã căn để chắc chắn. Ngoài câu đó chỉ có hai lần gọi `canho`: mã căn của tòa qua `CanHoCuTruService.maCanHoThuocBoLoc`, tòa của căn qua `ViTriLapService.toaNhaCuaCanHo`; `chiso` không đọc bảng của `canho`. Số câu SQL không tăng theo số dòng hay số đồng hồ. Không khóa, không ghi, không ghi nhật ký kiểm toán.
- **AC-9**: Thứ tự kiểm cho cả hai endpoint: 403 (sai vai trò, do `@ChoPhep`); 400; 404. `BAN_QUAN_LY`, `BAN_QUAN_TRI`, `KY_THUAT`, `BAO_VE`, `CU_DAN`, `QUAN_TRI_VIEN` gọi đều nhận 403.

*Giao diện*

- **AC-10**: Mục mới trong `muc-chuc-nang.ts`: `href` `/chi-so/tong-hop`, `label` `"Tổng hợp chỉ số"`, `vaiTro: ["KE_TOAN"]`, `sanSang: true`, icon và `moTa` ngắn. Vai trò khác không thấy mục này, mở thẳng URL thì bị chặn như mọi trang. `/chi-so` giữ nguyên (không thêm `KE_TOAN`).
- **AC-11**: Trang `/chi-so/tong-hop`:
  - Bộ lọc kỳ (ô chọn tháng có nhãn, không chọn được sau `kyHienTai` của AC-6), tòa, loại, tình trạng (chọn nhiều), ô tìm mã căn. Bộ lọc, trang và `sort` lưu trên URL. Vắng `kyGhiChiSo` trên URL thì trang gọi tóm tắt không kèm kỳ, rồi dùng `kyGhiChiSo` nó trả về cho danh sách. Trình duyệt không tự tính kỳ từ giờ máy.
  - Khối tóm tắt cho mỗi loại, lấy từ AC-6: `"Đủ số"` với `tongLuongDuSo` và `"Tổng đã ghi nhận"` với `tongLuongTieuThu`, kèm đơn vị (kWh cho điện, m³ cho nước); số dòng theo từng tình trạng; số dòng có thể tính lại. Bấm số đếm một tình trạng thì lọc bảng theo tình trạng đó; bấm số có thể tính lại thì lọc `coTheTinhLai=true`. Kỳ tạm tính thì hiện câu `"Kỳ hiện tại, số liệu còn thay đổi"` ở đầu trang.
  - Bảng mỗi dòng: mã căn, tòa, loại, lượng (số kiểu Việt Nam, kèm đơn vị), tình trạng, nhãn tóm tắt (`"Có thể tính lại"` khi `coTheTinhLai`, `"Nhiều đồng hồ"` khi dòng có hơn một đồng hồ), và nút mở rộng.
  - Mở rộng hiện bảng đoạn: nguồn (`"Bản ghi"` hoặc `"Đoạn ngừng ngày dd/MM/yyyy"`), mã đồng hồ, seri, chỉ số đầu, chỉ số cuối, lượng, tình trạng, nhãn của AC-3 dạng chữ: `"Tăng bất thường"`, `"Ngoại lệ: {loại}"`, `"Đã sửa"`, `"Bị từ chối: {ghi chú}"`, `"Sự cố: {loại}"`, `"Có thể tính lại, chờ kỳ MM/yyyy"`. Đoạn ngừng chờ hiện `"Chờ xác minh kỳ MM/yyyy"`.
  - Có phân trang, trạng thái đang tải, rỗng (`"Không có căn nào có đồng hồ trong kỳ này"` hoặc câu theo bộ lọc), lỗi kèm Thử lại. Bảng cuộn ngang ở màn rộng 360 px. Lỗi 400 theo trường gắn đúng ô lọc.
- **AC-12**: WCAG AA: dùng được hoàn toàn bằng bàn phím; nút mở rộng là `button` có `aria-expanded` và `aria-controls`, nhãn đọc được tên căn và loại; tình trạng và nhãn luôn có chữ, không chỉ dùng màu; focus nhìn thấy được; mọi ô lọc có nhãn; số đếm bấm được là `button` hoặc link có tên rõ.

*Hợp đồng, dữ liệu mẫu và tài liệu*

- **AC-13**: Integration test trên seed (`SeedTestcontainersConfiguration`) với `Clock` đặt cố định: kỳ `2026-06` có dòng `A-0301` điện gồm đoạn ngừng `'Hợp lệ'` của `SEED-DH-005` (lượng `chi_so_cuoi - chiSoGanNhat` theo seed) và đoạn `'Chưa ghi'` của `SEED-DH-009`, nên dòng là `'Chưa ghi'`; kỳ `2026-07` có dòng `A-0103` nước với đoạn ngừng `'Không đọc được'` của `SEED-DH-006`, nên dòng là `'Không ghi được'`; đồng hồ khu vực `SEED-DH-007`, `SEED-DH-008` không có trong bất kỳ kỳ nào. Test chỉ kiểm các dòng được nêu tên, không kiểm cả danh sách, vì các bản ghi seed khác rơi vào tháng lúc chạy seed. Không đổi `R__seed_06_chi_so.sql`.
- **AC-14**: `mvnw verify` sinh lại `docs/api/openapi.json`; `PhanQuyenCoverageTest` xanh. Không có mã lỗi `CHISO_...` mới.

## Decision

**Chosen option**: Option 1: tính lúc đọc trong Java trên toàn bộ dòng của kỳ và tòa, mỗi dòng là căn × loại kèm đoạn, đoạn ngừng không lưu, một service công khai dùng chung cho API và UC04.

Đặc tả Excel của `API-UC03-06` bị chỉnh có chủ ý:
- Giữ đường dẫn `GET /api/v1/meter-readings/batch` và mục đích. Thêm `kyGhiChiSo` (bắt buộc), `maToaNha`, `loaiDongHo`, `tinhTrang`, `q`, khớp với phương thức tầng DAM `layDanhSachDongHoTheoKy(maToaNha, kyGhi)` mà Excel ghi.
- `sort` mặc định `maCanHo,asc` thay `createdAt,desc` (dòng tổng hợp không có thời điểm tạo).
- Body trả về trong Excel là mẫu chung (`maDinhDanh`, `trangThai`), được thay bằng `PageResponse<DongTongHop>`.
- Luật "chỉ số hiện tại >= kỳ trước, ảnh khi giảm" chép từ `API-UC03-03`, thuộc 0018, 0019 và tính năng 24, không thuộc API này.
- Thêm `GET /meter-readings/batch/summary` (ngoài 81 API).

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

### Data model sketch

Không có bảng, cột, index hay migration mới. Đọc `dong_ho_tieu_thu` (`V21`) và `bang_ghi_chi_so` (`V3`, `V22`, `V23`). Hình dạng tính lúc đọc, là record trong `chiso.dto`, dùng cho cả API lẫn UC04:

`DongTongHop`

| Trường | Kiểu | Null | Ý nghĩa |
|---|---|---|---|
| `maCanHo` | string | không | |
| `maToaNha` | string | không | qua `ViTriLapService.toaNhaCuaCanHo` |
| `loaiDongHo` | `'Điện'` \| `'Nước'` | không | |
| `tinhTrang` | tình trạng dòng | không | AC-4 |
| `luongTieuThu` | decimal(12,2) | không | tổng đoạn `'Hợp lệ'`, AC-4 |
| `coTheTinhLai` | boolean | không | AC-4 |
| `doan` | `DoanTieuThu[]` | không | ít nhất một phần tử |

`DoanTieuThu`

| Trường | Kiểu | Null | Ý nghĩa |
|---|---|---|---|
| `nguon` | `BAN_GHI` \| `DOAN_NGUNG` | không | AC-2 |
| `maDongHo` | string | không | |
| `soSeri` | string | có | |
| `maBanGhi` | string | có | chỉ `BAN_GHI` có bản ghi; UC04 lưu vào `chi_tiet_khoan_phi.ma_ban_ghi_chi_so` |
| `tinhTrang` | tình trạng đoạn | không | AC-2 |
| `chiSoDau`, `chiSoCuoi` | decimal(12,2) | có | AC-2 |
| `luongTieuThu` | decimal(12,2) | có | chỉ khi `'Hợp lệ'` |
| `ngayNgung` | date | có | chỉ `DOAN_NGUNG` |
| `tangBatThuong`, `daSua`, `biTuChoi` | boolean | không | AC-3; `false` khi không có bản ghi |
| `loaiNgoaiLe`, `loaiSuCo`, `ghiChuXacMinh` | string | có | AC-3 |
| `kyChoTinhLai` | string `YYYY-MM` | có | AC-2, AC-3 |

`TomTatKy { kyGhiChiSo, kyHienTai, tamTinh, theoLoai: TomTatLoai[2] }`, `TomTatLoai { loaiDongHo, tongLuongTieuThu, tongLuongDuSo, soDong, soDongTheoTinhTrang { chuaGhi, choXacMinh, khongGhiDuoc, duSo }, soDongCoTheTinhLai }`.

Mọi lượng và chỉ số là số JSON, tối đa 2 chữ số thập phân. Không trả `ghi_chu_bat_thuong` (ghi chú của kỹ thuật viên), kể cả với bản ghi bị từ chối; chỉ trả `ghi_chu_xac_minh` của BQL.

Cột đọc từ `bang_ghi_chi_so`: `ma_ban_ghi`, `ma_dong_ho`, `ky_ghi_chi_so`, `trang_thai_ghi`, `chi_so_ky_truoc`, `chi_so_hien_tai`, `luong_tieu_thu`, `tang_bat_thuong`, `loai_ngoai_le`, `ma_nguoi_sua`, `ket_qua_xac_minh`, `ghi_chu_xac_minh`, `loai_su_co`. Từ `dong_ho_tieu_thu`: `ma_dong_ho`, `ma_can_ho`, `loai_dong_ho`, `so_seri`, `chi_so_ban_dau`, `ngay_lap_dat`, `ngay_ngung`, `chi_so_cuoi`.

### State transitions

Không có trạng thái mới. Tình trạng đoạn ánh xạ từ `trang_thai_ghi` của 0019 (AC-2); tình trạng dòng suy ra từ đoạn (AC-4).

### Kiến trúc phân hệ

- `chiso/controller`: `TongHopChiSoController` với hai handler, mỗi handler `@ChoPhep(KE_TOAN)`.
- `chiso/dto`: `DongTongHop`, `DoanTieuThu`, `TomTatKy`, `TomTatLoai`.
- `chiso/service`:
  - `TongHopKyService` (công khai cho UC04, AC-7): kiểm `ky`, lấy mã căn, gọi query, dựng dòng. Không cần đặt mức cô lập vì AC-8 chỉ có một câu SQL.
  - `DoanTieuThuKy`: hàm thuần dựng đoạn của một đồng hồ từ dòng đồng hồ, bản ghi kỳ M và số tổng hợp của AC-2, AC-3. Có unit test riêng.
  - `TinhTrangDongTongHop`: hàm thuần cho AC-4 (ưu tiên, ngoại lệ đoạn ngừng, tổng lượng). Có unit test riêng.
  - `ThamSoTongHop`: kiểm 400 của AC-5, AC-6.
  - `TraTongHopService`: phạm vi qua `PhamViTruyCapService`, 404 tòa, lọc, sắp, phân trang trong bộ nhớ trên kết quả của `TongHopKyService`.
  - `TomTatKyService`: gom AC-6 từ cùng kết quả.
- `chiso/repository`:
  - `TongHopKyQuery` (bằng `JdbcClient`): một câu SQL. Nó chọn đồng hồ của kỳ M theo `ma_can_ho = ANY(:maCanHo)`, `LEFT JOIN` bản ghi kỳ M (dùng `uq_bgcs_dongho_ky`), và `LEFT JOIN LATERAL` lấy số tổng hợp theo đồng hồ: `R(M)`, `R` kèm `chi_so_hien_tai` của nó (cả hai qua `SqlBanGhi.ghiNhanGanNhat`), kỳ nhỏ nhất của bản ghi chờ trong `(R(M), M)`, kỳ nhỏ nhất của bản ghi chờ lớn hơn `R`.
  - `DongTongHopSql`: đọc một dòng kết quả thành record trung gian, tách riêng để mỗi lớp dưới 200 dòng.
- Gọi một chiều sang `canho` (`CanHoCuTruService`, `ViTriLapService`) và `auth` (`PhamViTruyCapService`), đều có sẵn. Không thêm hàm công khai ở phân hệ khác.
- Frontend:
  - `frontend/src/lib/tong-hop-chi-so.ts`: hàm API, kỳ liền trước, nhãn chữ của tình trạng và nhãn.
  - Trang `frontend/src/app/(app)/chi-so/tong-hop/` (thư mục tĩnh thắng `[maDongHo]`, như `ghi`, `xac-minh`).

### API surface

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/meter-readings/batch` | GET | `kyGhiChiSo` (bắt buộc), `maToaNha`, `loaiDongHo`, `tinhTrang` (lặp), `coTheTinhLai`, `q`, `page`, `size`, `sort` | `PageResponse<DongTongHop>` | `KE_TOAN` | 400 `VALIDATION_FAILED`, 403, 404 |
| `/api/v1/meter-readings/batch/summary` | GET | `kyGhiChiSo` (không bắt buộc, mặc định kỳ liền trước), `maToaNha` | `TomTatKy` | `KE_TOAN` | 400, 403, 404 |
| `TongHopKyService.theoKy` (Java, cho UC04) | | `YearMonth ky`, `Collection<String> maToaNha` | `List<DongTongHop>` | người gọi tự giới hạn | |

### Value sourcing

| Action | Value | Source |
|---|---|---|
| mọi luồng | `kyHienTai`, `tamTinh` | bean `Clock` (0017); `tamTinh = kyGhiChiSo.equals(kyHienTai)` |
| tóm tắt | `kyGhiChiSo` khi vắng | `YearMonth.parse(kyHienTai).minusMonths(1)` |
| mọi luồng | `dauKy`, `cuoiKy` | `YearMonth.parse(kyGhiChiSo)`, `atDay(1)`, `atEndOfMonth()` |
| mọi luồng | tòa được tính | `maToaNha` nếu có (đã kiểm trong `PhamViTruyCap.maToaNha()`), không thì cả `PhamViTruyCap.maToaNha()` |
| mọi luồng | mã căn của tòa | `CanHoCuTruService.maCanHoThuocBoLoc(toa, null, null)` |
| dòng | `maToaNha` | `ViTriLapService.toaNhaCuaCanHo` theo tập mã căn có dòng, một lần |
| đoạn `BAN_GHI` | `maBanGhi`, `chiSoDau`, `chiSoCuoi`, `luongTieuThu`, nhãn | cột của bản ghi kỳ M (Data model sketch) |
| đoạn `BAN_GHI` | `kyChoTinhLai` | số tổng hợp: kỳ chờ nhỏ nhất trong `(R(M), M)` |
| đoạn `DOAN_NGUNG` | `ngayNgung`, `chiSoCuoi` | `ngay_ngung`, `chi_so_cuoi` |
| đoạn `DOAN_NGUNG` | `chiSoDau` | `chiSoGanNhat`: `chi_so_hien_tai` của bản ghi ở kỳ `R`, không có thì `chi_so_ban_dau` |
| đoạn `DOAN_NGUNG` | tình trạng chờ, `kyChoTinhLai` | số tổng hợp: kỳ chờ nhỏ nhất lớn hơn `R` |
| dòng | `tinhTrang`, `luongTieuThu`, `coTheTinhLai` | `TinhTrangDongTongHop` từ các đoạn |
| tóm tắt | mọi số | gom từ `TongHopKyService.theoKy` cùng kỳ và tòa |
| UI | kỳ mặc định | `kyGhiChiSo` của `GET /batch/summary` gọi không kèm kỳ |
| UI | giới hạn trên của ô chọn kỳ | `kyHienTai` của `GET /batch/summary`; không tính từ giờ trình duyệt (như 0018) |
| UI | danh sách tòa cho bộ lọc | `GET /api/v1/buildings` có sẵn (kế toán đã được gọi) |
| UI | đơn vị | `'Điện'` là kWh, `'Nước'` là m³, hằng số ở frontend |

### Key invariants

- Chỉ bản ghi `'Đã ghi nhận'` và đoạn ngừng `'Hợp lệ'` có lượng và được cộng. Mọi lượng `>= 0`.
- Lượng không mất mà dời kỳ: bản ghi `'Đã ghi nhận'` kế tiếp có `chi_so_ky_truoc` bằng `chiSoKyTruoc` của 0018 (số ghi nhận gần nhất), nên lượng của kỳ `'Chưa ghi'` hay `'Không ghi được'` dồn vào kỳ ghi được tiếp theo, hoặc vào đoạn ngừng. Riêng đoạn `'Không đọc được'` là mất thật.
- Mỗi bản ghi thuộc đúng một đoạn, mỗi đoạn ngừng thuộc đúng một kỳ (kỳ của `ngay_ngung`).
- API danh sách, tóm tắt và UC04 dùng chung `TongHopKyService.theoKy`; không có đường tính thứ hai.
- `chiSoGanNhat` của đoạn ngừng, `R` và `R(M)` dùng chung mảnh SQL `SqlBanGhi.ghiNhanGanNhat` với 0017, 0018.
- Mỗi lần tính chỉ đọc bảng chỉ số bằng một câu SQL, nên không có hai ảnh chụp lệch nhau trong một kết quả.
- `chiso` không đọc bảng của phân hệ khác; UC04 không đọc `bang_ghi_chi_so` hay `dong_ho_tieu_thu` trực tiếp.
- Không có endpoint ghi; spec này không đổi hành vi của 0017, 0018, 0019.

### Hợp đồng cho UC04

UC04 (tính năng tính phí, chưa có spec) phải giữ các điều sau. Spec của UC04 quyết định cách làm, spec này chỉ đặt ranh giới:
1. Lấy số liệu chỉ qua `TongHopKyService.theoKy`. Chỉ tính tiền đoạn `'Hợp lệ'`.
2. Đoạn `BAN_GHI` nối bằng `chi_tiet_khoan_phi.ma_ban_ghi_chi_so = maBanGhi`. Đoạn `DOAN_NGUNG` không có bản ghi, nên UC04 cần cách nối riêng theo `(maDongHo, kỳ)` (cột mới ở `chi_tiet_khoan_phi`, do UC04 thêm).
3. Chỉ lập phí cho kỳ nhỏ hơn `kyHienTai`. Nhờ vậy `PUT` sửa của 0018 (chỉ sửa được kỳ hiện tại) không bao giờ chạm bản ghi đã tính phí.
4. Khóa sau tính phí do UC04 thêm khi nó tồn tại: luồng duyệt của 0019 phải bị chặn, hoặc sinh điều chỉnh, khi việc duyệt làm đổi lượng của một đoạn đã tính phí. Đó là bản ghi trong dây chuyền của K (đoạn có `kyChoTinhLai = K`), và đoạn ngừng đang chờ K. Dòng có `coTheTinhLai` hoặc tình trạng khác `'Đủ số'` là nơi việc này xảy ra.
5. Dòng không `'Đủ số'` (thiếu số, chờ, không đọc được) được lập phí ra sao (chặn, tính 0, ước tính) là quyết định của UC04.

### Security model

- Chỉ `KE_TOAN`, phạm vi tòa qua `PhamViTruyCapService` (hiện kế toán phụ trách mọi tòa, `PhamViTinhToan`). Tòa ngoài phạm vi trả 404.
- Chỉ đọc. Dữ liệu là lượng tiêu thụ theo căn, không có tên người hay dữ liệu cá nhân mới; ghi chú của kỹ thuật viên không trả về, chỉ ghi chú xác minh của bản ghi bị từ chối.
- `TongHopKyService` không tự giới hạn phạm vi; người gọi (controller hoặc UC04) truyền tập tòa đã được phép.

### Configuration required

Không có biến môi trường mới.

### Critical test scenarios

- Happy path: kỳ có một căn hai đồng hồ ghi nhận bình thường cho hai dòng `'Đủ số'` với đúng lượng; tóm tắt khớp tổng; `q`, `loaiDongHo`, `tinhTrang`, `sort=luongTieuThu,desc` và phân trang đúng, verifies **AC-1**, **AC-2**, **AC-4**, **AC-5**, **AC-6**
- Thay giữa kỳ: đồng hồ cũ có bản ghi lỗi kỳ M và ngừng trong kỳ M đọc được số, đồng hồ mới ghi nhận kỳ M; dòng là `'Đủ số'`, lượng bằng đoạn ngừng cộng bản ghi mới, bản ghi lỗi vẫn hiện; cùng ca với `chi_so_cuoi = null` thì dòng là `'Không ghi được'`, verifies **AC-2**, **AC-4**
- Đoạn ngừng chờ: đồng hồ ngừng còn bản ghi chờ kỳ sau `R` thì đoạn ngừng `'Chờ xác minh'` với `kyChoTinhLai`; bản ghi chờ cũ hơn `R` không làm đoạn ngừng chờ; bản ghi chờ chính là bản ghi kỳ ngừng thì cả hai đoạn cùng chờ. Bản ghi chờ không duyệt được (`v > chi_so_cuoi`) giữ dòng `'Chờ xác minh'`, BQL từ chối qua API của 0019 thì đọc lại thấy đoạn ngừng `'Hợp lệ'`, verifies **AC-2**, **AC-4**
- Có thể tính lại: tháng 9 chờ, tháng 10 ghi nhận: tháng 10 `'Đủ số'`, `coTheTinhLai`, `kyChoTinhLai = '…-09'`; thêm tháng 8 chờ và tháng 9 ghi nhận thì tháng 10 không bị đánh dấu vì tháng 8; duyệt tháng 9 qua API của 0019 rồi đọc lại thì lượng tháng 10 đổi và nhãn mất, verifies **AC-3**, **AC-4**
- Tập dòng: đồng hồ lắp sau cuối kỳ, đồng hồ ngừng trước đầu kỳ không có; đồng hồ khu vực chung không bao giờ có; đồng hồ ngừng sau cuối kỳ mà thiếu bản ghi là `'Chưa ghi'`; ngừng trong kỳ mà không có bản ghi kỳ đó thì chỉ có đoạn ngừng, verifies **AC-1**, **AC-2**
- Nhãn: bản ghi tăng bất thường, đã duyệt quay vòng, đã sửa, bị từ chối có đủ nhãn và ghi chú xác minh, verifies **AC-3**
- Kiểm tham số: thiếu kỳ, kỳ rỗng, sai định dạng, kỳ sau `kyHienTai`, `tinhTrang` lạ, `sort` lạ, `q` quá dài gộp một 400; `tinhTrang` gửi dạng NFD vẫn nhận; tòa viết thường vẫn tìm được, tòa lạ 404 sau 400; tóm tắt không kèm kỳ trả kỳ liền trước và `kyHienTai`; kỳ hiện tại trả `tamTinh = true`; `tongLuongDuSo` không cộng dòng chưa đủ, verifies **AC-5**, **AC-6**, **AC-9**
- Đọc: số câu SQL không đổi khi số căn tăng gấp đôi; kết quả của `TongHopKyService.theoKy` trùng với các trang ghép lại của API; gọi `theoKy` với kỳ sau `kyHienTai` ném `IllegalArgumentException`, verifies **AC-7**, **AC-8**
- Auth: BQL, BQT, kỹ thuật, bảo vệ, cư dân, Admin gọi cả hai endpoint nhận 403, verifies **AC-9**
- Seed: ca của AC-13, verifies **AC-13**, **AC-14**
- UI (Vitest): kỳ mặc định lấy từ tóm tắt, không từ giờ máy; bộ lọc và trang trên URL; bấm số đếm lọc theo tình trạng, bấm số có thể tính lại lọc `coTheTinhLai=true`; mở rộng dòng hiện đoạn kèm nhãn chữ và `aria-expanded` đổi; câu tạm tính chỉ hiện ở kỳ hiện tại; kế toán thấy mục `"Tổng hợp chỉ số"`, BQL không thấy, verifies **AC-10**, **AC-11**, **AC-12**

## Build plan

Theo Tracer Bullet, hai mốc backend rồi hai mốc frontend như 0018, 0019. Mốc đầu chạy thật một đường từ database tới API với dòng chỉ có đoạn bản ghi:

1. **Backend đường mỏng**: `TongHopKyQuery` một câu (đồng hồ của kỳ, bản ghi kỳ M, chưa có phần `LATERAL`) với `DongTongHopSql`, `DoanTieuThuKy` cho đoạn `BAN_GHI` kèm unit test, `TinhTrangDongTongHop` kèm unit test, `TongHopKyService.theoKy` kèm kiểm kỳ, `ThamSoTongHop` cho `kyGhiChiSo`, `maToaNha`, `GET /meter-readings/batch` với phân trang mặc định, integration test và test 403. Satisfies **AC-1**, **AC-2**, **AC-4**, **AC-5**, **AC-7**, **AC-8**, **AC-9**
2. **Backend đầy đủ**: đoạn `DOAN_NGUNG`, phần `LATERAL` số tổng hợp và nhãn (`kyChoTinhLai`, AC-3), đủ bộ lọc (kể cả `coTheTinhLai`) và `sort`, `GET /meter-readings/batch/summary`, test seed của AC-13, test số câu SQL, `mvnw verify` sinh lại OpenAPI. Satisfies **AC-2**, **AC-3**, **AC-4**, **AC-5**, **AC-6**, **AC-8**, **AC-13**, **AC-14**
3. **Frontend đường mỏng**: `pnpm gen:api`, `frontend/src/lib/tong-hop-chi-so.ts`, mục `"Tổng hợp chỉ số"` trong ma trận, trang `/chi-so/tong-hop` với bộ lọc kỳ và tòa trên URL, kỳ mặc định và giới hạn kỳ lấy từ tóm tắt, bảng có phân trang và các trạng thái tải, rỗng, lỗi. Satisfies **AC-10**, **AC-11**
4. **Frontend hoàn tất**: khối tóm tắt và câu tạm tính, lọc loại, tình trạng, `q`, bấm số đếm để lọc, mở rộng dòng với bảng đoạn và nhãn chữ, kiểm WCAG AA, `pnpm typecheck`, `lint`, `test`, `build`. Satisfies **AC-11**, **AC-12**

## Consequences

**Positive**:
- Kế toán và UC04 thấy cùng một con số, tính từ đúng một chỗ; không có bảng tổng hợp nào bị cũ.
- Không migration, không đổi luồng ghi của 0017 tới 0019, nên không có rủi ro cho dữ liệu đang có.
- Mọi tình huống của 0017 tới 0019 (thay giữa tháng, không đọc được lúc tháo, bị từ chối, chờ xác minh, dây chuyền) hiện ra cho kế toán thành tình trạng và nhãn chữ, không phải đoán.
- Lượng của kỳ thiếu số không mất mà dồn vào kỳ ghi được sau, nên tính phí theo số hợp lệ không làm thất thu lâu dài (trừ đoạn không đọc được).

**Negative / tradeoffs**:
- Mỗi request tính lại cả kỳ và tòa trong bộ nhớ rồi mới lọc và phân trang. Ổn với vài nghìn căn; khi vượt mức đó (đo được chậm) mới cần đẩy lọc và phân trang xuống SQL.
- Hiện chưa có khóa nào: BQL duyệt một bản ghi kỳ cũ vẫn đổi lượng của kỳ sau. Tới khi UC04 có, kế toán chỉ biết qua nhãn `"Có thể tính lại"`.
- Đoạn ngừng không có `maBanGhi`, nên UC04 phải thêm cách nối riêng cho nó.
- Đoạn `'Không đọc được'` không bao giờ thành đủ số (đồng hồ đã ngừng không sửa được); dòng đó luôn cần UC04 quyết định.
- Lượng dồn kỳ làm một kỳ ghi được sau kỳ thiếu số trông cao bất thường mà không có nhãn riêng; kế toán chỉ thấy qua `tangBatThuong` nếu kỹ thuật đã xác nhận lúc ghi.
- Câu SQL duy nhất dài hơn ba câu nhỏ (một `LATERAL` cho số tổng hợp), đổi lại không phụ thuộc mức cô lập của transaction người gọi.
- Danh sách và tóm tắt là hai request; nếu dữ liệu đổi giữa hai lần gọi thì số đếm có thể lệch với bảng cho tới lần tải sau.
- Bản ghi chờ không bao giờ duyệt được (đồng hồ đã ngừng có `v > chi_so_cuoi`, hay dòng seed cũ không có số, xem 0019) giữ dòng ở `'Chờ xác minh'` cho tới khi BQL từ chối. Kế toán không tự gỡ được, phải báo BQL.

**Neutral**:
- Dòng 23 của scope ghi "trên `/chi-so`"; giao diện thực tế ở `/chi-so/tong-hop`. Mục Follow-up của 0017 về "thêm `KE_TOAN` lại vào `/chi-so`" được giải quyết bằng trang riêng.
- Lệch đặc tả Excel ghi ở mục Decision.
- Nhánh `feat/chiso`, commit `feat(chiso): ...`.

## Follow-up

- [ ] Spec UC04: lập phí theo Hợp đồng cho UC04 (nối đoạn ngừng, khóa sau tính phí, xử lý dòng không đủ số).
- [ ] `/sync`: mục Follow-up về tính năng 23 ở 0017 (thêm `KE_TOAN` vào `/chi-so`, cộng đoạn đồng hồ cũ), 0018 (chỉ cộng `'Đã ghi nhận'`, khóa sửa, `tang_bat_thuong`) và 0019 (khóa xác minh và dây chuyền sau tính phí, hiện `loai_ngoai_le` và bản ghi bị từ chối) được giải quyết hoặc chuyển cho UC04 ở đây. Dòng `/chi-so` của spec 0006 vẫn ghi `KE_TOAN` (đã cũ từ 0017).
- [ ] Cân nhắc sau: xuất CSV cho kế toán, và đồng hồ khu vực dùng chung để đối chiếu tổng tòa.
