# 0046. Ẩn hoặc hiện cột trên bảng tài khoản

**Date**: 2026-12-23
**Status**: Accepted

## Summary

Bảng `/tai-khoan` có tám cột với Admin và bảy cột với BQL, nên hay phải cuộn ngang trên màn hình nhỏ. Spec này thêm nút "Cột" ngay trên bảng để mỗi người tự ẩn hoặc hiện cột, trừ cột "Họ tên" luôn hiện. Lựa chọn được nhớ trong trình duyệt (`localStorage`), tách theo từng người dùng. Khả năng này nằm trong `DataTable` dùng chung và chỉ `/tai-khoan` bật ở đợt này; backend, API và các bảng khác không đổi.

## Context

Qua các spec 0042 và 0044, bảng tài khoản đã thêm cột "Tòa" và "Tòa phụ trách". Mỗi cột có ích cho một việc khác nhau, nhưng không ai cần cả tám cột cùng lúc. Trên màn hình nhỏ, người dùng phải cuộn ngang trong khung bảng để thấy "Trạng thái".

`DataTable` (`frontend/src/components/data/data-table.tsx`) là component dùng chung cho hơn 15 bảng. Nó vẽ mọi ô bằng `getAllCells()`, tính `colSpan` và khung chờ theo `columns.length`, và chưa bật tính năng ẩn cột của TanStack Table. File đã dài 204 dòng, vượt nhẹ ngưỡng khoảng 200 dòng của dự án.

Các ràng buộc:
- Máy ở văn phòng BQL có thể dùng chung, nên lựa chọn của người này không được lẫn sang người khác.
- Trang chỉ vẽ sau khi hồ sơ người dùng đã tải (`ChanTrang`), nên mã người dùng luôn có trước khi bảng hiện.
- Dự án chưa lưu gì trong `localStorage`. Spec 0001 và 0004 chỉ loại bỏ việc lưu token ở đó; danh sách cột không phải dữ liệu nhạy cảm.
- Giao diện phải dùng được hoàn toàn bằng bàn phím và đạt WCAG AA.

Không quyết thì mỗi cột thêm sau này lại làm bảng khó đọc hơn, và mỗi bảng có thể tự nghĩ ra một cách ẩn cột riêng.

## Requirements

**User stories**:
- Là Admin hoặc BQL, mình muốn ẩn những cột không cần trên `/tai-khoan` để đọc bảng mà không phải cuộn ngang.
- Là người dùng chung máy với đồng nghiệp, mình muốn bảng giữ đúng lựa chọn của mình, không bị lựa chọn của người khác ảnh hưởng.

**Acceptance criteria**:
- **AC-1**: Trên `/tai-khoan` có nút "Cột" ở góc phải, ngay trên khung bảng. Bấm nút mở danh sách mục dạng ô đánh dấu, theo đúng thứ tự cột trên bảng. Admin thấy bảy mục: Số điện thoại, Email, Tòa, Tòa phụ trách, Vai trò, Trạng thái, Đăng nhập gần nhất. BQL thấy sáu mục, không có "Tòa phụ trách".
- **AC-2**: Cột "Họ tên" luôn hiện và không có trong danh sách. Có thể ẩn hết các cột còn lại; bảng khi đó chỉ còn "Họ tên".
- **AC-3**: Khi chưa chọn gì, bảng hiện đủ cột ở mọi cỡ màn hình, giống trước spec này.
- **AC-4**: Bấm một mục thì cột ẩn hoặc hiện ngay và danh sách vẫn mở. Tiêu đề, ô dữ liệu, khung chờ, dòng rỗng và thanh đang tải đều khớp với số cột đang hiện.
- **AC-5**: Nút ghi "Cột" khi đủ cột và "Cột (ẩn N)" khi có N cột đang ẩn. N chỉ đếm những cột có trong danh sách của người đang xem.
- **AC-6**: Cuối danh sách luôn có mục "Hiện tất cả cột", bị mờ khi đang đủ cột. Bấm vào thì mọi cột hiện lại, lựa chọn đã lưu bị xóa và danh sách vẫn mở.
- **AC-7**: Lựa chọn còn nguyên khi đổi trang, đổi số dòng, đổi bộ lọc, tải lại trang, và khi đăng xuất rồi đăng nhập lại trên cùng trình duyệt. URL không đổi.
- **AC-8**: Hai người dùng trên cùng trình duyệt có hai lựa chọn độc lập.
- **AC-9**: Đổi cột ở một tab thì tab khác của cùng người dùng, cùng trình duyệt, đổi theo mà không cần tải lại.
- **AC-10**: Nếu trình duyệt chặn đọc hoặc ghi `localStorage`, người dùng vẫn ẩn hiện được cột, lựa chọn giữ tới khi tải lại trang, và không có thông báo lỗi. Dữ liệu lưu bị hỏng được coi như chưa chọn gì. Mã cột lạ hoặc mã của cột "Họ tên" trong dữ liệu lưu bị bỏ qua.
- **AC-11**: Cột thêm vào bảng sau này tự hiện với người đã có lựa chọn, còn các cột họ đã ẩn vẫn ẩn.
- **AC-12**: Ẩn một cột không đổi bộ lọc. Đang lọc theo "Vai trò" mà cột "Vai trò" ẩn thì bộ lọc vẫn chạy và cột vẫn ẩn. Đổi cột không gửi thêm yêu cầu nào tới API.
- **AC-13**: Mọi thao tác làm được bằng bàn phím: mở nút bằng Enter hoặc Space, đi bằng phím mũi tên, bật tắt bằng Space hoặc Enter, đóng bằng Escape và focus về lại nút. Sau khi bấm "Hiện tất cả cột", focus ở nguyên mục đó dù mục đã mờ; phím mũi tên xuống tới mục cột đầu tiên, phím mũi tên lên tới mục cột cuối cùng. Trình đọc màn hình đọc được trạng thái bật tắt của từng mục. Kiểm tra axe không có lỗi.
- **AC-14**: Bảng không bật tính năng này thì không có nút "Cột" và hiện y như trước.

## Options considered

### Option 1: Thêm vào `DataTable`, bật bằng một prop, nhớ trong `localStorage`

`DataTable` bật `columnVisibilityFeature` của TanStack Table và nhận prop tùy chọn `khoaChonCot`. Có prop thì hiện nút "Cột" và nhớ lựa chọn dưới khóa đó.

**Pros**:
- Bảng khác bật sau chỉ bằng một prop và đánh dấu cột cố định.
- Tiêu đề, ô, khung chờ và `colSpan` cùng dựa vào một nguồn.
- Không cần backend, không thêm thư viện.

**Cons**:
- Sửa component dùng chung, nên phải kiểm rằng các bảng khác không đổi.
- Sang máy khác phải chọn lại.

### Option 2: Lọc mảng cột riêng trong `/tai-khoan`

Trang tự bỏ các cột đang ẩn trước khi đưa `columns` vào `DataTable`, và tự vẽ nút.

**Pros**:
- Không đụng `DataTable`, ít code nhất.

**Cons**:
- Bảng thứ hai cần tính năng này thì phải tách code ra lại hoặc chép lại.
- Nút, cách nhớ và phần bàn phím nằm trong code của một trang.

### Option 3: Nhớ theo tài khoản ở server

Thêm bảng tùy chọn hiển thị, endpoint đọc và ghi, giao diện tải cùng hồ sơ.

**Pros**:
- Lựa chọn theo người dùng sang mọi máy.

**Cons**:
- Cần migration, endpoint, phân quyền và test cho một tùy chọn chỉ ảnh hưởng cách nhìn.
- Thêm một yêu cầu mạng và một kiểu lỗi mới cho mỗi lần bật tắt cột.

### Option 4: Nhớ trên URL

Danh sách cột ẩn là một tham số trên URL, như bộ lọc.

**Pros**:
- Dùng lại `useCapNhatUrl`, chia sẻ được qua link.

**Cons**:
- Vào lại từ menu là mất, nên không đạt mục tiêu chọn một lần dùng lâu.
- Người nhận link thấy bảng thiếu cột theo ý người gửi.

## Decision

**Chosen option**: Option 1: Thêm vào `DataTable`, bật bằng một prop, nhớ trong `localStorage`.

Khả năng ẩn cột thuộc về `DataTable`, tắt sẵn; đợt này chỉ `/tai-khoan` bật.

Các quyết định nhỏ đi kèm:
- **Lưu cột đang ẩn, không lưu cột đang hiện.** Nhờ vậy cột mới tự hiện (AC-11). Phương án sau nó là lưu cột đang hiện, nhưng khi đó cột mới bị ẩn mà không ai biết.
- **Dùng `columnVisibilityFeature` có sẵn** của TanStack Table 9.3.1 thay vì tự lọc cột. Tiêu đề đã tự theo trạng thái này; ô dữ liệu cần đổi sang `getVisibleCells()`.
- **Dùng `DropdownMenuCheckboxItem` có sẵn** thay vì `Popover` chứa `Checkbox`. Menu đã có sẵn điều hướng bằng phím mũi tên và vai trò `menuitemcheckbox`.
- **Đọc lưu trữ bằng `useSyncExternalStore`** (hook của React để đọc dữ liệu nằm ngoài React) thay vì `useState` cộng `useEffect`. Hook này lo luôn việc đồng bộ tab và không vẽ nhầm đủ cột rồi mới ẩn.

## Rationale

Vấn đề nằm ở cách hiển thị, nên cách giải cũng nên dừng ở giao diện. Nhớ ở server tốn migration và endpoint cho một thứ người dùng chọn lại được trong vài giây, còn URL thì mất lựa chọn mỗi lần vào từ menu.

Giữa sửa `DataTable` và làm riêng cho trang, điểm quyết định là `colSpan`, khung chờ và dòng rỗng đều nằm trong `DataTable`. Đặt tính năng ở đó giữ một nguồn duy nhất cho số cột, và hơn 15 bảng còn lại có sẵn đường để bật. Prop tùy chọn giới hạn rủi ro: không truyền thì đường chạy như cũ.

Tách khóa theo mã người dùng giải quyết chuyện máy dùng chung mà không phải xóa gì lúc đăng xuất. Cách xóa khi đăng xuất không chắc chắn, vì phiên có thể hết hạn mà không qua nút đăng xuất.

## Feature design

**Mô hình dữ liệu**: không đổi database. Chỉ có một mục trong `localStorage` cho mỗi bảng và mỗi người dùng:

| Thành phần | Giá trị |
|---|---|
| Khóa | `chungcu:cot-an:<bảng>:<maNguoiDung>`, ví dụ `chungcu:cot-an:tai-khoan:ND00000020` |
| Giá trị | Mảng JSON các mã cột đang ẩn, ví dụ `["email","toaNha"]` |
| Không có mục | Chưa chọn gì, hiện đủ cột |

Mã cột là `id` của cột trong TanStack Table: `soDienThoai`, `email`, `toaNha`, `toaNhaPhuTrach`, `vaiTro`, `trangThaiTaiKhoan`, `dangNhapCuoiLuc`. Đổi tên các mã này sau khi phát hành sẽ làm mất lựa chọn của cột đó.

**API surface**: không có endpoint nào mới hoặc đổi. Bề mặt là các phần giao diện sau, đều trong `frontend/src/components/data/`:

| Phần | File | Trách nhiệm |
|---|---|---|
| `khoaCot(bang, maNguoiDung)` | `use-cot-an.ts` (mới) | Trả khóa lưu; trả `undefined` khi chưa biết mã người dùng |
| `useCotAn(khoa)` | `use-cot-an.ts` (mới) | Trả `{ cotAn, datAn(id, an), hienTatCa() }`; đọc, ghi, đồng bộ tab, dự phòng trong bộ nhớ |
| `DataTableColumnMenu` | `data-table-column-menu.tsx` (mới) | Nút và danh sách; nhận danh sách cột (`id`, nhãn, đang hiện) và hai hàm xử lý, không biết gì về lưu trữ |
| `columnVisibilityFeature` | `data-table-columns.ts` (sửa) | Thêm vào `dataTableFeatures`, nhờ đó cột có thuộc tính `enableHiding` |
| `SkeletonRows` | `data-table-skeleton.tsx` (mới) | Khung chờ, chuyển nguyên từ `data-table.tsx` |
| Prop `khoaChonCot?: string` | `data-table.tsx` (sửa) | Có giá trị thì bật tính năng; `undefined` thì tắt |

Trong `/tai-khoan`: cột `hoTen` đặt `enableHiding: false`; `TaiKhoanView` truyền `khoaChonCot={khoaCot("tai-khoan", hoSo?.maNguoiDung)}`.

**Cách `DataTable` xử lý**:
- Cột ẩn được là cột có `getCanHide()` đúng và `header` là chuỗi. Chuỗi đó là nhãn trong danh sách. Cột có `header` không phải chuỗi thì luôn hiện và không được liệt kê.
- Cột đang ẩn là phần giao giữa danh sách đã lưu và các cột ẩn được. Phải tự lọc như vậy, vì `getIsVisible()` của TanStack không xét `enableHiding`: dữ liệu lưu có `hoTen` sẽ làm mất cột cố định.
- Truyền `state.columnVisibility` với giá trị `false` cho từng cột đang ẩn. Object này phải ổn định giữa các lần vẽ (`useMemo`). Bảng không bật tính năng dùng một object rỗng cố định, cũng là trạng thái mặc định của TanStack.
- `useCotAn` và `useMemo` luôn được gọi, trước nhánh trả về sớm khi lỗi, kể cả khi `khoaChonCot` là `undefined`.
- Ô dữ liệu dùng `row.getVisibleCells()`. `columnCount` lấy từ `getVisibleLeafColumns().length`.
- Nút hiện cả khi đang tải, khi rỗng và khi có lỗi mà vẫn còn dữ liệu cũ. Khi lỗi và không có dữ liệu thì không có bảng nên cũng không có nút.

**Cách `useCotAn` xử lý**:
- Ảnh chụp trạng thái cho `useSyncExternalStore` là chuỗi thô, rồi mới phân tích trong `useMemo`. Trả mảng mới mỗi lần sẽ gây vẽ lại vô hạn. Ảnh chụp phía server là `null`.
- Giá trị không phải mảng JSON được coi như rỗng; phần tử không phải chuỗi bị bỏ.
- `datAn` đọc giá trị mới nhất trong lưu trữ ngay lúc bấm rồi mới thêm hoặc bớt đúng một mã. Nhờ vậy hai tab không ghi đè nhau. Mã lạ được giữ nguyên, để Admin chuyển vai trò rồi quay lại không mất lựa chọn. Mảng rỗng thì xóa hẳn mục.
- Sự kiện `storage` của trình duyệt chỉ bắn ở tab khác, nên cần thêm một danh sách hàm lắng nghe trong module cho tab hiện tại. Sự kiện có `key` là `null` (xóa toàn bộ) cũng phải cập nhật.
- Mọi lần đọc và ghi bọc trong `try/catch`, kể cả lần đọc trong hàm chụp trạng thái. Ghi hoặc xóa hỏng thì giữ giá trị mới trong một `Map` của module, kể cả khi đó là mảng rỗng `[]`; nếu không, lựa chọn cũ còn trong lưu trữ sẽ hiện lại sau khi bấm "Hiện tất cả cột".
- `Map` được ưu tiên khi đọc. Mục trong đó bị bỏ khi một lần ghi sau thành công, hoặc khi có sự kiện `storage` cho đúng khóa đó (hay `key` là `null`): giá trị mới từ tab kia thắng.
- Nếu lần đọc ngay lúc bấm bị chặn thì không ghi vào `localStorage`, chỉ giữ trong `Map`, để khỏi đè mất lựa chọn đã lưu mà không đọc được.
- `khoa` là `undefined` thì trả danh sách rỗng, không đọc, không ghi, và hai hàm thay đổi không làm gì.

**Cách `DataTableColumnMenu` xử lý**:
- Nút: `Button` `variant="outline"`, `size="sm"`, icon trang trí `aria-hidden`. Chữ trên nút cũng là tên cho trình đọc màn hình.
- `DropdownMenuContent` mặc định rộng bằng nút, nên cần đặt `align="end"` và độ rộng theo nội dung.
- Mỗi mục gọi `event.preventDefault()` trong `onSelect` để danh sách không đóng, kể cả mục "Hiện tất cả cột".

**Value sourcing**:

| Hành động | Giá trị cần có | Nguồn |
|---|---|---|
| Hiện danh sách cột | Mã, nhãn, thứ tự cột | Định nghĩa cột từ `cotTaiKhoan(laAdmin)` |
| Hiện danh sách cột | Có cột "Tòa phụ trách" hay không | `laAdmin`, từ `vaiTro` của `useHoSo()` |
| Hiện chữ trên nút | N cột ẩn | Phần giao giữa danh sách đã lưu và cột ẩn được |
| Lưu lựa chọn | Tên bảng trong khóa | Hằng `"tai-khoan"` trong `TaiKhoanView` |
| Lưu lựa chọn | Mã người dùng trong khóa | `maNguoiDung` của `useHoSo()` (`HoSoResponse`) |

**Key invariants**:
- Cột "Họ tên" luôn hiện, bất kể dữ liệu lưu là gì.
- Số ô mỗi dòng, số tiêu đề, số ô khung chờ và `colSpan` luôn bằng nhau.
- Không truyền `khoaChonCot` thì `DataTable` không đọc và không ghi `localStorage`.

**Security model**: ẩn cột chỉ là cách hiển thị, không phải phân quyền. Server vẫn trả đủ trường theo vai trò như spec 0042 và 0044. `localStorage` chỉ chứa mã cột và mã người dùng nội bộ, không có tên, email, số điện thoại hay token.

**Critical test scenarios**:
- Luồng chính: Admin ẩn "Email" và "Tòa", bảng còn sáu cột, nút ghi "Cột (ẩn 2)", vẽ lại từ đầu vẫn còn sáu cột, kiểm **AC-1**, **AC-4**, **AC-5**, **AC-7**
- Vai trò: BQL thấy sáu mục, không có "Tòa phụ trách"; dữ liệu lưu có `toaNhaPhuTrach` không làm tăng N, kiểm **AC-1**, **AC-5**
- Cột cố định: ẩn hết bảy cột thì còn "Họ tên"; dữ liệu lưu có `hoTen` vẫn hiện cột này, kiểm **AC-2**, **AC-10**
- Về mặc định: bấm "Hiện tất cả cột" thì đủ cột, mục lưu bị xóa, mục này mờ đi và vẫn giữ focus, mũi tên xuống tới mục đầu, mũi tên lên tới mục cột cuối, kiểm **AC-6**, **AC-13**
- Hai người dùng: đổi `maNguoiDung` thì bảng về đủ cột, đổi lại thì còn lựa chọn cũ, kiểm **AC-8**
- Hai tab: bắn sự kiện `storage` thì bảng đổi theo; ghi sau khi tab khác đã đổi không làm mất thay đổi kia, kiểm **AC-9**
- Lưu trữ hỏng: `getItem` và `setItem` ném lỗi thì vẫn ẩn được cột; chuỗi `{hong` cho ra đủ cột; `removeItem` ném lỗi thì "Hiện tất cả cột" vẫn hiện đủ cột; `getItem` ném lỗi thì không gọi `setItem`, kiểm **AC-6**, **AC-10**
- Ghi hỏng rồi đồng bộ: sau một lần ghi hỏng, sự kiện `storage` cho đúng khóa làm bảng theo giá trị mới, kiểm **AC-9**, **AC-10**
- Cột mới: dữ liệu lưu `["email"]` cùng một cột chưa từng có thì cột đó hiện, kiểm **AC-11**
- Khung bảng: khi đang tải và khi rỗng, số ô và `colSpan` khớp số cột đang hiện, kiểm **AC-4**
- Lọc và API: ẩn cột "Vai trò" khi đang lọc theo vai trò không đổi URL và không gọi thêm API, kiểm **AC-12**
- Bảng khác: `DataTable` không có `khoaChonCot` không có nút "Cột", không đọc hay ghi `localStorage`, vẽ đủ ô, các test hiện có không phải sửa, kiểm **AC-14**

## Build plan

Theo Tracer Bullet: bước 1 làm một đường mỏng chạy thật từ nút bấm tới `localStorage` trên `/tai-khoan`, các bước sau làm dày thêm. Không có phần backend.

1. **Đường mỏng.** Thêm `columnVisibilityFeature`, viết `use-cot-an.ts` (đọc, ghi, tách khóa) và `data-table-column-menu.tsx`, thêm prop `khoaChonCot`, đổi sang `getVisibleCells()` và số cột đang hiện. Đặt `enableHiding: false` cho `hoTen` và bật ở `TaiKhoanView`. Tách `SkeletonRows` ra `data-table-skeleton.tsx` để `data-table.tsx` không dài thêm. Satisfies **AC-1**, **AC-2**, **AC-3**, **AC-4**, **AC-7**, **AC-8**, **AC-12**, **AC-14**.
2. **Hoàn thiện danh sách chọn.** Chữ "Cột (ẩn N)", mục "Hiện tất cả cột", focus và bàn phím, độ rộng danh sách. Satisfies **AC-5**, **AC-6**, **AC-13**.
3. **Lưu trữ bền.** Lọc dữ liệu hỏng và mã lạ, dự phòng trong bộ nhớ, đồng bộ giữa các tab. Satisfies **AC-9**, **AC-10**, **AC-11**.
4. **Test và tài liệu.** Viết test cho `use-cot-an`, `data-table` và `tai-khoan-view` theo các kịch bản trên, kèm `expectNoA11yViolations` khi danh sách đang mở. Mock `useHoSo` trong `tai-khoan-view.test.tsx` cần thêm `maNguoiDung`, và mỗi test cần dọn `localStorage`. Bổ sung `khoaChonCot` và `enableHiding` vào mục "Bảng danh sách" của `frontend/design.md`. Chạy `pnpm typecheck`, `pnpm lint`, `pnpm format:check`, `pnpm build`. Satisfies **AC-4**, **AC-13**, **AC-14**.

## Consequences

**Positive**:
- Người dùng tự làm gọn bảng và không phải chọn lại mỗi lần vào.
- Bảng khác bật được bằng một prop, cùng một cách dùng.

**Negative / tradeoffs**:
- Lựa chọn không theo người dùng sang máy khác hay trình duyệt khác.
- Mã cột trở thành dữ liệu được lưu lâu dài, nên đổi tên phải cân nhắc.
- Lần đầu vào trên màn hình nhỏ vẫn phải cuộn ngang, vì mặc định là đủ cột.
- Mỗi người dùng để lại một mục nhỏ trong trình duyệt dùng chung, và không có gì tự dọn.
- Người dùng có thể ẩn "Trạng thái" rồi không thấy tài khoản bị khóa; con số trên nút là lời nhắc duy nhất.

**Neutral**:
- Không migration, không biến môi trường, không thư viện mới, `openapi.json` và ma trận `muc-chuc-nang.ts` giữ nguyên.
- Đây là lần đầu dự án dùng `localStorage`; tiền tố `chungcu:` dành cho các khóa sau này.

## Follow-up

- [ ] Bật cho các bảng nhiều cột khác (ví dụ `/thong-bao-phi`, `/nhat-ky`) khi có người cần.
