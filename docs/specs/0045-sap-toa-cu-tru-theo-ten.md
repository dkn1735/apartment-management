# 0045. Sắp tòa cư trú (`toaNha`) theo tên tòa rồi mã tòa trong tài khoản

**Date**: 2026-12-22
**Status**: In Progress

Thay một phần [spec 0042](0042-pham-vi-tai-khoan-bql-toa/index.md) AC-8: chỉ câu "sắp tăng dần theo `maToaNha`". Mọi phần khác của AC-8 giữ nguyên.

## Summary

Trên một dòng của `/tai-khoan`, cột "Tòa" (tòa cư trú) đang xếp theo mã tòa, còn cột "Tòa phụ trách" và ô chọn tòa xếp theo tên. Cư dân ở nhiều tòa vì vậy thấy hai thứ tự lệch nhau. Spec này đổi đúng một câu `ORDER BY` trong `ToaCuDanQuery.toaCua` để `toaNha` xếp theo tên tòa (collation tiếng Việt `vi-VN-x-icu` của cột) rồi theo mã tòa. Danh sách, chi tiết và phản hồi của các thao tác ghi cùng đổi theo, vì cả ba đọc chung hàm này. Không có migration, không thêm truy vấn, giao diện không phải sửa logic.

## Context

Spec 0042 (AC-8) thêm trường `toaNha` vào `TaiKhoanTomTat` và `TaiKhoanChiTietResponse`, và hứa thứ tự "tăng dần theo `maToaNha`". Sau đó spec 0044 (AC-4) thêm `toaNhaPhuTrach` với thứ tự theo `ten_toa_nha` rồi `ma_toa_nha`, và spec 0043 cho ô chọn tòa xếp theo tên. Hai cột tòa nằm cạnh nhau trên cùng một bảng giờ theo hai luật khác nhau. Mã tòa là mã kỹ thuật, người dùng không đọc nó; họ đọc tên. Spec 0044 đã ghi việc này thành một mục Follow-up.

`ToaCuDanQuery.toaCua` là nơi duy nhất đọc tòa cư trú theo lô. Nó có ba nơi gọi: `TaiKhoanTraCuuService.danhSach` (cả trang trong một truy vấn), `TaiKhoanTraCuuService.timChiTiet` (chi tiết, cũng là phản hồi của tạo, sửa, vai trò, trạng thái, gỡ khóa đăng nhập), và `TaiKhoanPhamViService` (kiểm phạm vi tòa của BQL, chỉ dùng tập mã nên không phụ thuộc thứ tự). Câu SQL dùng `SELECT DISTINCT`, nên mọi cột trong `ORDER BY` phải có trong danh sách chọn; `ten_toa_nha` đã có. Cột `ten_toa_nha` khai báo `COLLATE "vi-VN-x-icu"` từ V2 và có chỉ mục duy nhất trên `lower(ten_toa_nha)` từ V15, nên hai tòa không thể trùng tên.

Không quyết thì hợp đồng của AC-8 vẫn đúng chữ nhưng giao diện tiếp tục lệch, và mỗi lần có cư dân nhiều tòa, người đọc phải tự đoán vì sao hai cột xếp khác nhau.

## Requirements

**User stories**:
- Là BQL hoặc Quản trị viên, mình muốn tòa cư trú của một tài khoản hiện theo thứ tự tên tòa, giống cột "Tòa phụ trách" và ô chọn tòa, để đọc bảng không bị rối.

**Acceptance criteria**:
- **AC-1**: Trong `GET /api/v1/accounts`, mảng `toaNha` của mỗi `TaiKhoanTomTat` sắp theo `ten_toa_nha` tăng dần (collation `vi-VN-x-icu` của cột) rồi `ma_toa_nha` tăng dần, không lặp. Cả trang vẫn đọc `toaNha` bằng đúng một truy vấn theo lô (số câu lệnh không đổi so với trước).
- **AC-2**: `GET /api/v1/accounts/{maNguoiDung}` và phản hồi của mọi thao tác ghi đi qua `TaiKhoanTraCuuService.timChiTiet` (tạo, sửa, vai trò, trạng thái, gỡ khóa đăng nhập) trả `toaNha` theo cùng thứ tự của AC-1.
- **AC-3**: Mọi phần khác của spec 0042 AC-8 giữ nguyên: trường bắt buộc, phần tử `{ maToaNha, tenToaNha }`, liệt kê mọi tòa kể cả tòa ngoài phạm vi của BQL, mảng rỗng cho tài khoản không có `CU_DAN` và cư dân chưa có hồ sơ. Bộ lọc (`maToaNha`, `chuaCoHoSo`, `maToaNhaPhuTrach`, `chuaPhanCongToa`), luật phạm vi tòa của BQL, annotation phân quyền và các mã lỗi không đổi. Không có migration, không có endpoint mới. Trường `toaNha` của `TaiKhoanToaNhaResponse` (`GET /api/v1/accounts/{maNguoiDung}/buildings`, màn hình gán tòa phụ trách của spec 0022) là một trường khác, ngoài phạm vi spec này, giữ thứ tự theo mã như cũ.
- **AC-4**: Trong `docs/api/openapi.json`, trường `toaNha` của `TaiKhoanTomTat` và của `TaiKhoanChiTietResponse` có mô tả "Tòa cư trú, theo tên tòa (spec 0045)". Đây là thay đổi duy nhất của file (không đổi kiểu, không đổi tính bắt buộc). Kiểu frontend sinh lại bằng `pnpm gen:api`; CI không lệch.
- **AC-5**: Cột "Tòa" trên `/tai-khoan` và dòng "Tòa cư trú" ở `/tai-khoan/[maNguoiDung]` hiện tên tòa đúng thứ tự server trả. `hienToaCuTru` không tự sắp lại; nó nối tên theo đúng thứ tự nhận được.

## Options considered

### Option 1: Đổi `ORDER BY` trong `ToaCuDanQuery.toaCua`

Sửa `ORDER BY cd.ma_nguoi_dung, tn.ma_toa_nha` thành `ORDER BY cd.ma_nguoi_dung, tn.ten_toa_nha, tn.ma_toa_nha`, giống hệt `ToaPhuTrachQuery.toaCua`. Mọi nơi đọc `toaNha` đổi theo.

**Pros**:
- Một dòng code, một nơi quyết định thứ tự, dùng collation tiếng Việt sẵn có của PostgreSQL.
- Danh sách, chi tiết và phản hồi ghi luôn khớp nhau; hai luật tòa (cư trú, phụ trách) đọc như nhau.

**Cons**:
- Đổi thứ tự của một API đã có; client nào giả định thứ tự theo mã sẽ thấy khác (trong repo không có client như vậy).

### Option 2: Chỉ đổi thứ tự ở danh sách

Thêm một hàm hoặc một cờ để danh sách sắp theo tên, còn `timChiTiet` giữ thứ tự theo mã.

**Pros**:
- Chi tiết và phản hồi ghi giữ nguyên đúng chữ AC-8 cũ.

**Cons**:
- Cột "Tòa" và dòng "Tòa cư trú" của cùng một tài khoản xếp khác nhau, tức là tạo ra đúng loại lệch mà tính năng này muốn bỏ.
- Hai đường code cho một luật, phải giữ cả hai.

### Option 3: Sắp ở giao diện bằng `Intl.Collator("vi")`

Giữ backend, cho `hienToaCuTru` tự sắp theo tên.

**Pros**:
- Không đổi hợp đồng API.

**Cons**:
- Thứ tự sống ở hai nơi; người đọc API vẫn nhận thứ tự theo mã.
- Quy tắc so sánh của ICU trong trình duyệt và của PostgreSQL có thể lệch ở vài ký tự, nên cột "Tòa" và "Tòa phụ trách" (sắp ở SQL) chưa chắc khớp.

## Decision

**Chosen option**: Option 1: Đổi `ORDER BY` trong `ToaCuDanQuery.toaCua`

`toaNha` sắp theo `ten_toa_nha` rồi `ma_toa_nha` ngay trong câu SQL theo lô, áp dụng cho mọi nơi đọc trường này; spec 0042 AC-8 được thay đúng phần thứ tự.

## Rationale

Thứ tự là luật của dữ liệu, nên đặt nó ở chỗ đọc dữ liệu, một lần. `ToaPhuTrachQuery` đã làm đúng như vậy cho tòa phụ trách; làm giống hệt cho tòa cư trú thì hai lớp anh em đọc như nhau và người sửa sau không phải nhớ hai luật. Vì cả ba nơi gọi đi qua cùng hàm, Option 1 tự động giữ danh sách và chi tiết khớp nhau, điều Option 2 phá vỡ.

Option 3 tránh đổi API, nhưng đổi lại là hai nguồn sự thật và nguy cơ lệch collation giữa trình duyệt và PostgreSQL. Trong repo không có client nào phụ thuộc thứ tự theo mã (`PhamViToaTaiKhoan.choPhep` chỉ dùng `anyMatch`), nên cái giá đổi hợp đồng gần như bằng không, miễn là ghi lại rõ. Vì thế spec này đứng riêng và chỉ thay đúng một câu của AC-8, giống cách 0043 và 0044 nối vào 0042, thay vì sửa chữ trong một spec đã `Accepted`.

Thêm mô tả OpenAPI cho `toaNha` là để người đọc API thấy thứ tự ngay ở hợp đồng, đồng bộ với `toaNhaPhuTrach` đang có mô tả tương tự. Giá là một lần sinh lại `openapi.json` và kiểu frontend.

## Feature design

**Data model sketch**: không đổi. Đọc `toa_nha.ten_toa_nha` (`VARCHAR(100) COLLATE "vi-VN-x-icu"`, duy nhất không phân biệt hoa thường qua `uq_toa_nha_ten_lower`) và `toa_nha.ma_toa_nha` (khóa chính).

**API surface**:
| Endpoint | Method | Key inputs | Key outputs | Auth | Key errors |
|---|---|---|---|---|---|
| `/api/v1/accounts` | GET | như cũ | `toaNha` của mỗi phần tử sắp theo tên tòa rồi mã | không đổi | không đổi |
| `/api/v1/accounts/{maNguoiDung}` | GET | như cũ | `toaNha` sắp theo tên tòa rồi mã | không đổi | không đổi |
| Các thao tác ghi trả `TaiKhoanChiTietResponse` (tạo, sửa, vai trò, trạng thái, gỡ khóa đăng nhập) | như cũ | như cũ | `toaNha` sắp theo tên tòa rồi mã | không đổi | không đổi |

**Value sourcing**:
| Action | Value produced / displayed | Source |
|---|---|---|
| `ToaCuDanQuery.toaCua` | thứ tự phần tử trong `toaNha` | `ORDER BY cd.ma_nguoi_dung, tn.ten_toa_nha, tn.ma_toa_nha`; so sánh tên theo collation khai báo trên cột (`vi-VN-x-icu`), không ghi `COLLATE` lại trong câu SQL |
| `ToaCuDanQuery.toaCua` | `maToaNha`, `tenToaNha` | cột `toa_nha.ma_toa_nha`, `toa_nha.ten_toa_nha` (như cũ) |
| OpenAPI | mô tả trường `toaNha` | `@Schema(description = "Tòa cư trú, theo tên tòa (spec 0045)")` trên hai record DTO |
| Cột "Tòa" (`frontend/src/app/(app)/tai-khoan/cot-tai-khoan.tsx`), dòng "Tòa cư trú" (`frontend/src/app/(app)/tai-khoan/[ma]/the-thong-tin-chung.tsx`) | chuỗi tên nối bằng dấu phẩy | cả hai gọi `hienToaCuTru` (`frontend/src/lib/tai-khoan.ts`), hàm này giữ thứ tự mảng server trả, không sắp lại |

**Key invariants**:
- Chỉ `ToaCuDanQuery.toaCua` quyết định thứ tự của `toaNha`; không có lớp nào phía sau (service, DTO, frontend) sắp lại.
- `toaNha` và `toaNhaPhuTrach` dùng cùng một luật thứ tự (tên rồi mã).
- Tên tòa đã duy nhất không phân biệt hoa thường (`uq_toa_nha_ten_lower`, V15), nên `ma_toa_nha` trong `ORDER BY` chỉ để thứ tự luôn cố định, không phải để phân xử hai tên trùng.
- `DISTINCT` vẫn giữ mỗi tòa một lần cho mỗi tài khoản; `ten_toa_nha` đã nằm trong danh sách chọn nên `ORDER BY` hợp lệ.

**Security model**: không đổi. Thứ tự không làm lộ thêm dữ liệu; mảng vẫn liệt kê đúng những tòa spec 0042 đã cho phép.

**Critical test scenarios**:
- Repository (Testcontainers, PostgreSQL trống, lớp mới `ToaCuDanQueryIntegrationTest` cạnh `ToaPhuTrachQueryIntegrationTest`): một cư dân có hồ sơ được tính ở hai tòa mà thứ tự tên ngược thứ tự mã (ví dụ mã `TA` tên "Tòa Sen", mã `TB` tên "Tòa Ánh Dương") nhận `[TB, TA]`; thêm một hồ sơ thứ hai ở cùng tòa vẫn không lặp; tài khoản không có hồ sơ có khóa với danh sách rỗng, verifies **AC-1**, **AC-3**.
- Collation tiếng Việt: trong cùng test, một tên bắt đầu bằng chữ có dấu ("Ánh") đứng trước tên bắt đầu bằng "B" hoặc chữ sau, không bị đẩy xuống cuối như so sánh theo byte, verifies **AC-1**.
- API chi tiết và thao tác ghi (mở rộng `TaiKhoanPhamViToaIntegrationTest`): dựng hai tòa có tên ngược thứ tự mã như trên và một cư dân có hồ sơ được tính ở cả hai; `GET /api/v1/accounts/{ma}` và thao tác sửa thông tin tài khoản (đi qua `CapNhatTaiKhoanService`, trả `timChiTiet`) đều trả `toaNha[0].maToaNha` là tòa có tên đứng trước, verifies **AC-2**.
- Phạm vi của test: chỉ `ToaCuDanQueryIntegrationTest` và test tích hợp ở trên kiểm được thứ tự. Các test dùng mock `toaCua` (`TaiKhoanTraCuuToaTest`, `TaiKhoanPhamViServiceTest`) không thấy thay đổi này. Các kiểm `toaNha[0]`, `toaNha[1]` hiện có trong `TaiKhoanPhamViToaIntegrationTest` dùng "Tòa A", "Tòa B" (tên và mã cùng thứ tự) nên phải vẫn xanh, verifies **AC-3**.
- Số truy vấn: test đếm câu lệnh hiện có của danh sách (spec 0042 AC-8) vẫn xanh, không đổi ngưỡng, verifies **AC-1**.
- OpenAPI: `mvnw verify` sinh lại `docs/api/openapi.json`, diff chỉ gồm hai dòng mô tả, verifies **AC-4**.
- Giao diện (Vitest): `hienToaCuTru` với mảng tên không theo bảng chữ cái (ví dụ "Tòa Sen", "Tòa Ánh Dương") trả đúng "Tòa Sen, Tòa Ánh Dương", chứng minh hàm không tự sắp, verifies **AC-5**.

## Build plan

Thay đổi nhỏ nên làm một lát xuyên suốt (Tracer Bullet theo `AGENTS.md`): SQL, hợp đồng, rồi giao diện, gộp một commit `feat(auth)`.

1. **SQL và test repository.** Trong `ToaCuDanQuery.toaCua`, đổi `ORDER BY` thành `cd.ma_nguoi_dung, tn.ten_toa_nha, tn.ma_toa_nha`; sửa javadoc của hàm từ "tăng dần theo mã tòa" thành "theo tên tòa rồi mã tòa (spec 0045)". Thêm `ToaCuDanQueryIntegrationTest` theo khuôn của `ToaPhuTrachQueryIntegrationTest`, satisfies **AC-1**, **AC-3**.
2. **Chi tiết và phản hồi ghi.** Trong `TaiKhoanPhamViToaIntegrationTest`, thêm kiểm thứ tự cho `GET /api/v1/accounts/{ma}` và thao tác sửa thông tin tài khoản với cư dân hai tòa có tên ngược mã. Các kiểm hiện có dùng "Tòa A", "Tòa B" không phải sửa, satisfies **AC-2**, **AC-3**.
3. **Hợp đồng OpenAPI.** Thêm `description = "Tòa cư trú, theo tên tòa (spec 0045)"` vào `@Schema` của `toaNha` trong `TaiKhoanTomTat` và `TaiKhoanChiTietResponse`; chạy `mvnw verify` để ghi lại `docs/api/openapi.json`; `pnpm gen:api`, satisfies **AC-4**.
4. **Giao diện.** `hienToaCuTru` không đổi logic; sửa JSDoc nhắc "theo thứ tự server trả (spec 0045)" và thêm một case Vitest như ở Critical test scenarios. Chạy `pnpm typecheck`, `pnpm lint`, satisfies **AC-5**.
5. **Ghi chú hợp đồng ở spec 0042.** Thêm vào cuối AC-8 của spec 0042 một câu: "Phần thứ tự được [spec 0045](../0045-sap-toa-cu-tru-theo-ten.md) thay: theo tên tòa rồi mã tòa." Đánh dấu mục Follow-up tương ứng ở spec 0044 là đã xử lý, satisfies **AC-3**.

## Consequences

**Positive**:
- Hai cột tòa và ô chọn tòa trên `/tai-khoan` cùng một thứ tự người dùng đọc được.
- `ToaCuDanQuery` và `ToaPhuTrachQuery` giờ theo cùng một luật, dễ đọc cạnh nhau.

**Negative / tradeoffs**:
- Hợp đồng `toaNha` đổi thứ tự; client bên ngoài (nếu sau này có) đã lưu giả định thứ tự theo mã sẽ thấy khác. Ghi nhận ở spec này và ở AC-8 của 0042.
- Sắp theo chuỗi có collation tốn hơn sắp theo mã một chút; với vài tòa mỗi cư dân trên một trang, không đáng kể.
- `openapi.json` đổi (chỉ mô tả), nên nhánh khác đang sửa file này có thể phải gộp lại.

**Neutral**:
- Không migration, không biến môi trường, không đổi phân quyền, `muc-chuc-nang.ts` giữ nguyên.
