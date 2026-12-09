# 0033. Xem IP đang đếm: tab "Đang đếm" trên `/chan-ip` đọc endpoint riêng `GET /api/v1/ip-counters`

**Date**: 2026-12-10
**Status**: Accepted

## Summary

Spec này thêm tab "Đang đếm" vào trang `/chan-ip` để Quản trị viên thấy trước mạng nào sắp bị chặn: các IP đã có lần đăng nhập sai (spec 0030) hoặc yêu cầu quên mật khẩu (spec 0031) nhưng chưa chạm ngưỡng. Mỗi dòng hiện số lần so với ngưỡng (ví dụ "12 / 20" kèm thanh mức), lần thử cuối, lúc bộ đếm tự về 0, và được đánh dấu "Sắp bị chặn" khi đạt 75% ngưỡng. Tính năng chỉ đọc: không xóa bộ đếm, không đổi luật đếm, không có migration. Dữ liệu đến từ một endpoint mới `GET /api/v1/ip-counters` đọc thẳng hai bảng bộ đếm có sẵn.

## Requirements

**User stories**:
- Là Quản trị viên, tôi muốn thấy IP nào đang dồn lần sai, để biết trước một mạng tòa nhà sắp bị chặn thay vì chỉ phản ứng sau khi cư dân báo.
- Là Quản trị viên, tôi muốn biết bộ đếm của một IP sẽ tự về 0 lúc nào nếu không ai thử thêm, để trả lời cư dân "chờ tới mấy giờ".
- Là Quản trị viên, tôi muốn dòng gần ngưỡng nổi lên đầu và được đánh dấu rõ, để không phải tự so từng con số.

**Thuật ngữ dùng trong spec**:
- **Loại**: `DANG_NHAP` (bảng `dang_nhap_sai_ip`, bộ đếm `so_lan_sai`, cột mốc `lan_sai_cuoi_luc`, ngưỡng N = `GioiHanIpDangNhap.SO_LAN_SAI_TOI_DA` = 20, cửa sổ T = `GioiHanIpDangNhap.THOI_GIAN_CHAN` = 15 phút) hoặc `QUEN_MAT_KHAU` (bảng `yeu_cau_dat_lai_ip`, bộ đếm `so_yeu_cau`, cột mốc `lan_cuoi_luc`, N = `GioiHanIpQuenMatKhau.SO_YEU_CAU_TOI_DA` = 10, T = `GioiHanIpQuenMatKhau.THOI_GIAN_CHAN` = 60 phút). Dùng lại enum `LoaiChanIp` của 0032.
- **Cửa sổ trượt**: theo `CauGiuLuot`, bộ đếm chỉ có hiệu lực khi cột mốc (lần cuối) lớn hơn `now − T`; mỗi lượt mới đặt lại cột mốc. Vì vậy bộ đếm tự về 0 lúc **lần cuối + T**, và mốc này lùi ra sau mỗi khi IP đó thử thêm.
- **Đang đếm**: một dòng có bộ đếm lớn hơn 0, cột mốc lớn hơn `now − T`, và không đang chặn (`khoa_tam_den IS NULL` hoặc `khoa_tam_den <= now`). `now` lấy từ `Clock`.
- **Mức độ**: `soLan / nguong` (số thực), để so được hai loại có ngưỡng khác nhau.

**Acceptance criteria**:

- **AC-1**: `GET /api/v1/ip-counters` trả mọi dòng đang đếm của cả hai bảng. Mỗi phần tử có `loai`, `khoaIp`, `soLan` (giá trị cột bộ đếm), `nguong` (N của loại đó), `lanCuoi` (cột mốc), `hetDemLuc` (`lanCuoi + T` của loại đó), `conLaiGiay` (`KhoaTamDangNhap.retryAfter(now, hetDemLuc)`: số nguyên giây làm tròn lên, nhỏ nhất 1), `sapBiChan` (AC-3). Một khóa IP đang đếm ở cả hai loại cho hai phần tử. Theo code hiện tại `soLan` nằm trong khoảng 1 tới `nguong − 1` (lượt thứ N đặt chặn và đưa bộ đếm về 0; hoàn lượt ở lượt thứ N của 0030 AC-3 để lại N − 1), nhưng schema chỉ có `CHECK (so >= 0)`: dữ liệu chèn tay hoặc hạ hằng N sau này có thể cho `soLan >= nguong`. Câu SQL không lọc theo điều kiện này; dòng đó vẫn trả về nguyên giá trị (và `sapBiChan` true), frontend kẹp thanh mức ở 100%.
- **AC-2**: Không xuất hiện trong danh sách: dòng đang chặn (`khoa_tam_den > now`); dòng có cột mốc `<= now − T` (bộ đếm đã hết hiệu lực dù cột còn số); dòng có bộ đếm 0 (kể cả dòng vừa hết chặn, vì lượt đặt chặn đưa bộ đếm về 0, và dòng vừa được hoàn lượt về 0); dòng có cột mốc `NULL`. Dòng từng bị chặn, đã hết chặn (`khoa_tam_den <= now`) rồi có lượt mới thì **có** xuất hiện với số lần mới. Điều kiện cửa sổ dùng đúng phép so sánh của `CauGiuLuot` (`cot_moc > now − T`, lớn hơn nghiêm ngặt), để danh sách và luật đếm không lệch nhau ở biên.
- **AC-3**: `sapBiChan` là `true` khi `soLan * 4 >= nguong * 3` (từ 75% ngưỡng, so bằng số nguyên): với `DANG_NHAP` là `soLan >= 15`, với `QUEN_MAT_KHAU` là `soLan >= 8`. Luật nằm ở một chỗ trong backend (AC-1 lấy `nguong` từ cùng chỗ), frontend chỉ hiển thị cờ.
- **AC-4**: Phân trang theo spec 0001 (`page` từ 1, `size` mặc định 20, tối đa 100, `data` là `PageResponse`), dựng bằng `TrangYeuCau`. Danh sách trắng của `sort` là `mucDo` và `hetDemLuc`; mặc định `mucDo,desc`. Thứ tự đầy đủ:
  - `mucDo`: `so_lan::numeric / nguong` theo hướng đã chọn, rồi `het_dem_luc DESC`, rồi `khoa_ip COLLATE "C" ASC`, rồi `loai ASC`.
  - `hetDemLuc`: `het_dem_luc` theo hướng đã chọn, rồi `khoa_ip COLLATE "C" ASC`, rồi `loai ASC`.
  Tên sắp xếp đổi sang biểu thức SQL qua một map cố định nằm cạnh danh sách trắng (`mucDo` thành `c.so_lan::numeric / c.nguong`, `hetDemLuc` thành `c.het_dem_luc`); không ghép chuỗi từ tham số. `COLLATE "C"` chỉ áp lên `c.khoa_ip`. Tham số phân trang hoặc `sort` sai (kể cả `sort=chanDen`) trả 400 `VALIDATION_FAILED`. Response có `Cache-Control: no-store` (như `GET /ip-blocks`).
- **AC-5**: Lọc `loai` và tìm `q` theo đúng luật của spec 0032 AC-3 (giá trị `loai` lạ trả 400 field `loai`; `q` bỏ khoảng trắng hai đầu, tối đa 100 ký tự, `KhoaIp.neuLaIp` đọc được thì so khớp đúng `khoa_ip`, không thì tìm chuỗi con có thoát `%`, `_`, `\`; không bao giờ 400 vì nội dung `q`). Lỗi của `page`, `size`, `sort`, `loai`, `q` gom vào một 400 theo thứ tự đó. Việc đọc và kiểm `loai`, `q` và phần điều kiện SQL tương ứng dùng chung một chỗ với `ChanIpTraCuuService`, `ChanIpQuery`, không chép lại.
- **AC-6**: Endpoint mang `@ChoPhep({ QUAN_TRI_VIEN })`. Mọi vai trò khác (kể cả `BAN_QUAN_LY`) nhận 403 `FORBIDDEN`, chưa đăng nhập nhận 401 `UNAUTHENTICATED`, theo vỏ bọc lỗi của spec 0001. `PhanQuyenCoverageTest` vẫn xanh.
- **AC-7**: Chỉ đọc: endpoint không ghi gì vào hai bảng, không ghi nhật ký kiểm toán, không log `q`. Luật đếm của 0030, 0031 và hành vi gỡ của 0032 giữ nguyên; test có sẵn của ba spec đó vẫn xanh. Không có nút xóa bộ đếm.
- **AC-8**: Trang `/chan-ip` có hai tab dùng `components/ui/tabs.tsx`: "Đang chặn" (mặc định, chính là bảng của spec 0032, không đổi hành vi) và "Đang đếm". Tab nằm trên URL ở tham số `che-do`: không có hoặc giá trị lạ là "Đang chặn", `che-do=dang-dem` là "Đang đếm"; về tab "Đang chặn" thì xóa hẳn `che-do` khỏi URL (không ghi `che-do=dang-chan`). Đổi tab ghi lịch sử (`themLichSu: true`), giữ `loai`, `q` và `size`, bỏ `page` và `sort` (hai tab có trường sắp xếp khác nhau). `Tabs` đặt `activationMode="manual"`: mũi tên chỉ di chuyển focus giữa các tab, Enter hoặc Space mới đổi tab, để mỗi lần nhấn mũi tên không đẩy thêm một mục lịch sử. Mỗi tab chỉ mount nội dung khi đang mở (không dùng `forceMount`), nên chỉ query của tab đang mở chạy. Tiêu đề `PageHeader` giữ "IP bị chặn". Bộ lọc loại, ô "Tìm theo IP" và nút "Xóa bộ lọc" nằm trên tab, dùng chung cho cả hai tab. Nút "Tải lại" ở đầu trang tải lại tab đang mở. Mục ma trận `/chan-ip` giữ `href`, `label`, `vaiTro`, `icon`; `moTa` đổi thành "Xem IP bị chặn và IP sắp bị chặn đăng nhập hoặc quên mật khẩu, gỡ sớm khi mạng chung bị chặn nhầm"; mô tả của `PageHeader` cũng nhắc tới IP đang đếm.
- **AC-9**: Bảng "Đang đếm" có các cột: IP (cùng cách hiện với tab "Đang chặn": `hienThiKhoaIp`, chữ phụ "cả dải /64"), Loại ("Đăng nhập" hoặc "Quên mật khẩu", nhãn của `chan-ip.ts`), Số lần (chữ "{soLan} / {nguong}" cùng một thanh mức ngang rộng theo `soLan / nguong`), Lần cuối và Hết đếm lúc (hai cột giờ qua `formatNgayGio`), Còn lại ("{m} phút", `m = ceil(conLaiGiay / 60)`, nhỏ nhất 1, dùng lại `phutConLai`). Thanh mức rộng `min(soLan / nguong, 1)`. Không có cột thao tác. Bên trong tab "Đang đếm", ngay trên bảng, có một dòng chú thích: "Bộ đếm tự về 0 lúc Hết đếm nếu IP không thử thêm; mỗi lần thử mới làm mốc này lùi lại. Đăng nhập đúng không được tính." Khóa React của mỗi dòng là `loai|khoaIp` (dùng lại `khoaDong`).
- **AC-10**: Dòng có `sapBiChan` hiện nhãn chữ "Sắp bị chặn" kèm biểu tượng cảnh báo trong ô Số lần, và thanh mức đổi sang màu cảnh báo; thông tin không chỉ dựa vào màu. Màu chữ và nền đạt tương phản AA, dùng token `--warning` và `--warning-soft` trong `globals.css` theo hướng của `frontend/design.md`.
- **AC-11**: Tiêu đề cột "Số lần" (`sort=mucDo`) và "Hết đếm lúc" (`sort=hetDemLuc`) bấm được để đổi hướng, ghi vào URL; các cột khác không sắp xếp. Bỏ sắp xếp (bấm lần ba) thì về mặc định `mucDo,desc`; nếu cột đang là mặc định giảm dần thì chuyển sang tăng dần, như tab "Đang chặn". `sort` trên URL không thuộc danh sách trắng của tab đang mở thì dùng mặc định của tab đó khi gọi API, nhưng không sửa URL. Đoạn xử lý "bỏ sắp xếp" phải viết cho hai trường (không chép nguyên đoạn cứng `chanDen` của tab "Đang chặn"). Có phân trang; trang hiện tại trả `items` rỗng mà `totalItems` lớn hơn 0 (dòng tự biến mất khi hết cửa sổ) thì chuyển về trang cuối hợp lệ, dùng lại cách của tab "Đang chặn" (`laTrangThua`). Trạng thái: đang tải (skeleton), rỗng ("Không có IP nào đang đếm." hoặc, khi có bộ lọc, "Không có IP nào khớp bộ lọc."), lỗi (`Alert` kèm nút "Thử lại"), lỗi `VALIDATION_FAILED` của bộ lọc trên URL hiện như tab "Đang chặn". Query của tab dùng khóa riêng `["dem-ip", page, size, sort, loai, q]` và `staleTime: 0` (mặc định của dự án là 30 giây ở `query-client.ts`), nên dữ liệu tải lại mỗi khi mở tab, khi quay lại cửa sổ và khi bấm "Tải lại"; không tự tải theo chu kỳ. Hộp thoại gỡ chặn của 0032 chỉ invalidate `["chan-ip"]`, không cần đụng `["dem-ip"]` (dòng vừa gỡ đang chặn nên không có trong danh sách đếm). "Còn lại" và "Số lần" tính theo lần tải gần nhất nên có thể cũ; chấp nhận.
- **AC-12**: WCAG AA: hai tab dùng được bằng bàn phím (mũi tên chuyển focus giữa các tab, Enter hoặc Space chọn tab, Tab vào nội dung), focus nhìn thấy được; ô tìm và bộ lọc giữ nhãn; thanh mức là trang trí (`aria-hidden`), ô Số lần có chữ đọc được cho trình đọc màn hình "{soLan} trên {nguong} lần" (cộng "sắp bị chặn" khi có cờ); hai tiêu đề cột sắp xếp được báo hướng sắp xếp như `DataTable` đang làm.
- **AC-13**: OpenAPI: `operationId` `danhSachDemIp`, tag "IP bị chặn", mô tả định nghĩa "đang đếm" và cửa sổ trượt, `sort` mô tả `mucDo` hoặc `hetDemLuc` cộng `,asc` hoặc `,desc`, `loai` mang `@Schema(implementation = LoaiChanIp.class)`. Sinh lại `docs/api/openapi.json` và `frontend/src/lib/api/schema.d.ts`.

## Decision

**Chosen option**: Option 1: endpoint riêng `GET /api/v1/ip-counters` chỉ đọc, hiện trong tab "Đang đếm" trên trang `/chan-ip` có sẵn.

Danh sách gộp hai bảng bằng `UNION ALL`, mỗi nhánh tự lọc theo ngưỡng và cửa sổ của loại mình; sắp xếp mặc định theo mức độ; cờ "sắp bị chặn" tính ở backend.

## Rationale

Lý do và các phương án: xem [rationale.md](rationale.md).

## Feature design

**Data model sketch**: không đổi schema, không có migration, không thêm index (job dọn hằng ngày của 0030, 0031 giữ hai bảng nhỏ). Chỉ đọc:

| Bảng (có sẵn) | Cột dùng | Loại, N, T |
|---|---|---|
| `dang_nhap_sai_ip` (V31) | `khoa_ip`, `so_lan_sai`, `khoa_tam_den`, `lan_sai_cuoi_luc` | `DANG_NHAP`, 20, 15 phút |
| `yeu_cau_dat_lai_ip` (V32) | `khoa_ip`, `so_yeu_cau`, `khoa_tam_den`, `lan_cuoi_luc` | `QUEN_MAT_KHAU`, 10, 60 phút |

**Truy vấn danh sách** (hình dạng; `DemIpQuery`, JdbcClient). Repository không gọi `GioiHanTheoLoai` (lớp đó package private ở `service`): service truyền vào record `GioiHanLoai(int nguong, Duration thoiGian)` cho từng loại (`Map<LoaiChanIp, GioiHanLoai>` hoặc hai tham số). Ngưỡng và số giây gom vào một CTE `VALUES` để mỗi giá trị chỉ xuất hiện một lần; mốc cửa sổ tính trong SQL từ `now` và số giây; cộng thời gian bằng `CAST(:giay AS integer) * interval '1 second'` (không dùng `make_interval`, tránh lệ thuộc kiểu tham số):

```sql
WITH gh(loai, nguong, giay) AS (VALUES
  ('DANG_NHAP', CAST(:nguongDn AS integer), CAST(:giayDn AS integer)),
  ('QUEN_MAT_KHAU', CAST(:nguongQmk AS integer), CAST(:giayQmk AS integer))
), dem AS (
  SELECT 'DANG_NHAP' AS loai, khoa_ip, so_lan_sai AS so_lan, lan_sai_cuoi_luc AS lan_cuoi, khoa_tam_den
  FROM dang_nhap_sai_ip
  UNION ALL
  SELECT 'QUEN_MAT_KHAU', khoa_ip, so_yeu_cau, lan_cuoi_luc, khoa_tam_den
  FROM yeu_cau_dat_lai_ip
)
SELECT c.loai, c.khoa_ip, c.so_lan, c.nguong, c.lan_cuoi, c.het_dem_luc FROM (
  SELECT d.loai, d.khoa_ip, d.so_lan, gh.nguong, d.lan_cuoi,
         d.lan_cuoi + gh.giay * interval '1 second' AS het_dem_luc, d.khoa_tam_den
  FROM dem d JOIN gh ON gh.loai = d.loai
) c
WHERE c.so_lan > 0
  AND c.het_dem_luc > CAST(:now AS timestamptz)              -- tương đương lan_cuoi > now − T của CauGiuLuot
  AND (c.khoa_tam_den IS NULL OR c.khoa_tam_den <= CAST(:now AS timestamptz))
  [AND c.loai = :loai] [AND c.khoa_ip = :khoa | AND c.khoa_ip ILIKE :mau ESCAPE '\']
ORDER BY <theo AC-4>
LIMIT :size OFFSET :offset
```

`lan_cuoi IS NULL` cho `het_dem_luc` `NULL` nên tự bị loại. Mốc giờ bị PostgreSQL cắt về micro giây (như `CauGiuLuot`), nên test biên dùng `MutableClock` với giá trị tròn micro giây.

Câu đếm dùng cùng phần `FROM` và `WHERE`; chỉ chạy câu trang khi `offset < tong` (như `ChanIpTraCuuService`).

**Thành phần mới và thay đổi**:

| Nơi | Thành phần | Việc |
|---|---|---|
| `auth.service` | `GioiHanTheoLoai` (package private, mới) | `nguong(LoaiChanIp)`, `thoiGian(LoaiChanIp)` lấy từ `GioiHanIpDangNhap`, `GioiHanIpQuenMatKhau`; `sapBiChan(int soLan, int nguong)` theo AC-3. `ChanIpTraCuuService.thoiGianChan` chuyển sang dùng hàm này |
| `auth.service` | `BoLocIpThamSo` (package private, tách từ `ChanIpTraCuuService`) | `static BoLocChanIp doc(String loai, String q, List<FieldError> loi)`: kiểm `loai` (qua `LoaiChanIp.tu`), `q` (`Q_TOI_DA` chuyển vào đây), gọi `KhoaIp.neuLaIp`, dựng mẫu chuỗi con; thêm lỗi field vào danh sách chung. Service gọi `TrangYeuCau.tu` trước rồi `doc`, nên thứ tự lỗi vẫn `page, size, sort, loai, q` (AC-5) |
| `auth.repository` | `BoLocChanIp` (đưa ra khỏi `ChanIpQuery` thành record cấp gói, giữ tên) | Dùng chung cho hai query |
| `auth.repository` | `DieuKienBoLocIp` (package private, tách từ `ChanIpQuery.DieuKien`) | Thêm điều kiện `c.loai`, `c.khoa_ip` và tham số tương ứng vào danh sách điều kiện của nơi gọi; điều kiện "đang chặn" vẫn ở `ChanIpQuery`, điều kiện "đang đếm" ở `DemIpQuery` |
| `auth.repository` | `GioiHanLoai(int nguong, Duration thoiGian)` | Record đầu vào của `DemIpQuery`, do service dựng từ `GioiHanTheoLoai` |
| `auth.repository` | `DemIpQuery` | `dem(BoLocChanIp, Map<LoaiChanIp, GioiHanLoai>, now)`, `danhSach(BoLocChanIp, Map<LoaiChanIp, GioiHanLoai>, TrangYeuCau, now)` theo câu ở trên; map tên sắp xếp sang biểu thức (AC-4); trả `DongDemIp(loai, khoaIp, soLan, nguong, lanCuoi, hetDemLuc)` |
| `auth.dto` | `DemIpResponse(LoaiChanIp loai, String khoaIp, int soLan, int nguong, Instant lanCuoi, Instant hetDemLuc, long conLaiGiay, boolean sapBiChan)` | Phần tử danh sách (AC-1) |
| `auth.service` | `DemIpTraCuuService` | `danhSach(page, size, sort, loai, q)`, `@Transactional(readOnly = true)`: `TRUONG_SAP_XEP = {mucDo, hetDemLuc}`, mặc định `mucDo,desc`, lấy `now` một lần, tính `conLaiGiay`, `sapBiChan` (AC-1 tới AC-5) |
| `auth.controller` | `DemIpController` (`/api/v1/ip-counters`) | `GET`, `@ChoPhep({ QUAN_TRI_VIEN })`, `TaiKhoanController.khongLuu`, message "Tra cứu IP đang đếm thành công" (AC-4, AC-6, AC-13) |
| frontend | `src/lib/chan-ip.ts` | Kiểu `DemIp`, đọc `che-do` từ URL (`docCheDo`), hằng sắp xếp mặc định của tab |
| frontend | `src/app/(app)/chan-ip/chan-ip-view.tsx` | Thành khung: tiêu đề, nút Tải lại, bộ lọc chung, `Tabs` theo `che-do` (AC-8) |
| frontend | `dang-chan-tab.tsx` (tách từ view hiện tại), `dang-dem-tab.tsx` (mới), `so-lan-dem.tsx` (ô Số lần: chữ, thanh mức, nhãn cảnh báo) | Mỗi tab giữ query, bảng, sắp xếp, phân trang riêng (AC-9 tới AC-12); giữ mỗi file dưới khoảng 200 dòng |
| frontend | `muc-chuc-nang.ts` | Chỉ đổi `moTa` của mục `/chan-ip` (AC-8) |

**State transitions** (một dòng bộ đếm, nhìn từ tính năng này; mọi chuyển đều do 0030, 0031 gây ra, tính năng này không đổi trạng thái nào):

```
Không có dòng / bộ đếm 0 / hết cửa sổ ──lượt mới──▶ Đang đếm (soLan 1)        [hiện ở tab Đang đếm]
Đang đếm ──lượt mới, chưa tới N──▶ Đang đếm (soLan + 1, hetDemLuc lùi lại)
Đang đếm ──lượt thứ N──▶ Đang chặn (soLan 0)                                [chuyển sang tab Đang chặn]
Đang đếm ──hoàn lượt (đăng nhập đúng)──▶ Đang đếm (soLan − 1, lanCuoi và hetDemLuc có thể lùi về mốc trước lượt đó)
                                          hoặc biến mất (soLan về 0, hay mốc cũ đã ra ngoài cửa sổ)
Đang chặn ──lượt thứ N là đăng nhập đúng, hoàn lượt──▶ Đang đếm (soLan N − 1, lanCuoi về mốc cũ)
Đang đếm ──tới hetDemLuc──▶ biến mất (bộ đếm hết hiệu lực, job dọn xóa sau)
Đang chặn ──hết chặn──▶ biến mất (soLan 0) tới lượt mới
```

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/ip-counters` | GET | `page`, `size`, `sort` (`mucDo\|hetDemLuc`, `,asc\|desc`), `loai` (opt, `DANG_NHAP\|QUEN_MAT_KHAU`), `q` (opt, tối đa 100) | `PageResponse<DemIpResponse>` | `@ChoPhep({ QUAN_TRI_VIEN })` | 400 `VALIDATION_FAILED`, 401 `UNAUTHENTICATED`, 403 `FORBIDDEN` |

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| Danh sách | `now` | bean `Clock`, lấy một lần mỗi request |
| Danh sách | ngưỡng và cửa sổ của mỗi loại | `GioiHanTheoLoai` ở service, truyền xuống `DemIpQuery` qua `GioiHanLoai`, vào SQL qua CTE `gh` |
| Danh sách | điều kiện cửa sổ | `het_dem_luc > now` (tương đương `lan_cuoi > now − T` của `CauGiuLuot`) |
| Danh sách | `loai` | hằng chuỗi trong nhánh `UNION ALL` |
| Danh sách | `khoaIp` | cột `khoa_ip` |
| Danh sách | `soLan` | cột `so_lan_sai` hoặc `so_yeu_cau` (đã lọc cửa sổ nên chính là số hiệu lực của `CauGiuLuot`) |
| Danh sách | `nguong` | `GioiHanTheoLoai.nguong(loai)` = `SO_LAN_SAI_TOI_DA` hoặc `SO_YEU_CAU_TOI_DA`, truyền vào SQL làm tham số |
| Danh sách | `lanCuoi` | cột `lan_sai_cuoi_luc` hoặc `lan_cuoi_luc` |
| Danh sách | `hetDemLuc` | `lanCuoi + T` tính trong SQL (để sắp xếp được) |
| Danh sách | `conLaiGiay` | `KhoaTamDangNhap.retryAfter(now, hetDemLuc)` |
| Danh sách | `sapBiChan` | `GioiHanTheoLoai.sapBiChan(soLan, nguong)` (AC-3) |
| Danh sách | thứ tự `mucDo` | `so_lan::numeric / nguong` trong SQL |
| Danh sách | khóa so khớp đúng khi `q` là IP | `KhoaIp.neuLaIp(q)` (0032 AC-3) |
| Trang | tab đang mở | tham số URL `che-do` |
| Trang | "{soLan} / {nguong}", độ rộng thanh | `soLan`, `nguong` của response |
| Trang | nhãn "Sắp bị chặn" | `sapBiChan` của response |
| Trang | "Còn lại" theo phút | `phutConLai(conLaiGiay)` |
| Trang | IP hiển thị, nhãn loại | `hienThiKhoaIp`, `NHAN_LOAI_CHAN_IP` của `chan-ip.ts` |

**Key invariants**:
- Định nghĩa "đang đếm" khớp đúng phép tính bộ đếm hiệu lực của `CauGiuLuot`; một dòng không bao giờ hiện ở cả hai tab cùng lúc với cùng `now`.
- Tính năng không ghi gì: không câu `UPDATE`, `DELETE` hay nhật ký nào.
- Ngưỡng, cửa sổ và luật 75% chỉ có một nguồn trong backend; frontend không chứa hằng số 20, 10, 15, 60 hay 0,75.

**Security model**:
- Chỉ `QUAN_TRI_VIEN`, như 0032; khóa IP không gắn với tòa nhà nên không đi qua `PhamViTruyCapService`.
- Khóa IP là dữ liệu cá nhân ở mức nhẹ: response `no-store`, `q` không log.
- Danh sách cho thấy IP nào đang bị dò nhưng không lộ định danh hay tài khoản bị thử (hai bảng không lưu điều đó).
- Không ghi nhật ký kiểm toán cho việc xem, nhất quán với `GET /ip-blocks`.

**Configuration required**: không có biến môi trường hay cấu hình mới.

**Critical test scenarios**:
- Happy path đăng nhập: IP A sai 12 lần thì có một dòng `DANG_NHAP` với `soLan` 12, `nguong` 20, `lanCuoi` là lần thứ 12, `hetDemLuc` là `lanCuoi + 15 phút`, `conLaiGiay` 900, `sapBiChan` false; sai thêm tới 15 thì `sapBiChan` true. Verifies **AC-1**, **AC-3**
- Quên mật khẩu: IP A gửi 7 yêu cầu thì `sapBiChan` false, 8 thì true, `nguong` 10, `hetDemLuc` là `lanCuoi + 60 phút`; cùng IP có lần sai đăng nhập thì có hai phần tử. Verifies **AC-1**, **AC-3**
- Loại trừ: IP bị chặn không hiện; tăng `MutableClock` qua `lanCuoi + T` thì dòng biến mất; đúng biên `lanCuoi + T` (không lớn hơn nghiêm ngặt) thì không hiện; hết chặn mà chưa có lượt mới thì không hiện; hết chặn rồi sai 1 lần thì hiện với `soLan` 1; hoàn lượt: sai 3 lần, đăng nhập đúng thì `soLan` 3 và `lanCuoi`, `hetDemLuc` vẫn là của lần sai thứ 3; sai 19, lần 20 đúng thì hiện `soLan` 19 với `lanCuoi` của lần sai thứ 19; dòng chèn tay `soLan` 25 vẫn hiện với `sapBiChan` true. Mọi mốc giờ trong test tròn micro giây. Verifies **AC-1**, **AC-2**
- Sắp xếp: `DANG_NHAP` 16/20 (0,8) đứng trước `QUEN_MAT_KHAU` 7/10 (0,7) ở mặc định; hai dòng cùng mức độ xếp theo `hetDemLuc` giảm dần; `sort=hetDemLuc,asc` đúng thứ tự; `sort=chanDen` trả 400; 25 dòng chia 2 trang ổn định; response có `Cache-Control: no-store`. Verifies **AC-4**
- Lọc: `loai`, `q` là IPv6 trong cùng `/64`, `q` có `%` hoặc `_`, `loai=ABC` cùng `size=0` cho hai lỗi theo thứ tự. Verifies **AC-5**
- Phân quyền: `BAN_QUAN_LY`, `KE_TOAN`, `CU_DAN` nhận 403, không đăng nhập nhận 401. Verifies **AC-6**
- Chỉ đọc: gọi danh sách không đổi giá trị cột nào của hai bảng và không có dòng nhật ký mới; test 0030, 0031, 0032 vẫn xanh. Verifies **AC-7**
- Frontend (Vitest): `che-do` lạ rơi về "Đang chặn"; về tab "Đang chặn" thì URL không còn `che-do`; đổi tab giữ `loai`, `q`, `size` và bỏ `page`, `sort`; mũi tên chỉ chuyển focus, Enter mới đổi tab; thanh mức kẹp 100% khi `soLan > nguong`; trang rỗng mà còn dòng thì lùi về trang cuối; bấm "Hết đếm lúc" ba lần thì về `mucDo,desc` và `aria-sort` nằm ở cột "Số lần"; bảng "Đang đếm" hiện "12 / 20", nhãn "Sắp bị chặn" chỉ khi có cờ, chữ đọc được "12 trên 20 lần"; bấm tiêu đề "Số lần" và "Hết đếm lúc" đổi `sort`; `sort=chanDen` trên URL ở tab "Đang đếm" gọi API với mặc định và URL giữ nguyên; trạng thái rỗng, lỗi; tab "Đang chặn" vẫn qua toàn bộ test của 0032. Verifies **AC-8** tới **AC-12**

## Build plan

Tracer Bullet: đường mỏng từ hai bảng tới tab trước, rồi làm dày luật ở backend, rồi làm dày giao diện, cuối cùng khóa hợp đồng API.

1. Đường mỏng: `DemIpQuery` (định nghĩa đang đếm, sắp xếp mặc định, phân trang), `DemIpResponse` (chưa có `sapBiChan` thật thì để false), `DemIpTraCuuService`, `DemIpController` với `@ChoPhep({ QUAN_TRI_VIEN })`, sinh lại kiểu API; frontend tách `dang-chan-tab.tsx` khỏi view, thêm `Tabs` theo `che-do` và `dang-dem-tab.tsx` với bảng chữ thường cùng các trạng thái tải, rỗng, lỗi. Integration test: IP đang đếm hiện ra, IP bị chặn không hiện, vai trò khác 403. Satisfies **AC-1**, **AC-2**, **AC-6**, **AC-8**, **AC-11**
2. Làm dày backend: `GioiHanTheoLoai`, `GioiHanLoai` và `sapBiChan`, danh sách trắng `mucDo`, `hetDemLuc` với map biểu thức và thứ tự phụ, tách `BoLocIpThamSo`, `BoLocChanIp`, `DieuKienBoLocIp` dùng chung với 0032 (test 0032 vẫn xanh), `Cache-Control: no-store`, các ca biên cửa sổ, kiểm chỉ đọc. Satisfies **AC-2**, **AC-3**, **AC-4**, **AC-5**, **AC-7**
3. Làm dày giao diện: `so-lan-dem.tsx` (chữ, thanh mức có kẹp, nhãn cảnh báo, chữ cho trình đọc màn hình), hai cột sắp xếp được, luật đổi tab trên URL và `activationMode="manual"`, `staleTime: 0`, lùi về trang cuối hợp lệ, dòng chú thích, `moTa` mới trong ma trận và mô tả tiêu đề trang, kiểm bàn phím. Satisfies **AC-8**, **AC-9**, **AC-10**, **AC-11**, **AC-12**
4. Khóa lại: mô tả OpenAPI, sinh lại `openapi.json` và `schema.d.ts`. Satisfies **AC-13**

## Consequences

**Positive**:
- Quản trị viên thấy một mạng tòa nhà đang dồn lần sai trước khi nó bị chặn, và biết lúc bộ đếm tự về 0 để trả lời cư dân.
- Không migration, không thư viện mới, không đổi hợp đồng của `GET /ip-blocks`; dùng lại `KhoaIp`, `TrangYeuCau`, `KhoaTamDangNhap.retryAfter`, bộ lọc và bộ thành phần bảng của 0032.
- Ngưỡng và cửa sổ gom về `GioiHanTheoLoai`, nên lần sau đổi ngưỡng chỉ sửa một chỗ cho cả hai danh sách.

**Negative / tradeoffs**:
- Chỉ xem, không can thiệp được: thấy một mạng sắp bị chặn thì Quản trị viên chỉ có thể chờ, hoặc gỡ sau khi nó đã bị chặn (0032).
- Không có thông báo đẩy: Quản trị viên phải tự mở tab mới thấy; số liệu cũ đi giữa hai lần tải.
- Danh sách cho thấy các IP đang bị dò, nhưng không cho biết dò tài khoản nào; điều tra sâu hơn vẫn phải qua nhật ký (`AUTH_DANG_NHAP_THAT_BAI` có IP người gọi).
- Câu SQL chép luật cửa sổ của `CauGiuLuot` (phép so sánh với `now − T`); nếu sau này đổi cách đếm (ví dụ cửa sổ cố định), phải sửa cả hai chỗ. Test biên ở AC-2 sẽ báo đỏ nếu lệch.
- Bộ lọc và ô tìm dùng chung cho hai tab, nên dòng chú thích và trạng thái rỗng phải nói rõ tab nào đang lọc.
- Ở bản demo Docker Desktop mọi người chung một IP, nên tab này thường chỉ có một dòng; giá trị thật chỉ thấy ở bản prod sau Caddy.

**Neutral**:
- Endpoint mới tách khỏi `/ip-blocks` vì phần tử có hình dạng khác; cùng tag OpenAPI "IP bị chặn".
- Thêm loại giới hạn thứ ba theo IP sau này phải sửa cả `ChanIpQuery` lẫn `DemIpQuery`, enum và frontend (đã nêu ở 0032).

## Follow-up

- [ ] Sau `/develop`: `/sync` tick dòng Follow-up "chế độ xem IP đang đếm" của 0032 và ghi chú dòng Negative "Danh sách không cho thấy mạng nào sắp bị chặn" là spec 0033 đã làm; cập nhật `frontend/src/app/(app)/chan-ip/AGENTS.md` cho hai tab.
- [ ] Nếu Quản trị viên cần can thiệp trước khi chặn (xóa bộ đếm của một mạng tin cậy), cân nhắc qua `/architect`: cần nhật ký riêng và luật chống lạm dụng.
- [ ] Nếu cần biết ngay khi một mạng sắp bị chặn mà không mở trang, cân nhắc cảnh báo chủ động (email hoặc thông báo trong app) qua `/architect`.
