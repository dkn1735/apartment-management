# 0043. Ô lọc Tòa cho Admin trên `/tai-khoan`: danh sách tòa qua một endpoint chỉ dành cho Admin trong phân hệ `auth`

**Date**: 2026-12-22
**Status**: In Progress

Lịch sử quyết định (Context, Options considered, Rationale) ở [rationale.md](rationale.md).

## Summary

Spec 0042 cho Admin lọc tài khoản theo tòa trên API, nhưng trên giao diện chỉ BQL có ô lọc Tòa, vì danh sách tòa đến từ `GET /api/v1/buildings` mà Admin không gọi được. Spec này thêm một endpoint đọc nhỏ chỉ cho Admin, `GET /api/v1/accounts/building-options`, trả mọi tòa (mã và tên) để điền ô lọc. Phạm vi của Admin ở các phân hệ khác, trang `/toa-nha` và ma trận menu đều giữ nguyên. Không cần migration.

## Requirements

**User stories**:
- Là Admin, tôi muốn chọn một tòa trong ô lọc trên `/tai-khoan` để xem tài khoản cư dân của tòa đó, thay vì phải tự gõ mã tòa lên URL.
- Là Admin, tôi muốn lọc nhanh các cư dân chưa có hồ sơ cư trú để rà các tài khoản tạo nhầm.
- Là Admin, tôi muốn biết ô Tòa lọc theo hồ sơ cư trú, để không hiểu nhầm khi kết hợp với bộ lọc vai trò nhân viên.

**Acceptance criteria**:
- **AC-1**: `GET /api/v1/accounts/building-options` (không tham số, không phân trang) trả 200 với `ApiResponse<List<ToaNhaTomTat>>`. Mỗi phần tử là `{ maToaNha, tenToaNha }` (record `auth.dto.ToaNhaTomTat` đã có từ spec 0042). Danh sách có mọi tòa trong `toa_nha`, sắp theo `ten_toa_nha` tăng dần theo collation của cột (`vi-VN-x-icu`, V2). Chưa có tòa nào thì trả mảng rỗng. Thông báo thành công: "Lấy danh sách tòa thành công".
- **AC-2**: Handler mang `@ChoPhep(QUAN_TRI_VIEN)`. Người có `QUAN_TRI_VIEN` (kể cả khi có thêm `BAN_QUAN_LY` hay vai trò khác) gọi được. Mọi người khác (BQL, BQT, kế toán, kỹ thuật, bảo vệ, cư dân) nhận 403 `FORBIDDEN`, người chưa đăng nhập nhận 401 `UNAUTHENTICATED`, theo `GlobalExceptionHandler` như mọi endpoint khác. Handler không gắn `@ChoPhepKhiPhaiDoiMatKhau`, nên người đang bị buộc đổi mật khẩu bị chặn như ở các endpoint tài khoản khác. `PhanQuyenCoverageTest` vẫn xanh.
- **AC-3**: Ngoài endpoint mới, không gì khác thay đổi ở backend: `GET /api/v1/buildings` giữ `@ChoPhep` và cách lọc theo phạm vi; `PhamViTinhToan` vẫn không cấp tòa cho Admin; luật lọc của `GET /api/v1/accounts` (spec 0042, AC-7 và AC-10) giữ nguyên; thứ tự phần tử của `GET /api/v1/accounts/{maNguoiDung}/buildings` (spec 0022) giữ nguyên. Admin không có thêm quyền ghi nào. `frontend/src/lib/phan-quyen/muc-chuc-nang.ts` không đổi.
- **AC-4**: Trên `/tai-khoan`, người có `QUAN_TRI_VIEN` thấy ô chọn có nhãn "Tòa", nằm sau ô "Vai trò" và trước ô "Trạng thái". Các lựa chọn theo thứ tự: "Tất cả", từng tòa theo đúng thứ tự server trả (nhãn là `tenToaNha`, giá trị là `maToaNha`), cuối cùng là "Chưa có hồ sơ". Chọn tòa thì ghi `maToaNha` lên URL, chọn "Chưa có hồ sơ" thì ghi `chuaCoHoSo=true`, chọn "Tất cả" thì xóa cả hai; mỗi lần đổi đều về trang 1 và thêm một mục lịch sử, như của BQL (spec 0042, AC-11). Nút "Xóa bộ lọc" xóa cả hai tham số. Người vừa là Admin vừa là BQL đi theo nhánh Admin; với họ `GET /api/v1/accounts` cũng không thu hẹp theo tòa (spec 0042, Thuật ngữ), nên chọn tòa nào cũng không ra 404. Khi hồ sơ người dùng (`useHoSo`) chưa tải xong, ô Tòa chưa hiện với bất kỳ ai, giống ô Vai trò.
- **AC-5**: Với Admin, ngay dưới ô Tòa có dòng gợi ý "Theo hồ sơ cư trú của cư dân", gắn vào ô chọn bằng `aria-describedby`. BQL không có dòng này.
- **AC-6**: Nếu URL có `maToaNha` khác rỗng, không có `chuaCoHoSo=true`, và giá trị đó không bằng đúng (phân biệt hoa thường, giống luật không đổi hoa thường của spec 0042 AC-7) `maToaNha` của lựa chọn nào, thì ô chọn thêm một lựa chọn tạm mang giá trị đó, đặt ngay sau các tòa, để ô luôn phản ánh đúng URL. Khi danh sách tòa đã tải xong, nhãn là `<maToaNha> (không có trong danh sách)`; khi đang tải hoặc tải lỗi, nhãn chỉ là `<maToaNha>`. Có `chuaCoHoSo=true` thì ô hiện "Chưa có hồ sơ" và không thêm lựa chọn tạm (API trả 400 khi gửi cả hai, như cũ). Với Admin, danh sách tài khoản hiện trạng thái rỗng như mọi lần lọc không ra kết quả (API trả trang rỗng, spec 0042 AC-7). Với BQL, mã ngoài phạm vi đã cho 404 cùng nút "Bỏ lọc tòa" của spec 0042 (giữ nguyên), nên thực tế lựa chọn tạm chỉ hiện với BQL trong lúc danh sách tòa đang tải hoặc tải lỗi.
- **AC-7**: Khi danh sách tòa của Admin đang tải hoặc tải lỗi, ô Tòa vẫn hiện, với "Tất cả", "Chưa có hồ sơ" và lựa chọn tạm của AC-6 nếu có. Danh sách tài khoản vẫn tải và hiển thị bình thường, không có thông báo lỗi riêng cho ô lọc (giống BQL hiện nay).
- **AC-8**: BQL (không có `QUAN_TRI_VIEN`) giữ nguyên hành vi của spec 0042: ô lọc lấy tòa từ `GET /api/v1/buildings` và không bao giờ gọi `GET /api/v1/accounts/building-options`. Admin không bao giờ gọi `GET /api/v1/buildings`.
- **AC-9**: Ô lọc mới đạt WCAG AA: mở, chọn và đóng được hoàn toàn bằng bàn phím, focus nhìn thấy được, có nhãn bằng `<Label htmlFor>`, dòng gợi ý đủ tương phản (`text-muted-foreground` của design system, spec 0003).
- **AC-10**: `docs/api/openapi.json` có endpoint mới (`operationId` `luaChonToaNhaTaiKhoan`, tag "Tài khoản", mảng `data` bắt buộc), và kiểu frontend sinh lại bằng `pnpm gen:api`; CI không lệch.

## Decision

**Chosen option**: Option 1: endpoint `GET /api/v1/accounts/building-options` chỉ cho Admin, đặt trong phân hệ `auth`.

## Feature design

**Data model sketch**: không đổi schema. Endpoint đọc `toa_nha.ma_toa_nha`, `toa_nha.ten_toa_nha`.

**API surface**:

| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/accounts/building-options` | GET | không có | `ApiResponse<List<ToaNhaTomTat>>`, `{ maToaNha, tenToaNha }`, sắp theo tên | `@ChoPhep(QUAN_TRI_VIEN)` | 401 `UNAUTHENTICATED`, 403 `FORBIDDEN` |
| `/api/v1/accounts` | GET | không đổi (spec 0042) | không đổi | không đổi | không đổi |
| `/api/v1/buildings` | GET | không đổi | không đổi | không đổi (không có Admin) | không đổi |

**Thành phần**:
- `canho.repository.ToaNhaQuery.tatCaTheoTen()`: `SELECT ma_toa_nha, ten_toa_nha FROM toa_nha ORDER BY ten_toa_nha, ma_toa_nha`. `canho.service.ToaNhaService.tatCaTheoTen()` gọi qua.
- `auth.service.TaiKhoanToaNhaService.luaChonToa()` (thêm mới): gọi `ToaNhaService.tatCaTheoTen()`, ánh xạ từng phần tử từ record lồng `canho.repository.ToaNhaQuery.ToaNhaTomTat` sang `auth.dto.ToaNhaTomTat`, giữ thứ tự, trả `List<auth.dto.ToaNhaTomTat>`. Controller không bao giờ trả record của `canho`, để OpenAPI chỉ có một schema `ToaNhaTomTat`.
- `auth.controller.LuaChonToaNhaController`: `@RequestMapping("/api/v1/accounts/building-options")`, một handler `@GetMapping` với `@ChoPhep(QUAN_TRI_VIEN)`, `@Operation(operationId = "luaChonToaNhaTaiKhoan")`, tag "Tài khoản", trả `ApiResponse.ok(..., "Lấy danh sách tòa thành công")`.
- `frontend/src/components/data/bo-loc.tsx`, `ChonLoc`: thêm prop không bắt buộc `goiY?: ReactNode`; có thì hiện `<p id={`${id}-goi-y`} className="type-caption text-muted-foreground">` và gắn `aria-describedby` lên `SelectTrigger`, giống `OTimKiem`.
- `frontend/src/app/(app)/tai-khoan/tai-khoan-view.tsx`: `coOLocToa = hoSo !== undefined`; query BQL hiện có bật khi `hoSo !== undefined && !laAdmin` (giữ nguyên biểu thức hiện nay); query mới `["tai-khoan", "lua-chon-toa"]` gọi `client.GET("/api/v1/accounts/building-options")` qua `api`, bật khi `hoSo !== undefined && laAdmin`. Cả hai đều phải chờ `hoSo`, vì lúc `hoSo` chưa có thì `laAdmin` là `false` và Admin sẽ lỡ gọi `/buildings` (trái AC-8); `luaChon` lấy từ nguồn theo vai trò, rồi thêm lựa chọn tạm (AC-6), rồi "Chưa có hồ sơ"; truyền `goiY` khi `laAdmin`; bỏ chú thích "Admin không gọi được GET /buildings".

**Value sourcing**:

| Action | Value produced / displayed | Source |
|---|---|---|
| `GET /accounts/building-options` | `maToaNha`, `tenToaNha` | cột `toa_nha.ma_toa_nha`, `toa_nha.ten_toa_nha` qua `ToaNhaQuery.tatCaTheoTen` |
| `GET /accounts/building-options` | thứ tự | `ORDER BY ten_toa_nha` (collation `vi-VN-x-icu` khai ở cột trong V2), thêm `ma_toa_nha` cho thứ tự ổn định |
| `GET /accounts/building-options` | được gọi hay không | vai trò `QUAN_TRI_VIEN` trong token, `@ChoPhep` |
| Giao diện, chọn nguồn tòa | là Admin | `useHoSo().data.vaiTro` có `QUAN_TRI_VIEN` (`laAdmin` đã có) |
| Giao diện, ô Tòa | giá trị đang chọn | `chuaCoHoSo === "true"` thì "Chưa có hồ sơ", không thì `maToaNha` trên URL (như hiện nay) |
| Giao diện, lựa chọn tạm | có hiện hay không, nhãn | `maToaNha` trên URL khác rỗng, không có `chuaCoHoSo=true`, không bằng đúng mã nào trong danh sách tòa; hậu tố "(không có trong danh sách)" khi query tòa đã `success` |
| Giao diện, ô Tòa có hiện không | đã biết vai trò | `useHoSo().data !== undefined` |
| Giao diện, dòng gợi ý | chữ | hằng "Theo hồ sơ cư trú của cư dân", chỉ khi `laAdmin` |
| Giao diện, danh sách tài khoản | kết quả lọc | `GET /api/v1/accounts` với `maToaNha` hoặc `chuaCoHoSo` (spec 0042, không đổi) |

**Key invariants**:
- `PhamViTruyCap.maToaNha()` của Admin vẫn rỗng; không chỗ nào ngoài endpoint mới cho Admin biết danh sách tòa.
- Endpoint mới chỉ đọc, không ghi, không ghi nhật ký kiểm toán (giống mọi endpoint đọc danh mục).
- Admin không gọi `/buildings`, BQL không gọi `/accounts/building-options` (giao diện), và server từ chối nếu ai gọi sai (403).
- Ô Tòa luôn hiển thị đúng giá trị đang có trên URL.

**Security model**:
- Chỉ `QUAN_TRI_VIEN` đọc được danh sách mã và tên tòa qua endpoint mới. Dữ liệu này không nhạy cảm (không có cá nhân), và Admin vốn đã thấy nó qua `GET /accounts/{ma}/buildings` (spec 0022).
- Không có quyền ghi mới, không có trang hay menu mới.
- Không kích hoạt quy chuẩn tuân thủ nào.

**Critical test scenarios**:
- Happy path, API: trên DB trống tạo ba tòa có tên sắp khác thứ tự mã, trong đó có tên bắt đầu bằng chữ có dấu (ví dụ "Tòa Ánh Dương" và "Tòa Bình Minh"); Admin gọi thì nhận đủ ba, đúng thứ tự tên theo tiếng Việt; DB không có tòa thì nhận `[]`, verifies **AC-1**.
- Phân quyền: BQL, BQT, kế toán, cư dân nhận 403 `FORBIDDEN`; không token nhận 401; Admin đang bị buộc đổi mật khẩu bị chặn; người có `QUAN_TRI_VIEN` kèm `BAN_QUAN_LY` nhận 200; `PhanQuyenCoverageTest` xanh, verifies **AC-2**.
- Không hồi quy: test hiện có của `/buildings`, `/accounts` (spec 0042) và `/accounts/{ma}/buildings` (thứ tự theo mã) chạy lại không sửa assert, verifies **AC-3**.
- Giao diện Admin (Vitest + Testing Library): ô "Tòa" hiện với các lựa chọn đúng thứ tự; gọi endpoint mới, không gọi `/buildings`; chọn tòa ghi `maToaNha` và bỏ `page`; chọn "Chưa có hồ sơ" ghi `chuaCoHoSo=true`; "Xóa bộ lọc" xóa cả hai; dòng gợi ý gắn bằng `aria-describedby`, verifies **AC-4**, **AC-5**.
- Giao diện Admin, lúc tải: khi `useHoSo` chưa có dữ liệu thì không query tòa nào được gọi và ô Tòa chưa hiện, verifies **AC-4**, **AC-8**.
- Giao diện, mã lạ trên URL: Admin mở `?maToaNha=ZZ` thì ô hiện "ZZ (không có trong danh sách)" và danh sách rỗng; lúc query tòa đang chờ thì nhãn chỉ là "ZZ"; `?maToaNha=a` khi có tòa `A` vẫn ra lựa chọn tạm "a"; `?maToaNha=ZZ&chuaCoHoSo=true` thì ô hiện "Chưa có hồ sơ", không có lựa chọn tạm, verifies **AC-6**.
- Giao diện, lỗi tải tòa: query tòa của Admin lỗi thì ô vẫn có "Tất cả" và "Chưa có hồ sơ", danh sách tài khoản vẫn hiện, verifies **AC-7**.
- Giao diện BQL: vẫn gọi `/buildings`, không gọi endpoint mới, không có dòng gợi ý, luồng 404 cùng "Bỏ lọc tòa" như cũ, verifies **AC-8**.
- Bàn phím và tương phản: mở ô bằng Tab, Enter hoặc Space, chọn bằng phím mũi tên, đóng bằng Escape; kiểm focus và tương phản trên trình duyệt, verifies **AC-9**.
- OpenAPI: `mvnw verify` sinh lại `openapi.json` có `luaChonToaNhaTaiKhoan` và vẫn chỉ có đúng một schema `ToaNhaTomTat`; `pnpm gen:api && pnpm typecheck` xanh, verifies **AC-10**.

## Build plan

Theo Tracer Bullet: lát đầu dựng đường thật từ SQL tới API và test, lát sau nối giao diện vào đường đó.

1. **Backend: endpoint danh sách tòa cho Admin.** `ToaNhaQuery.tatCaTheoTen` và `ToaNhaService.tatCaTheoTen`; `TaiKhoanToaNhaService.luaChonToa`; `LuaChonToaNhaController` với `@ChoPhep(QUAN_TRI_VIEN)`; nới javadoc `ToaNhaTomTat`; test tích hợp thứ tự tên, mảng rỗng, 401, 403 và 200 theo vai trò, chặn khi buộc đổi mật khẩu; chạy lại test của `/buildings`, `/accounts`, `/accounts/{ma}/buildings`; `mvnw verify` để cập nhật `docs/api/openapi.json`, satisfies **AC-1**, **AC-2**, **AC-3**, **AC-10**.
2. **Frontend: ô Tòa cho Admin.** `pnpm gen:api`; prop `goiY` cho `ChonLoc`; trong `tai-khoan-view.tsx`, nguồn tòa theo vai trò, query mới, lựa chọn tạm, dòng gợi ý; test Vitest cho Admin, BQL, mã lạ, lỗi tải; kiểm bàn phím và tương phản trên trình duyệt, satisfies **AC-4**, **AC-5**, **AC-6**, **AC-7**, **AC-8**, **AC-9**, **AC-10**.

## Consequences

**Positive**:
- Admin lọc tài khoản theo tòa và theo "Chưa có hồ sơ" ngay trên giao diện, không phải gõ URL.
- Phạm vi của Admin ở mọi phân hệ khác không đổi; không có rủi ro lộ dữ liệu vận hành.
- `ChonLoc` có thêm dòng gợi ý dùng lại được cho các ô lọc khác.

**Negative / tradeoffs**:
- Trang `/tai-khoan` có hai nguồn danh sách tòa tùy vai trò; ai sửa ô lọc sau này phải nhớ cả hai nhánh.
- Thêm một endpoint ngoài danh mục 81 API, cần giữ trong OpenAPI và test.
- Ô Tòa với Admin vẫn có thể gây hiểu nhầm khi kết hợp với vai trò nhân viên; dòng gợi ý chỉ giảm bớt, không xóa được hiểu nhầm đó.
- Tòa mới do BQL thêm có thể chưa hiện trong ô của Admin tới 30 giây (`staleTime` mặc định của dự án), hoặc tới khi tải lại trang. Chấp nhận, vì thêm tòa rất hiếm.

**Neutral**:
- Không migration, không biến môi trường mới, không đổi seed.

## Follow-up

- [ ] Nếu Admin thường cần tìm nhân viên theo tòa phụ trách, cân nhắc một bộ lọc riêng (ví dụ `maToaNhaPhuTrach` đọc `phan_cong_toa_nha`) thay vì đổi nghĩa ô "Tòa" hiện có.
- [ ] Đánh dấu xong mục Follow-up "Cân nhắc mở `GET /api/v1/buildings` cho Admin" của spec 0042 khi tính năng này `done`.
