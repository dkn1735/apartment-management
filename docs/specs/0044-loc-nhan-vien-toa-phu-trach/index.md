# 0044. Lọc nhân viên theo tòa phụ trách trên `/tai-khoan`: ô lọc riêng cho Admin đọc `phan_cong_toa_nha`, kèm cột "Tòa phụ trách"

**Date**: 2026-12-22
**Status**: Accepted

Lịch sử quyết định (Context, Options considered, Rationale) ở [rationale.md](rationale.md).

## Summary

Ô "Tòa" trên `/tai-khoan` chỉ lọc cư dân theo hồ sơ cư trú (spec 0042, 0043), nên Admin chưa tìm được nhân viên theo tòa họ được phân công (spec 0022). Spec này thêm vào `GET /api/v1/accounts` hai tham số mới, `maToaNhaPhuTrach` và `chuaPhanCongToa`, và thêm trên giao diện của Admin một ô lọc riêng "Tòa phụ trách" cùng một cột "Tòa phụ trách". Ô "Tòa" cũ giữ nguyên nghĩa, các bộ lọc ghép với nhau bằng VÀ như hiện nay. Không có migration (thay đổi cấu trúc DB), không có quyền ghi mới, không có endpoint mới.

## Requirements

**User stories**:
- Là Admin, tôi muốn chọn một tòa trong ô "Tòa phụ trách" để xem những nhân viên (BQL, kỹ thuật, bảo vệ) đang được phân công ở tòa đó.
- Là Admin, tôi muốn lọc ra nhân viên có vai trò theo tòa nhưng chưa được gán tòa nào, để gán cho họ trước khi họ cần làm việc.
- Là Admin, tôi muốn thấy ngay trong bảng mỗi nhân viên phụ trách những tòa nào, nhất là người được gán nhiều tòa.
- Là Admin, tôi muốn ô "Tòa" theo hồ sơ cư trú vẫn giữ đúng nghĩa cũ, để không nhầm hai cách lọc.

**Thuật ngữ** (dùng trong mọi AC):
- *Vai trò theo tòa*: `BAN_QUAN_LY`, `KY_THUAT`, `BAO_VE` (`PhamViTinhToan.THEO_TOA`, spec 0022).
- *Phân công*: một dòng `phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha)`. Bảng không có ngày kết thúc: gỡ phân công là xóa dòng, mất hết vai trò theo tòa thì xóa hết dòng (`PhanCongToaNhaService.goHetKhiMatVaiTro`, spec 0022 AC-11). Vì vậy mọi dòng đang có đều là phân công còn hiệu lực, và không có khái niệm "phân công đã kết thúc".
- *Chưa được gán tòa*: tài khoản có ít nhất một vai trò theo tòa và không có dòng phân công nào.

**Acceptance criteria**:
- **AC-1**: `GET /api/v1/accounts` nhận tham số không bắt buộc `maToaNhaPhuTrach`. Giá trị được cắt khoảng trắng hai đầu; rỗng hoặc chỉ có khoảng trắng thì không lọc. Có giá trị thì chỉ trả tài khoản có dòng `phan_cong_toa_nha` với `ma_toa_nha` bằng đúng giá trị đó (phân biệt hoa thường, giống `maToaNha` của spec 0042 AC-7). Server không kiểm mã có trong `toa_nha` hay không: mã không tồn tại cho trang rỗng (200, `totalElements` 0), không 400, không 404. Nhân viên được gán nhiều tòa hiện khi lọc theo bất kỳ tòa nào trong số đó, và chỉ một lần trong danh sách.
- **AC-2**: `GET /api/v1/accounts` nhận tham số không bắt buộc `chuaPhanCongToa`. `true` thì chỉ trả tài khoản *chưa được gán tòa*; vắng, rỗng hoặc `false` thì không lọc; giá trị khác thì 400 `VALIDATION_ERROR` với lỗi trường `chuaPhanCongToa`, "Giá trị lọc không hợp lệ". Gửi `chuaPhanCongToa=true` cùng `maToaNhaPhuTrach` khác rỗng thì 400 với lỗi trường `chuaPhanCongToa`, "Không lọc cùng lúc theo tòa phụ trách và theo chưa được gán tòa". Hai lỗi này đứng sau mọi lỗi trường hiện có trong danh sách lỗi, kể cả lỗi của `chuaCoHoSo`; mỗi tham số được kiểm độc lập, nên gửi sai cả `chuaCoHoSo` lẫn `chuaPhanCongToa` thì nhận cả hai lỗi theo thứ tự đó. Hai tham số mới không loại trừ với `maToaNha` hay `chuaCoHoSo`: mọi tổ hợp giữa cặp cũ và cặp mới đều hợp lệ (luật loại trừ `maToaNha` với `chuaCoHoSo` của spec 0042 giữ nguyên).
- **AC-3**: Hai bộ lọc mới ghép với mọi bộ lọc khác bằng VÀ, kể cả `maToaNha`, `chuaCoHoSo`, `vaiTro`, `trangThai`, `q`. Phạm vi của người gọi theo spec 0042 giữ nguyên và áp trước. Không có nhánh riêng theo vai trò người gọi: người không có `QUAN_TRI_VIEN` (BQL, BQT, kế toán) vẫn gửi được hai tham số, và vì họ chỉ thấy cư dân thuần (không có vai trò theo tòa, không có phân công) nên kết quả tự nhiên là trang rỗng, không 403, không 404. Luật 404 của `maToaNha` ngoài phạm vi (spec 0042) giữ nguyên.
- **AC-4**: Mỗi phần tử `TaiKhoanTomTat` trong `GET /api/v1/accounts` có thêm hai trường bắt buộc. Thứ nhất, `chuaGanToa: boolean`, là `true` khi và chỉ khi tài khoản *chưa được gán tòa* (cùng luật với `chuaPhanCongToa=true` của AC-2, server tính, frontend không tự suy). Thứ hai, `toaNhaPhuTrach: ToaNhaTomTat[]`, là các tòa của mọi dòng phân công của tài khoản, sắp theo `ten_toa_nha` tăng dần (collation `vi-VN-x-icu` của cột) rồi `ma_toa_nha`, không lặp. Không có phân công thì là mảng rỗng (không bao giờ `null`). Trường được điền cho mọi người gọi; với BQL nó luôn rỗng vì họ chỉ thấy cư dân thuần. Cả trang đọc bằng một truy vấn theo lô, không truy vấn theo từng dòng.
- **AC-5**: Ngoài AC-1 tới AC-4, backend không đổi gì: annotation phân quyền của `GET /api/v1/accounts`, `GET /api/v1/accounts/{maNguoiDung}` (không thêm trường), `GET` và `PUT /api/v1/accounts/{maNguoiDung}/buildings` (spec 0022), `GET /api/v1/accounts/building-options` (spec 0043) đều giữ nguyên. Không có quyền ghi mới, không có endpoint mới, không có migration. `frontend/src/lib/phan-quyen/muc-chuc-nang.ts` không đổi. `PhanQuyenCoverageTest` vẫn xanh.
- **AC-6**: Trên `/tai-khoan`, người có `QUAN_TRI_VIEN` thấy ô chọn có nhãn "Tòa phụ trách", nằm ngay sau ô "Tòa" và trước ô "Trạng thái". Các lựa chọn theo thứ tự: "Tất cả", từng tòa theo đúng thứ tự `GET /api/v1/accounts/building-options` trả (nhãn `tenToaNha`, giá trị `maToaNha`), lựa chọn tạm của AC-8 nếu có, cuối cùng là "Chưa được gán tòa". Chọn tòa thì ghi `maToaNhaPhuTrach` lên URL; chọn "Chưa được gán tòa" thì ghi `chuaPhanCongToa=true`; chọn "Tất cả" thì xóa cả hai. Mỗi lần đổi đều về trang 1 và thêm một mục lịch sử, như ô "Tòa" (spec 0043 AC-4). Nút "Xóa bộ lọc" xóa cả hai tham số mới cùng các tham số cũ. Người không có `QUAN_TRI_VIEN` không thấy ô này. Khi `useHoSo` chưa tải xong, ô chưa hiện với bất kỳ ai, giống ô "Tòa" và ô "Vai trò".
- **AC-7**: Ngay dưới ô "Tòa phụ trách" có dòng gợi ý "Theo phân công của nhân viên", gắn vào ô chọn bằng `aria-describedby` (prop `goiY` của `ChonLoc`, spec 0043).
- **AC-8**: Nếu URL có `maToaNhaPhuTrach` khác rỗng, không có `chuaPhanCongToa=true`, và giá trị đó không bằng đúng (phân biệt hoa thường) `maToaNha` của tòa nào trong danh sách, thì ô thêm một lựa chọn tạm mang giá trị đó, đặt ngay sau các tòa. Khi danh sách tòa đã tải xong, nhãn là `<mã> (không có trong danh sách)`; khi đang tải hoặc tải lỗi, nhãn chỉ là `<mã>`. Có `chuaPhanCongToa=true` thì ô hiện "Chưa được gán tòa" và không thêm lựa chọn tạm (API trả 400 khi gửi cả hai, AC-2). Danh sách tài khoản hiện trạng thái rỗng như mọi lần lọc không ra kết quả.
- **AC-9**: Ô "Tòa phụ trách" và ô "Tòa" của Admin dùng chung một query (`LUA_CHON_TOA_QUERY_KEY`), nên mở trang chỉ gọi `GET /api/v1/accounts/building-options` một lần cho cả hai ô. Khi query đang tải hoặc lỗi, ô vẫn hiện với "Tất cả", "Chưa được gán tòa" và lựa chọn tạm nếu có; danh sách tài khoản vẫn tải và hiện bình thường, không có thông báo lỗi riêng cho ô lọc (giống spec 0043 AC-7).
- **AC-10**: Với người có `QUAN_TRI_VIEN`, bảng có thêm cột "Tòa phụ trách" ngay sau cột "Tòa". Nội dung ô: có phân công thì tên các tòa theo thứ tự server trả, cách nhau ", "; không có phân công và `chuaGanToa` là `true` thì "Chưa được gán"; còn lại thì `—` (hằng `EMPTY_VALUE` đang dùng). Người không có `QUAN_TRI_VIEN` không thấy cột này; khi `useHoSo` chưa tải xong, cột chưa hiện.
- **AC-11**: Ô lọc và cột mới đạt WCAG AA: ô mở, chọn và đóng được hoàn toàn bằng bàn phím, focus nhìn thấy được, có nhãn bằng `<Label htmlFor>`, dòng gợi ý đủ tương phản (`text-muted-foreground`), tiêu đề cột là phần tử tiêu đề bảng như các cột khác.
- **AC-12**: `docs/api/openapi.json` có hai tham số mới của `GET /api/v1/accounts` và hai trường bắt buộc `chuaGanToa`, `toaNhaPhuTrach` của `TaiKhoanTomTat` (vẫn chỉ một schema `ToaNhaTomTat`); kiểu frontend sinh lại bằng `pnpm gen:api`; CI không lệch.

## Decision

**Chosen option**: Option 1: ô lọc riêng "Tòa phụ trách" với tham số riêng trên `GET /api/v1/accounts`, kèm cột "Tòa phụ trách" cho Admin.

Thêm `maToaNhaPhuTrach` và `chuaPhanCongToa` vào bộ lọc tài khoản hiện có, đọc thẳng `phan_cong_toa_nha` trong phân hệ `auth`, và thêm vào `TaiKhoanTomTat` danh sách tòa phụ trách cùng cờ `chuaGanToa` do server tính; ô "Tòa" theo hồ sơ cư trú không đổi nghĩa.

Các quyết định nhỏ đi kèm (người dùng đã chọn hoặc mình chốt, lý do ở [rationale.md](rationale.md)):
- Người không phải Admin gửi tham số mới: trả kết quả lọc tự nhiên (luôn rỗng), không thêm luật theo vai trò.
- Chọn cả ô "Tòa" và ô "Tòa phụ trách": ghép VÀ như mọi bộ lọc.
- Có lựa chọn "Chưa được gán tòa", lên URL bằng `chuaPhanCongToa=true` (mình chốt tên và dạng: đối xứng với `chuaCoHoSo`; phương án sau là một giá trị đặc biệt trong `maToaNhaPhuTrach`, bỏ vì trộn mã thật với cờ).
- Danh sách tòa dùng lại `building-options` của spec 0043.
- Cột "Tòa phụ trách" riêng, sắp theo tên tòa.
- Luật SQL "tòa phụ trách" nằm ở một lớp mới `auth.repository.ToaPhuTrachQuery`, giống `ToaCuDanQuery` cho tòa cư trú (mình chốt: một nơi duy nhất viết luật, và giữ `PhanCongToaNhaRepository` lo việc ghi; phương án sau là thêm vào `PhanCongToaNhaRepository`, bỏ vì trộn đọc lọc danh sách với ghi phân công).

## Feature design

**Data model sketch**: không đổi schema. Đọc `phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha)` (khóa chính hai cột, V25), `toa_nha (ma_toa_nha, ten_toa_nha)`, và ba bảng vai trò theo tòa `nhan_vien_bql`, `nhan_vien_ky_thuat`, `nhan_vien_bao_ve` (tên lấy qua `BangVaiTro.cua(vaiTro).bang()`). Lọc theo tòa dùng index `idx_phan_cong_toa_nha_ma_toa_nha` sẵn có; đọc theo lô dùng khóa chính (cột đầu là `ma_nguoi_dung`).

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/accounts` | GET | như cũ, thêm `maToaNhaPhuTrach` (string, tùy chọn), `chuaPhanCongToa` (`true`/`false`, tùy chọn) | `ApiResponse<PageResponse<TaiKhoanTomTat>>`, mỗi phần tử thêm `chuaGanToa: boolean` và `toaNhaPhuTrach: ToaNhaTomTat[]` (đều bắt buộc) | không đổi | như cũ, thêm 400 `VALIDATION_ERROR` trường `chuaPhanCongToa` |
| `/api/v1/accounts/building-options` | GET | không đổi (spec 0043) | không đổi | không đổi (`QUAN_TRI_VIEN`) | không đổi |
| `/api/v1/accounts/{maNguoiDung}` | GET | không đổi | không đổi (không thêm trường) | không đổi | không đổi |

**Thành phần**:
- `auth.repository.ToaPhuTrachQuery` (mới), cùng khuôn với `ToaCuDanQuery`:
  - `static String coPhuTrach(String thamSo)`: `EXISTS (SELECT 1 FROM phan_cong_toa_nha pc WHERE pc.ma_nguoi_dung = n.ma_nguoi_dung AND pc.ma_toa_nha = :<thamSo>)`.
  - `static String chuaPhanCong()`: dạng câu `((EXISTS (SELECT 1 FROM nhan_vien_bql x WHERE x.ma_nguoi_dung = n.ma_nguoi_dung) OR EXISTS (... nhan_vien_ky_thuat ...) OR EXISTS (... nhan_vien_bao_ve ...)) AND NOT EXISTS (SELECT 1 FROM phan_cong_toa_nha pc WHERE pc.ma_nguoi_dung = n.ma_nguoi_dung))`. Tên bảng không viết tay: duyệt `PhamViTinhToan.THEO_TOA` (một `EnumSet`, nên đã theo thứ tự enum) và lấy `BangVaiTro.cua(vaiTro).bang()`; cả ba bảng đều khớp theo cột `ma_nguoi_dung`, giống điều kiện `vaiTro` sẵn có trong `DieuKien.tu`. Dựng chuỗi một lần thành hằng `static final`.
  - `Map<String, List<ToaNhaTomTat>> toaCua(Collection<String> maNguoiDung)`: một truy vấn `phan_cong_toa_nha JOIN toa_nha ... WHERE pc.ma_nguoi_dung IN (:ma) ORDER BY pc.ma_nguoi_dung, tn.ten_toa_nha, tn.ma_toa_nha`; mọi mã đầu vào đều có khóa trong map (danh sách rỗng khi không có); đầu vào rỗng thì không truy vấn.
- `TaiKhoanQuery.BoLocTaiKhoan`: thêm `String maToaNhaPhuTrach` (null là không lọc) và `boolean chuaPhanCongToa`; `DieuKien.tu` thêm hai điều kiện qua `ToaPhuTrachQuery`, tham số bind `toaPhuTrach`.
- `TaiKhoanTraCuuService.danhSach`: nhận thêm hai tham số `String maToaNhaPhuTrach, String chuaPhanCongToa`, đặt ngay sau `chuaCoHoSo` (giữ kiểu truyền theo vị trí như hiện nay; nơi gọi phải sửa là `TaiKhoanController.danhSach` và các test gọi thẳng service); kiểm theo AC-2 ngay sau khối `chuaCoHoSo`, độc lập với khối đó; không có kiểm phạm vi cho `maToaNhaPhuTrach` (AC-3); gọi `toaPhuTrach.toaCua(maTrang)` cạnh `toaCuDan.toaCua(maTrang)`; tính `chuaGanToa` cho từng dòng bằng `vaiTroTheoMa` đã đọc (có phần tử trong `PhamViTinhToan.THEO_TOA`) và `toaNhaPhuTrach` rỗng, không thêm truy vấn; sửa javadoc "Tối đa ba truy vấn" thành đúng số hiện tại (đếm, trang, tòa cư trú, vai trò, tòa phụ trách: năm truy vấn).
- `TaiKhoanController.danhSach`: thêm hai `@RequestParam(required = false) String` với `@Parameter` mô tả ("Chỉ nhân viên đang được phân công ở tòa này (spec 0044)", "true: chỉ nhân viên có vai trò theo tòa mà chưa được gán tòa nào; không dùng cùng maToaNhaPhuTrach").
- `auth.dto.TaiKhoanTomTat`: thêm `@Schema(requiredMode = REQUIRED) boolean chuaGanToa` và `@Schema(requiredMode = REQUIRED) List<ToaNhaTomTat> toaNhaPhuTrach` ở cuối record. Các chỗ dựng hoặc dùng record đã biết: `TaiKhoanTraCuuService.danhSach` (nơi dựng duy nhất trong code chính), `TaiKhoanTraCuuToaTest` ở backend, fixture trong `frontend/src/app/(app)/tai-khoan/tai-khoan-view.test.tsx`. Khi build, grep lại `TaiKhoanTomTat(` trong `backend/src/test` và `TaiKhoanTomTat` trong `frontend/src` để không sót.
- `frontend/src/lib/tai-khoan.ts`: thêm `hienToaPhuTrach(toaNhaPhuTrach, chuaGanToa)` theo AC-10 (frontend không giữ danh sách vai trò theo tòa) và hằng `LOC_CHUA_PHAN_CONG = "CHUA_PHAN_CONG"` (giá trị của lựa chọn trong ô, không bao giờ lên URL, giống `LOC_CHUA_CO_HO_SO`).
- `frontend/src/app/(app)/tai-khoan/tai-khoan-view.tsx`: `docBoLoc` đọc thêm hai tham số; ô "Tòa phụ trách" chỉ khi `laAdmin`, lấy tòa từ `toaNhaAdmin` (query sẵn có); cột "Tòa phụ trách" thêm vào danh sách cột khi `laAdmin` (danh sách cột dựng trong `useMemo` theo `laAdmin`). File đang 295 dòng: tách phần ô lọc (các ô `ChonLoc`, cách dựng lựa chọn và lựa chọn tạm) ra một component riêng, ví dụ `bo-loc-tai-khoan.tsx` cạnh view, để mỗi file gọn và một trách nhiệm. Hàm dựng lựa chọn tòa kèm lựa chọn tạm (spec 0043 AC-6) dùng chung cho cả hai ô, nhận lựa chọn đặc biệt cuối cùng làm tham số.

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| `GET /accounts`, lọc theo tòa | tài khoản khớp | tham số `maToaNhaPhuTrach` (đã cắt khoảng trắng) so với `phan_cong_toa_nha.ma_toa_nha` |
| `GET /accounts`, lọc chưa gán | tài khoản khớp | tham số `chuaPhanCongToa=true`; vai trò theo tòa từ `PhamViTinhToan.THEO_TOA` qua `BangVaiTro`; không có dòng `phan_cong_toa_nha` |
| `GET /accounts`, phạm vi | tập tài khoản được xét | không đổi: `TaiKhoanPhamViService.chiCuDanThuan` và `phamViToa` (spec 0042) |
| `GET /accounts` | `toaNhaPhuTrach[].maToaNha`, `tenToaNha` | `phan_cong_toa_nha.ma_toa_nha` nối `toa_nha.ten_toa_nha`, qua `ToaPhuTrachQuery.toaCua` |
| `GET /accounts` | thứ tự `toaNhaPhuTrach` | `ORDER BY ten_toa_nha` (collation cột, V2) rồi `ma_toa_nha` |
| `GET /accounts` | `chuaGanToa` | dẫn xuất trong service: vai trò của dòng (`vaiTroTheoMa`, đã đọc) có phần tử trong `PhamViTinhToan.THEO_TOA`, và `toaNhaPhuTrach` của dòng rỗng |
| `GET /accounts` | lỗi trường | hằng chuỗi trong AC-2, tên trường `chuaPhanCongToa` |
| Giao diện, có ô và cột mới không | là Admin, đã biết vai trò | `useHoSo().data` khác `undefined` và `vaiTro` có `QUAN_TRI_VIEN` (`laAdmin` sẵn có) |
| Giao diện, lựa chọn tòa | danh sách và thứ tự | query `LUA_CHON_TOA_QUERY_KEY` (`GET /accounts/building-options`, spec 0043), dùng chung với ô "Tòa" |
| Giao diện, giá trị ô | đang chọn gì | `chuaPhanCongToa === "true"` thì `LOC_CHUA_PHAN_CONG`, không thì `maToaNhaPhuTrach` trên URL, không có thì "Tất cả" |
| Giao diện, lựa chọn tạm | có hiện không, nhãn | `maToaNhaPhuTrach` trên URL, không có `chuaPhanCongToa=true`, không bằng đúng mã nào; hậu tố khi query tòa `isSuccess` |
| Giao diện, dòng gợi ý | chữ | hằng "Theo phân công của nhân viên" |
| Giao diện, ô của cột | chữ hiển thị | `toaNhaPhuTrach` và `chuaGanToa` của dòng, qua `hienToaPhuTrach` |

**Key invariants**:
- Ô "Tòa" và tham số `maToaNha`, `chuaCoHoSo` giữ đúng nghĩa của spec 0042, 0043; không chỗ nào trộn hồ sơ cư trú với phân công.
- Luật "chưa được gán tòa" chỉ có ở backend và chỉ dựa vào `PhamViTinhToan.THEO_TOA`: bộ lọc (`ToaPhuTrachQuery.chuaPhanCong`) và trường `chuaGanToa` luôn cho cùng kết quả cho cùng một tài khoản.
- Dựa vào bất biến của spec 0022 AC-11: dòng phân công chỉ tồn tại khi tài khoản còn vai trò theo tòa. Đã kiểm trong code: đường gỡ vai trò duy nhất là `VaiTroTaiKhoanService` gọi `TaiKhoanGhi.xoaVaiTro` rồi `PhanCongToaNhaService.goHetKhiMatVaiTro` trong cùng transaction. Vì vậy lọc theo tòa không thêm join kiểm vai trò; ai thêm đường gỡ vai trò mới phải gọi `goHetKhiMatVaiTro`.
- Bộ lọc mới không mở rộng tập tài khoản người gọi thấy được; nó chỉ thu hẹp trong phạm vi sẵn có.
- Ô lọc luôn phản ánh đúng URL.

**Security model**:
- Phân quyền của `GET /api/v1/accounts` không đổi; tham số mới chỉ thu hẹp kết quả trong phạm vi người gọi (spec 0042), nên không lộ thêm tài khoản nào. BQL gửi tham số mới chỉ nhận trang rỗng.
- Trường `toaNhaPhuTrach` chỉ chứa mã và tên tòa, không có dữ liệu cá nhân; Admin vốn đã thấy nó qua `GET /accounts/{ma}/buildings` (spec 0022).
- Không có quyền ghi mới, không có trang hay menu mới, không ghi nhật ký kiểm toán (chỉ đọc). Không kích hoạt quy chuẩn tuân thủ nào.

**Critical test scenarios**:
- Lọc theo tòa, API (Testcontainers, DB trống): tạo tòa A, B; nhân viên BQL gán A, kỹ thuật gán A và B, bảo vệ gán B, một BQL chưa gán, một cư dân ở tòa A. Admin lọc `maToaNhaPhuTrach=A` thì ra đúng BQL gán A và kỹ thuật (mỗi người một lần), không có cư dân tòa A; lọc `B` ra kỹ thuật và bảo vệ; lọc `a` (chữ thường) và `ZZ` ra trang rỗng; giá trị chỉ có khoảng trắng thì không lọc, verifies **AC-1**.
- Chưa gán, API: `chuaPhanCongToa=true` ra đúng BQL chưa gán, không có cư dân, kế toán hay Admin không có vai trò theo tòa; `false` và rỗng không lọc; `yes` cho 400 trường `chuaPhanCongToa`; `maToaNhaPhuTrach=A&chuaPhanCongToa=true` cho 400 đúng thông báo; gửi kèm lỗi `vaiTro` thì lỗi `chuaPhanCongToa` đứng sau; `chuaCoHoSo=x&chuaPhanCongToa=y` cho hai lỗi theo thứ tự `chuaCoHoSo` rồi `chuaPhanCongToa`; `chuaCoHoSo=true&chuaPhanCongToa=true` và `maToaNha=A&maToaNhaPhuTrach=A` đều 200, verifies **AC-2**.
- Kết hợp và phạm vi: `maToaNhaPhuTrach=A&vaiTro=KY_THUAT` chỉ ra kỹ thuật; người vừa có hồ sơ cư trú ở B vừa là BQL gán A ra khi `maToaNha=B&maToaNhaPhuTrach=A`, không ra khi `maToaNha=A&maToaNhaPhuTrach=A`; BQL tòa A gửi `maToaNhaPhuTrach=A` và `chuaPhanCongToa=true` đều nhận 200 trang rỗng; BQL gửi `maToaNha` ngoài phạm vi vẫn 404 như cũ; tài khoản đích vừa có `QUAN_TRI_VIEN` vừa có `BAN_QUAN_LY` và được gán A thì ra khi Admin lọc `maToaNhaPhuTrach=A`, không ra khi `chuaPhanCongToa=true`; gỡ vai trò theo tòa cuối cùng của kỹ thuật (qua API gỡ vai trò) thì người đó không còn ra khi lọc theo A hay B, verifies **AC-3**.
- Trường mới: kỹ thuật gán hai tòa có tên sắp khác thứ tự mã (ví dụ mã `A` tên "Tòa Bình Minh", mã `B` tên "Tòa Ánh Dương") nhận `toaNhaPhuTrach` theo thứ tự tên; người chưa gán và cư dân nhận `[]`; `chuaGanToa` là `true` với BQL chưa gán, `false` với kỹ thuật đã gán, với cư dân, kế toán và Admin không có vai trò theo tòa, và `true` với tài khoản Admin kiêm BQL chưa gán; một trang 20 dòng chỉ thêm một truy vấn đọc phân công, verifies **AC-4**.
- Không hồi quy: test hiện có của `/accounts` (spec 0008, 0042), `/accounts/{ma}`, `/accounts/{ma}/buildings`, `/accounts/building-options` chạy lại không sửa assert (ngoài việc dựng `TaiKhoanTomTat` có trường mới); `PhanQuyenCoverageTest` xanh, verifies **AC-5**.
- Giao diện Admin (Vitest + Testing Library): ô "Tòa phụ trách" hiện sau ô "Tòa" với lựa chọn đúng thứ tự; chọn tòa ghi `maToaNhaPhuTrach` và bỏ `page`; chọn "Chưa được gán tòa" ghi `chuaPhanCongToa=true`; "Tất cả" và "Xóa bộ lọc" xóa cả hai; dòng gợi ý gắn bằng `aria-describedby`; BQL không có ô; khi `useHoSo` chưa có dữ liệu thì ô chưa hiện, verifies **AC-6**, **AC-7**.
- Giao diện, mã lạ: `?maToaNhaPhuTrach=ZZ` hiện "ZZ (không có trong danh sách)", lúc query tòa đang chờ chỉ là "ZZ"; `?maToaNhaPhuTrach=ZZ&chuaPhanCongToa=true` hiện "Chưa được gán tòa" và không có lựa chọn tạm, verifies **AC-8**.
- Giao diện, dùng chung query: mở trang với Admin chỉ có một lần gọi `building-options`; query lỗi thì ô vẫn có "Tất cả" và "Chưa được gán tòa", danh sách tài khoản vẫn hiện, verifies **AC-9**.
- Giao diện, cột: Admin thấy cột "Tòa phụ trách" sau cột "Tòa" với ba trường hợp nội dung (tên tòa nối ", ", "Chưa được gán", `—`); BQL không có cột; unit test `hienToaPhuTrach` cho ba trường hợp (có tòa, `chuaGanToa` đúng, còn lại), verifies **AC-10**.
- Bàn phím và tương phản: Tab tới ô, Enter hoặc Space để mở, mũi tên để chọn, Escape để đóng; kiểm focus và tương phản trên trình duyệt, verifies **AC-11**.
- OpenAPI: `mvnw verify` sinh lại `openapi.json` có hai tham số và trường bắt buộc mới, vẫn đúng một schema `ToaNhaTomTat`; `pnpm gen:api && pnpm typecheck` xanh, verifies **AC-12**.

## Build plan

Theo Tracer Bullet: lát đầu dựng một đường thật mỏng từ SQL tới API tới ô lọc trên giao diện (lọc theo một tòa), các lát sau làm dày đường đó (lựa chọn "Chưa được gán tòa", rồi cột hiển thị). Mỗi lát chạy được và có test riêng.

1. **Lát 1: lọc theo một tòa, xuyên suốt.** Backend: `ToaPhuTrachQuery.coPhuTrach`; trường `maToaNhaPhuTrach` trong `BoLocTaiKhoan` và `DieuKien.tu`; tham số ở `TaiKhoanTraCuuService` và `TaiKhoanController`; test tích hợp lọc theo tòa, nhiều tòa, mã lạ, phân biệt hoa thường, kết hợp với `maToaNha` và `vaiTro`, BQL nhận trang rỗng; `mvnw verify` cập nhật `openapi.json`. Frontend: `pnpm gen:api`; tách component ô lọc khỏi `tai-khoan-view.tsx`; hàm dựng lựa chọn tòa dùng chung; ô "Tòa phụ trách" chỉ cho Admin với các tòa, lựa chọn tạm và dòng gợi ý, dùng chung query `building-options`; `docBoLoc` và "Xóa bộ lọc"; test Vitest, satisfies **AC-1**, **AC-3**, **AC-5**, **AC-6**, **AC-7**, **AC-8**, **AC-9**, **AC-12**.
2. **Lát 2: "Chưa được gán tòa", xuyên suốt.** Backend: `ToaPhuTrachQuery.chuaPhanCong`; trường `chuaPhanCongToa`; kiểm giá trị và loại trừ với `maToaNhaPhuTrach` theo AC-2; test tích hợp; `mvnw verify`. Frontend: `pnpm gen:api`; `LOC_CHUA_PHAN_CONG`; lựa chọn cuối "Chưa được gán tòa" ghi `chuaPhanCongToa=true`; lựa chọn tạm không hiện khi có cờ; test Vitest, satisfies **AC-2**, **AC-3**, **AC-6**, **AC-8**, **AC-9**, **AC-12**.
3. **Lát 3: cột "Tòa phụ trách", xuyên suốt.** Backend: `ToaPhuTrachQuery.toaCua`; trường `chuaGanToa` và `toaNhaPhuTrach` trong `TaiKhoanTomTat`; sửa các chỗ dựng record đã liệt kê; test thứ tự tên, mảng rỗng, `chuaGanToa`, một truy vấn theo lô; `mvnw verify`. Frontend: `pnpm gen:api`; `hienToaPhuTrach` và unit test; cột chỉ cho Admin dựng theo `laAdmin`; sửa fixture `TaiKhoanTomTat` trong test cũ; kiểm bàn phím và tương phản trên trình duyệt cho cả ô và cột, satisfies **AC-4**, **AC-5**, **AC-10**, **AC-11**, **AC-12**.

## Consequences

**Positive**:
- Admin tìm nhân viên theo tòa phụ trách và tìm nhân viên quên gán tòa ngay trên `/tai-khoan`, không phải mở từng trang chi tiết.
- Ô "Tòa" cũ không đổi nghĩa; URL và test cũ của spec 0042, 0043 giữ nguyên.
- Luật "tòa phụ trách" nằm ở một lớp, cạnh luật "tòa cư trú", dễ tìm khi sửa.
- Không endpoint mới, không migration; dùng lại danh sách tòa và query sẵn có.

**Negative / tradeoffs**:
- Trang có hai ô tòa nằm cạnh nhau; nhãn và dòng gợi ý giảm nhầm lẫn nhưng không xóa hết.
- Ghép VÀ giữa hai ô tòa thường cho trang rỗng; người dùng phải tự hiểu là chọn cả hai thì thu hẹp rất mạnh.
- Bảng của Admin thêm một cột, rộng hơn trên màn hình nhỏ (bảng đã có bảy cột).
- `GET /accounts` thêm một truy vấn cho mỗi trang, và `TaiKhoanTomTat` thêm trường bắt buộc nên mọi chỗ dựng record và fixture frontend phải sửa một lần.
- `TaiKhoanTomTat` thêm hai trường; `chuaGanToa` chỉ có nghĩa với Admin nhưng vẫn được gửi cho mọi người gọi (với BQL luôn `false`).
- Lọc theo tòa dựa vào bất biến dọn phân công khi gỡ vai trò; một đường gỡ vai trò mới quên gọi `goHetKhiMatVaiTro` sẽ để lại dòng thừa và người đó vẫn hiện theo tòa.
- Hai danh sách tòa trong cùng một dòng sắp khác nhau: `toaNha` (cư trú) theo mã như cũ, `toaNhaPhuTrach` theo tên.

**Neutral**:
- Không migration, không biến môi trường, không đổi seed. Seed có sẵn phân công nhờ V25 nên dễ thử trên giao diện.

## Follow-up

- [ ] Đánh dấu xong mục Follow-up "bộ lọc riêng `maToaNhaPhuTrach`" của spec 0043 khi tính năng này `done`.
- [x] Nếu sau này cần, cân nhắc sắp `toaNha` (tòa cư trú) theo tên cho đồng bộ với `toaNhaPhuTrach`; ngoài phạm vi spec này vì đổi thứ tự của API đã có. Đã xử lý ở [spec 0045](../0045-sap-toa-cu-tru-theo-ten.md).
- [ ] Nếu bảng của Admin quá rộng trên màn hình nhỏ, cân nhắc cho người dùng ẩn hoặc hiện cột.

## Rationale

Lý do và các phương án đã cân nhắc: xem [rationale.md](rationale.md).
