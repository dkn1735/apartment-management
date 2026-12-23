# Scope: Hệ thống Quản lý Chung cư

Hệ thống quản lý vận hành chung cư cho ban quản lý (BQL), kỹ thuật, kế toán, ban quản trị (BQT) và cư dân: căn hộ, cư trú, điện nước, phí, thanh toán, sự cố, bảo trì, tiện ích, thông báo, khảo sát và báo cáo. Đồ án IT3930 của nhóm 2 người, backend Java Spring Boot, frontend NextJS, cơ sở dữ liệu PostgreSQL. Đợt này làm nền tảng và phân hệ Xác thực & Bảo mật trước, rồi tới UC01 Căn hộ & Tòa nhà, UC02 Cư trú & Nhân khẩu, UC03 Chỉ số tiêu thụ và UC04 Tài chính & Công nợ (chỉ đối soát tiền mặt) và UC05 Thanh toán trực tuyến, tiếp theo là UC06 Service Desk; 6 phân hệ nghiệp vụ còn lại nằm ở mục Deferred.

**Build approach:** Tracer Bullet (mỗi lát cắt chạy thật xuyên suốt DB, API và giao diện; lát sau làm dày thêm một đoạn của đường đã chạy).
**Workflow:** Beta (sau `/develop` chạy `/check verify`, rồi `/test`). Đây là mức kỹ lưỡng mặc định của dự án. Từ tính năng 17 trở đi, mỗi tính năng đi theo năm bước: `/architect` một spec cho cả backend lẫn frontend, `/develop <feature> backend`, `/check verify <feature> backend` (chỉ API và database), `/develop <feature> frontend`, rồi `/check verify <feature>` cho cả hai phần; sau đó `/test` như cũ. Nhánh git theo phân hệ (`feat/<phân hệ>`, ví dụ `feat/cutru`), mỗi tính năng nhỏ trong phân hệ là một commit khi xong cả backend lẫn frontend. `/architect` là điểm dừng đầu tiên nên ghé khi một tính năng còn quyết định chưa chốt, nhưng bạn có thể bỏ qua nếu đã biết cách làm. Tính năng nào cũng có thể mang tag riêng (ví dụ `· GA`) để làm kỹ hơn hoặc nhẹ hơn.

_Đây là gợi ý để việc xây dựng có trật tự, không phải yêu cầu bắt buộc. Bỏ qua phần nào không hợp: nếu bạn đã biết cách làm một tính năng, cứ dùng `/develop` và bỏ qua `/architect`. Bạn là người quyết định khi nào một tính năng là `done`._

Tài liệu nguồn: `sql/database_schema_quan_ly_chung_cu.sql` (38 bảng) và `docs/danh_sach_dac_ta_api_quan_ly_chung_cu.xlsx` (80 API, phân hệ Xác thực gồm API-AUTH-01 đến API-AUTH-05).

## At a glance

| #   | Feature                              | Phase      | Status      |
| --- | ------------------------------------ | ---------- | ----------- |
| 1   | Stack & kiến trúc                    | Foundation | done        |
| 2   | Quy chuẩn code & công cụ             | Foundation | done        |
| 3   | Mô hình dữ liệu                      | Foundation | done        |
| 4   | Design system & nền tảng giao diện   | Foundation | done        |
| 5   | Đăng nhập & trang hồ sơ              | Slice 1    | done        |
| 6   | Làm mới phiên & đăng xuất            | Slice 2    | done        |
| 7   | Phân quyền theo vai trò & bố cục app | Slice 3    | done        |
| 8   | Ghi nhật ký kiểm toán dùng chung     | Slice 4    | done        |
| 9   | Màn hình tra cứu nhật ký kiểm toán   | Slice 5    | done        |
| 10  | Đổi mật khẩu                         | Slice 6    | done        |
| 11  | Quản lý tài khoản (Admin)            | Slice 7    | done        |
| 12  | Khóa tạm khi đăng nhập sai nhiều lần | Slice 8    | done        |
| 13  | Quên mật khẩu qua email              | Slice 9    | done        |
| 14  | Tòa nhà, tầng & khu vực dùng chung   | Slice 10   | done        |
| 15  | Tìm kiếm & quản lý căn hộ            | Slice 11   | done        |
| 16  | Tạm dừng quyền tiện ích căn hộ       | Slice 12   | done        |
| 17  | Hồ sơ cư trú căn hộ                  | Slice 13   | done        |
| 18  | Đề nghị cư trú & tra cứu hồ sơ       | Slice 14   | done        |
| 19  | Phương tiện gửi xe căn hộ            | Slice 15   | done        |
| 20  | Danh mục & quản lý đồng hồ           | Slice 16   | done        |
| 21  | Ghi & sửa chỉ số hằng tháng          | Slice 17   | done        |
| 22  | Đồng hồ lỗi & xác minh ngoại lệ      | Slice 18   | done        |
| 23  | Tổng hợp chỉ số cho kế toán          | Slice 19   | done        |
| 24  | Ảnh minh chứng chỉ số                | Slice 20   | done        |
| 25  | Gán nhân viên vào tòa nhà            | Slice 21   | done        |
| 26  | Biểu phí dịch vụ                     | Slice 22   | done        |
| 27  | Tính thông báo phí kỳ (bản nháp)     | Slice 23   | done        |
| 28  | Tra cứu thông báo phí                | Slice 24   | done        |
| 29  | Phát hành thông báo phí hàng loạt    | Slice 25   | done        |
| 30  | Thu tiền mặt, đối soát & gạch nợ     | Slice 26   | in-progress |
| 31  | Thanh toán trực tuyến (UC05)         | Slice 27   | done        |
| 32  | Giới hạn đăng nhập theo IP           | Slice 28   | done        |
| 33  | Giới hạn quên mật khẩu theo IP       | Slice 29   | done        |
| 34  | Admin xem & gỡ sớm IP bị chặn        | Slice 30   | done        |
| 35  | Xem IP đang đếm (sắp bị chặn)        | Slice 31   | done        |
| 36  | Xóa bộ đếm IP đang đếm               | Slice 32   | done        |
| 37  | Cảnh báo chủ động khi IP sắp bị chặn | Slice 33   | done        |
| 38  | Tùy chọn nhận cảnh báo IP của Admin  | Slice 34   | done |
| 39  | Email tóm tắt khi cảnh báo IP vượt trần | Slice 35 | done |
| 40  | Gửi & theo dõi phiếu yêu cầu hỗ trợ  | Slice 36   | done |
| 41  | Tệp ảnh, video đính kèm phiếu        | Slice 37   | in-progress |
| 42  | Công tắc riêng cho thư tóm tắt cảnh báo IP | Slice 38 | done |
| 43  | Nâng trần hoặc gộp thư cảnh báo IP theo đợt | Slice 39 | done |
| 44  | Thu hẹp phạm vi tài khoản của BQL theo tòa | Slice 40 | done |
| 45  | Ô lọc Tòa cho Admin trên `/tai-khoan` | Slice 41 | done |
| 46  | Lọc nhân viên theo tòa phụ trách trên `/tai-khoan` | Slice 42 | done |
| 47  | Sắp tòa cư trú theo tên trong danh sách tài khoản | Slice 43 | in-progress |
| 48  | Ẩn hoặc hiện cột trên bảng tài khoản | Slice 44 | done |
| 49  | Ẩn cư dân cũ khỏi danh sách tài khoản của tòa | Slice 45 | done |

## Foundations

### 1. Stack & kiến trúc · done

Bạn đã chọn Spring Boot, NextJS và PostgreSQL. Phần còn phải chốt: phiên bản, cách tổ chức repo, cách backend nói chuyện với database và chạy migration, quy chuẩn API (dạng response chung, mã lỗi, phân trang) và cách chạy cả ba phần trên máy local.
**Done when:** quyết định được ghi trong một spec, và bộ khung rỗng (backend, frontend, database) khởi động được trên máy local và build thành công.
spec [0001](../specs/0001-stack-kien-truc/index.md) · code in `backend/`, `frontend/`, `docker-compose.yml`, `docker-compose.prod.yml`

- [x] Decide the stack (spec): `/architect stack & kiến trúc`
- [x] Scaffold from the decision: `/develop stack & kiến trúc`

### 2. Quy chuẩn code & công cụ · done

Ghi lại quy ước code và chọn công cụ lint, format, kiểm tra trước khi commit, dựa trên bộ khung thật sau khi scaffold.
**Done when:** `AGENTS.md` ở thư mục gốc mô tả đúng stack thật, và lint, format, pre-commit chạy sạch cho cả backend lẫn frontend.
code in `AGENTS.md`, `lefthook.yml`, `.github/workflows/ci.yml`, `frontend/eslint.config.mjs`, `backend/pom.xml`

- [x] Capture conventions + tooling choices: `/audit`

### 3. Mô hình dữ liệu · done

Đưa schema có sẵn (38 bảng) vào migration, và bổ sung những gì phân hệ xác thực cần mà schema chưa có: nơi lưu refresh token và mã đặt lại mật khẩu, bộ đếm đăng nhập sai, cách biểu diễn vai trò Admin và Bảo vệ (API có nhắc nhưng chưa có bảng). Mô hình dữ liệu là thứ tốn kém nhất nếu phải làm lại, nên chốt sớm.
**Done when:** migration tạo đủ schema trên database trống, các bổ sung cho xác thực có mặt, và có dữ liệu mẫu (seed) cho ít nhất một tài khoản mỗi vai trò.
spec [0002](../specs/0002-mo-hinh-du-lieu/index.md) · code in `backend/src/main/resources/db/`, `backend/src/test/java/vn/edu/hust/chungcu/SchemaMigrationTest.java`

- [x] Design it (spec): `/architect mô hình dữ liệu`
- [x] Build it: `/develop mô hình dữ liệu`
  - [x] Đường mỏng định danh: V1, profile `seed`, seed tài khoản, khung test (AC-3, AC-4, AC-5, AC-6, AC-7)
  - [x] Không gian và cư trú: V2, seed tòa nhà và hồ sơ cư trú, test chạy lại seed (AC-2, AC-5, AC-6, AC-8)
  - [x] Các nhóm còn lại: V3 đến V9 (AC-1, AC-2, AC-5)
  - [x] Khóa lại: test toàn schema, collation, README (AC-1, AC-2, AC-9)
- [x] Verify it: `/check verify mô hình dữ liệu`
- [x] Test it: `/test mô hình dữ liệu`

### 4. Design system & nền tảng giao diện · done

Ngôn ngữ hình ảnh, bố cục và các component nền (form, nút, bảng, thông báo lỗi) bằng tiếng Việt, để mọi màn hình sau trông thống nhất và dùng được bằng bàn phím.
**Done when:** `design.md` mô tả chữ, màu, khoảng cách, component; các component nền xử lý focus, bàn phím, trạng thái lỗi và trạng thái đang tải.
spec [0003](../specs/0003-design-system-giao-dien/index.md) · code in `frontend/design.md`, `frontend/src/app/globals.css`, `frontend/src/components/`, `frontend/src/lib/`, `frontend/src/app/dev/`

- [x] Design it (spec): `/architect design system & nền tảng giao diện`
- [x] Build it: `/develop design system & nền tảng giao diện`
  - [x] Đường mỏng: token, font, hạ tầng test, form có lỗi API, `/dev/ui` (AC-1, AC-2, AC-5, AC-6, AC-7, AC-14, AC-15, AC-16, AC-17, AC-18, AC-19)
  - [x] Form và phản hồi đủ bộ: các loại ô, toast, hộp thoại xác nhận, trang lỗi (AC-3, AC-4, AC-5, AC-6, AC-8, AC-13)
  - [x] Hiển thị dữ liệu: DataTable, định dạng, ô số liệu, mảng tối đầu trang (AC-3, AC-9, AC-10, AC-11)
  - [x] Khung app và khóa lại: AppShell, `/dev/ui/shell`, hoàn thiện `design.md` (AC-1, AC-3, AC-4, AC-12, AC-14)
- [x] Verify it: `/check verify design system & nền tảng giao diện`
- [x] Test it: `/test design system & nền tảng giao diện`

## Slice 1: Đăng nhập & trang hồ sơ

### 5. Đăng nhập & trang hồ sơ · done · GA

Đường chạy mỏng nhất xuyên mọi tầng (cũng chính là walking skeleton): người dùng đăng nhập bằng số điện thoại hoặc email và mật khẩu, nhận access token và refresh token, vào trang hồ sơ được bảo vệ (API-AUTH-01, API-AUTH-03). Spec này là spec gốc của phân hệ: chốt cách cấp và kiểm tra token, cách lưu token phía trình duyệt, cách băm mật khẩu. Các lát sau dựa vào nó.
**Done when:** tài khoản seed đăng nhập được trên màn hình NextJS và thấy hồ sơ của mình (họ tên, vai trò, phạm vi tòa nhà hoặc căn hộ); sai mật khẩu hoặc tài khoản `Tạm khóa` bị từ chối với thông báo rõ ràng; vào trang được bảo vệ khi chưa đăng nhập thì bị chuyển về trang đăng nhập.
spec [0004](../specs/0004-dang-nhap-ho-so/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `frontend/src/app/dang-nhap/`, `frontend/src/app/(app)/`, `frontend/src/proxy.ts`

- [x] Design it (spec): `/architect đăng nhập & trang hồ sơ`
- [x] Build it: `/develop đăng nhập & trang hồ sơ`
  - [x] Đường mỏng: đăng nhập bằng số điện thoại tới trang hồ sơ, JWT trong cookie, chống CSRF, `proxy.ts` (AC-1, AC-7, AC-10, AC-11, AC-13)
  - [x] Làm dày đăng nhập: chuẩn hóa tài khoản, sai thông tin, tài khoản khóa, ghi phiên, nâng hash, log (AC-2, AC-3, AC-4, AC-5, AC-6, AC-16)
  - [x] Làm dày hồ sơ: phạm vi, chi tiết vai trò, khóa giữa chừng, trang `/ho-so` đủ phần (AC-8, AC-9, AC-14)
  - [x] Giao diện đăng nhập đủ và khóa lại: xử lý 401 toàn cục, thông báo lý do, a11y, README (AC-12, AC-13, AC-15)
- [x] Verify it: `/check verify đăng nhập & trang hồ sơ`
- [x] Test it: `/test đăng nhập & trang hồ sơ`
- [x] Review it (fresh model): `/check review đăng nhập & trang hồ sơ`
- [x] Document it: `/document đăng nhập & trang hồ sơ`

## Slice 2: Làm mới phiên & đăng xuất

### 6. Làm mới phiên & đăng xuất · done

Gia hạn phiên bằng refresh token mà không cần nhập lại mật khẩu (API-AUTH-02), và đăng xuất thì thu hồi refresh token. Dựa trên spec của tính năng 5.
**Done when:** access token hết hạn được làm mới âm thầm khi người dùng đang thao tác; sau khi đăng xuất, refresh token cũ không dùng được nữa; refresh token hết hạn hoặc bị thu hồi thì người dùng phải đăng nhập lại.
spec [0005](../specs/0005-lam-moi-phien-dang-xuat/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `backend/src/main/resources/db/migration/V10__phien_bat_dau_luc.sql`, `frontend/src/lib/api/refresh.ts`, `frontend/src/app/(app)/menu-nguoi-dung.tsx`

- [x] Design it (spec): `/architect làm mới phiên & đăng xuất`
- [x] Build it: `/develop làm mới phiên & đăng xuất`
  - [x] Đường mỏng: làm mới âm thầm khi access token hết hạn, V10, middleware gửi lại request (AC-1, AC-7, AC-9, AC-10, AC-12)
  - [x] Làm dày làm mới: hết hạn, trần 30 ngày, dùng lại token cũ, khoan dung 10 giây, khóa tài khoản, khóa theo họ phiên (AC-2, AC-3, AC-4, AC-5, AC-6, AC-11, AC-16)
  - [x] Đăng xuất xuyên suốt: endpoint, menu người dùng, thông báo ở trang đăng nhập (AC-8, AC-13, AC-14)
  - [x] Dọn dẹp phiên cũ hằng ngày (AC-15)
  - [x] Làm mới chịu được response bị mất: token kế tiếp HMAC, khoan dung 30 giây trả lại token đang sống, keepalive, bỏ chờ 400 ms (AC-1, AC-3, AC-4, AC-5, AC-6, AC-10, AC-16, AC-17)
- [x] Verify it: `/check verify làm mới phiên & đăng xuất`
- [x] Test it: `/test làm mới phiên & đăng xuất`
- [x] Review it (fresh model): `/check review làm mới phiên & đăng xuất`
- [x] Document it: `/document làm mới phiên & đăng xuất`

## Slice 3: Phân quyền theo vai trò & bố cục app

### 7. Phân quyền theo vai trò & bố cục app · done

Một cách phân quyền dùng chung cho cả 80 API: xác định vai trò từ các bảng con (NhanVienBQL, NhanVienKyThuat, KeToan, ThanhVienBanQuanTri, CuDan) cùng Admin, chặn mỗi endpoint theo cột RBAC trong file đặc tả, và bố cục app NextJS có menu theo vai trò. Phân hệ nào sau này cũng dựa vào nó.
**Done when:** mỗi vai trò chỉ thấy menu và gọi được API của mình; gọi API không đủ quyền trả về 403 và giao diện hiện trang báo không có quyền; một người có nhiều vai trò vẫn được xử lý đúng.
spec [0006](../specs/0006-phan-quyen-bo-cuc-app/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/phanquyen/`, `backend/src/main/java/vn/edu/hust/chungcu/canho/`, `frontend/src/lib/phan-quyen/`, `frontend/src/app/(app)/`

- [x] Design it (spec): `/architect phân quyền theo vai trò & bố cục app`
- [x] Build it: `/develop phân quyền theo vai trò & bố cục app`
  - [x] Đường mỏng: `@ChoPhep`, interceptor, `GET /buildings`, menu từ hồ sơ, trang `/toa-nha` tối thiểu (AC-2, AC-7, AC-10, AC-15)
  - [x] Làm dày backend: test bắt buộc khai, `PublicPaths.CONG_KHAI`, log, OpenAPI, helper phân trang, service phạm vi (AC-1, AC-3, AC-4, AC-5, AC-6, AC-7, AC-8, AC-9)
  - [x] Làm dày giao diện: ma trận đủ, chặn trang, `KhongCoQuyen`, trạng thái đang tải và lỗi (AC-10, AC-11, AC-12, AC-13, AC-15)
  - [x] Trang Tổng quan và khóa lại: trang `/`, a11y, `verify.md`, README (AC-14, AC-16)
- [x] Verify it: `/check verify phân quyền theo vai trò & bố cục app`
- [x] Test it: `/test phân quyền theo vai trò & bố cục app`
- [x] Review it (fresh model): `/check review phân quyền theo vai trò & bố cục app`

## Slice 4: Ghi nhật ký kiểm toán dùng chung

### 8. Ghi nhật ký kiểm toán dùng chung · done

Cơ chế ghi vào NhatKyHeThong mà mọi phân hệ cắm vào được, đặt trước các tính năng tạo ra sự kiện cần ghi. Đợt này ghi các sự kiện xác thực: đăng nhập thành công và thất bại, đăng xuất, đổi mật khẩu, khóa và mở khóa tài khoản.
**Done when:** mỗi sự kiện xác thực tạo đúng một dòng log có người thực hiện, loại thao tác, đối tượng và chi tiết thay đổi; không ghi mật khẩu hay token vào log; ghi log lỗi không làm hỏng thao tác chính.
spec [0007](../specs/0007-nhat-ky-kiem-toan-dung-chung/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/nhatky/`, `backend/src/main/resources/db/migration/V11__nhat_ky_he_thong.sql`, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/`

- [x] Design it (spec): `/architect ghi nhật ký kiểm toán dùng chung`
- [x] Build it: `/develop ghi nhật ký kiểm toán dùng chung`
  - [x] Đường mỏng: V11, `NhatKyService.ghi` trong transaction riêng, gắn đăng nhập thành công và thất bại (AC-1, AC-2, AC-3, AC-10)
  - [x] Ghi sau commit: đăng xuất và phát hiện dùng lại token (AC-4, AC-5, AC-6)
  - [x] Chịu lỗi và giữ bí mật: log ERROR, chặn tên khóa nhạy cảm, test quét, trigger và CHECK (AC-7, AC-8, AC-9)
- [x] Verify it: `/check verify ghi nhật ký kiểm toán dùng chung`
- [x] Test it: `/test ghi nhật ký kiểm toán dùng chung`

## Slice 5: Màn hình tra cứu nhật ký kiểm toán

### 9. Màn hình tra cứu nhật ký kiểm toán · done

Admin, BQT và BQL xem lịch sử thao tác có phân trang (API-AUTH-05). Dựa trên spec của tính năng 8.
**Done when:** người có quyền xem được danh sách log mới nhất trước, phân trang và lọc theo người dùng, loại thao tác, khoảng thời gian; vai trò khác bị chặn; trạng thái rỗng và lỗi hiển thị đúng.
spec [0007](../specs/0007-nhat-ky-kiem-toan-dung-chung/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/nhatky/`, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/NguoiDungTraCuuService.java`, `frontend/src/app/(app)/nhat-ky/`

- [x] Build it: `/develop màn hình tra cứu nhật ký kiểm toán`
  - [x] API đọc: danh sách có bộ lọc, danh mục loại thao tác, họ tên theo lô (AC-11, AC-12, AC-13, AC-14)
  - [x] Màn hình `/nhat-ky`: bảng, bộ lọc trên URL, trạng thái rỗng và lỗi, mục menu (AC-11, AC-12, AC-14)

## Slice 6: Đổi mật khẩu

### 10. Đổi mật khẩu · done

Người dùng đã đăng nhập đổi mật khẩu sau khi nhập đúng mật khẩu cũ (API-AUTH-04). Dựa trên spec của tính năng 5 và 8.
**Done when:** sai mật khẩu cũ bị từ chối; mật khẩu mới phải đạt quy tắc độ mạnh; đổi xong thì các phiên khác bị thu hồi và có dòng nhật ký kiểm toán.
không có spec riêng (build theo API-AUTH-04 trong `docs/danh_sach_dac_ta_api_quan_ly_chung_cu.xlsx`, spec 0004, 0005, 0007) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/service/DoiMatKhauService.java`, `backend/src/main/java/vn/edu/hust/chungcu/auth/service/GhiMatKhauMoiService.java`, `frontend/src/app/(app)/doi-mat-khau/`

- [x] Build it: `/develop đổi mật khẩu`
  - [x] API `PUT /api/v1/auth/change-password`: kiểm mật khẩu cũ, quy tắc độ mạnh, thu hồi phiên khác, nhật ký `AUTH_DOI_MAT_KHAU`
  - [x] Trang `/doi-mat-khau`, lối vào từ menu người dùng và trang hồ sơ

## Slice 7: Quản lý tài khoản (Admin)

### 11. Quản lý tài khoản (Admin) · done

Admin hoặc BQL tạo tài khoản cho từng vai trò, gán vai trò, khóa và mở khóa (trangThaiTaiKhoan). Đây là cách duy nhất để có tài khoản, vì cư dân không tự đăng ký.
**Done when:** Admin tìm, tạo, sửa, khóa và mở khóa tài khoản trên màn hình; trùng số điện thoại, email hoặc CCCD bị báo lỗi rõ; tài khoản bị khóa không đăng nhập được và mất phiên đang có; mọi thay đổi có nhật ký kiểm toán.
spec [0008](../specs/0008-quan-ly-tai-khoan/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `backend/src/main/resources/db/migration/V12__quan_ly_tai_khoan.sql`, `frontend/src/app/(app)/tai-khoan/`, `frontend/src/lib/tai-khoan.ts`

- [x] Design it (spec): `/architect quản lý tài khoản (admin)`
- [x] Build it: `/develop quản lý tài khoản (admin)`
  - [x] Đường mỏng: V12, tạo tài khoản đủ bảy vai trò, mật khẩu tạm, danh sách tối thiểu, `/tai-khoan` và `/tai-khoan/moi` (AC-1, AC-2, AC-4, AC-16, AC-17, AC-18)
  - [x] Bắt đổi mật khẩu xuyên suốt: claim, interceptor, cấp lại access token, chuyển trang (AC-13, AC-14)
  - [x] Chi tiết, sửa thông tin và vai trò: trùng thông tin, `phienBan`, gỡ vai trò bị chặn, trang chi tiết (AC-3, AC-6, AC-7, AC-8, AC-9, AC-16)
  - [x] Trạng thái và đặt lại mật khẩu: thu hồi phiên, tự bảo vệ, Admin cuối, khóa dòng (AC-9, AC-10, AC-11, AC-12, AC-16)
  - [x] Phạm vi BQL, tìm kiếm đủ, khóa lại: cư dân thuần, `unaccent`, a11y, `verify.md` (AC-5, AC-15, AC-16, AC-17)
- [x] Verify it: `/check verify quản lý tài khoản (admin)`
- [x] Test it: `/test quản lý tài khoản (admin)`

## Slice 8: Khóa tạm khi đăng nhập sai nhiều lần

### 12. Khóa tạm khi đăng nhập sai nhiều lần · done

Chặn dò mật khẩu: sai liên tiếp N lần thì tạm khóa đăng nhập trong một khoảng thời gian. Cần chốt ngưỡng, thời gian khóa, và cách phân biệt với trạng thái `Tạm khóa` do Admin đặt.
**Done when:** vượt ngưỡng thì đăng nhập bị chặn kể cả khi nhập đúng mật khẩu, tới hạn thì tự mở; đăng nhập đúng thì bộ đếm về 0; Admin mở khóa sớm được; thông báo lỗi không tiết lộ tài khoản có tồn tại hay không.
spec [0009](../specs/0009-khoa-tam-dang-nhap-sai/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/` (KhoaTam\*, MoKhoaDangNhapService) và `frontend/src/app/dang-nhap/`, `frontend/src/app/(app)/tai-khoan/[ma]/`

- [x] Design it (spec): `/architect khóa tạm khi đăng nhập sai nhiều lần`
- [x] Build it: `/develop khóa tạm khi đăng nhập sai nhiều lần`
  - [x] Đường mỏng cho tài khoản thật: giữ lượt, 429 kèm `Retry-After`, cửa sổ 15 phút, câu báo số phút (AC-1, AC-2, AC-3, AC-4, AC-7, AC-13, AC-15, AC-18)
  - [x] Định danh ảo và chạy song song: bảng `dang_nhap_sai_dinh_danh`, phản hồi giống hệt, xóa khi định danh có chủ, test 20 luồng (AC-5, AC-6, AC-7, AC-19)
  - [x] Phía người quản lý: `khoaTamDen`, `DELETE .../login-lock`, đặt lại mật khẩu xóa khóa, thẻ Trạng thái và bảo mật (AC-8, AC-9, AC-10, AC-14, AC-16)
  - [x] Nhật ký, log, job dọn và khóa lại: hai loại nhật ký mới, trang `/nhat-ky`, câu gợi ý, a11y, `verify.md` (AC-11, AC-12, AC-13, AC-14, AC-17)
- [x] Verify it: `/check verify khóa tạm khi đăng nhập sai nhiều lần`
- [x] Test it: `/test khóa tạm khi đăng nhập sai nhiều lần`

## Slice 9: Quên mật khẩu qua email

### 13. Quên mật khẩu qua email · done · GA

Người dùng nhận link hoặc mã đặt lại mật khẩu qua email. Kéo theo việc chọn cách gửi email, nên cần một quyết định riêng.
**Done when:** yêu cầu đặt lại gửi email có link hoặc mã dùng một lần và có hạn; dùng xong hoặc hết hạn thì không dùng lại được; phản hồi giống nhau dù email có tồn tại hay không; đặt lại xong thì mọi phiên cũ bị thu hồi.
spec [0010](../specs/0010-quen-mat-khau-email/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/` (`QuenMatKhau*`), `common/email/`, `frontend/src/app/quen-mat-khau/`, `frontend/src/app/dat-lai-mat-khau/`

- [x] Design it (spec): `/architect quên mật khẩu qua email`
- [x] Build it: `/develop quên mật khẩu qua email`
  - [x] Đường mảnh từ trang tới hộp thư: `V14`, cấu hình mail và `AppProperties`, Mailpit, `EmailSender`, gửi sau commit, `request` và `confirm` cơ bản, hai trang tối thiểu, GreenMail (AC-1, AC-7, AC-14)
  - [x] Không lộ tài khoản và giới hạn: phản hồi giống nhau, chuẩn hóa email, SMTP hỏng, 60 giây, 5 lần/giờ, trần chung, một link mở (AC-2, AC-3, AC-4, AC-5)
  - [x] An toàn của token và các luồng khác: `check`, một lỗi cho mọi token hỏng, một lần dùng, thứ tự khóa, hủy link khi đổi mật khẩu, khóa hay sửa email (AC-6, AC-8, AC-9, AC-10)
  - [x] Nhật ký, job dọn và khóa lại giao diện: hai loại nhật ký, dọn 7 ngày, trạng thái và a11y của hai trang, `Referrer-Policy`, `verify.md` (AC-11, AC-12, AC-13, AC-15)
- [x] Verify it: `/check verify quên mật khẩu qua email`
- [x] Test it: `/test quên mật khẩu qua email`
- [x] Review it (fresh model): `/check review quên mật khẩu qua email`
- [x] Document it: `/document quên mật khẩu qua email`

## Slice 10: Tòa nhà, tầng & khu vực dùng chung

### 14. Tòa nhà, tầng & khu vực dùng chung · done

Phần đầu của UC01. BQL xem danh mục tòa nhà (số tầng, số căn hộ), thêm tòa nhà và thêm tầng; BQL và kỹ thuật xem danh mục khu vực dùng chung (API-UC01-01 đến 04, API-UC01-10). Đây là khung không gian mà mọi phân hệ sau dựa vào.
**Done when:** BQL thêm được tòa nhà và tầng, mã trùng hoặc tầng sai quan hệ phân cấp bị từ chối với mã lỗi rõ ràng; danh mục tòa nhà, tầng và khu vực dùng chung hiện đúng cho đúng vai trò, trên cả API lẫn giao diện.
spec [0011](../specs/0011-toa-nha-tang-khu-vuc/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/canho/`, `backend/src/main/resources/db/migration/V15__toa_nha_tang.sql`, `frontend/src/app/(app)/toa-nha/`, `frontend/src/app/(app)/khu-vuc-chung/`

- [x] Design it (spec): `/architect tòa nhà, tầng & khu vực dùng chung`
- [x] Build it: `/develop tòa nhà, tầng & khu vực dùng chung`
  - [x] Đường mỏng thêm tòa: V15, `ToaNhaGhi`, `POST /buildings`, nhật ký, dialog trên `/toa-nha` (AC-1, AC-2, AC-3, AC-6, AC-7, AC-13, AC-14, AC-15, AC-19)
  - [x] Chi tiết tòa và danh sách tầng: `GET /buildings/{id}`, `GET .../floors`, mở UC01-01 cho Kỹ thuật, trang `/toa-nha/[maToaNha]` (AC-8, AC-9, AC-10, AC-16)
  - [x] Thêm tầng dưới khóa dòng, dialog xác nhận và xử lý 422, test chạy song song (AC-4, AC-5, AC-7, AC-14, AC-17)
  - [x] Khu vực dùng chung: seed `R__seed_02_khong_gian.sql`, `GET /common-areas`, trang `/khu-vuc-chung` (AC-11, AC-12, AC-13, AC-18)
- [x] Verify it: `/check verify tòa nhà, tầng & khu vực dùng chung`
- [x] Test it: `/test tòa nhà, tầng & khu vực dùng chung`

## Slice 11: Tìm kiếm & quản lý căn hộ

### 15. Tìm kiếm & quản lý căn hộ · done

BQL, kế toán và BQT tìm căn hộ có phân trang theo tòa, tầng, diện tích, trạng thái sử dụng; BQL tạo và sửa căn hộ; BQL và cư dân xem chi tiết căn hộ (API-UC01-05 đến 08). Phần nhân khẩu, phương tiện, đồng hồ trong trang chi tiết chỉ hiện khi UC02 và UC03 đã có.
**Done when:** tìm và lọc trả đúng kết quả có phân trang; mã căn hộ trùng hoặc không hợp lệ theo tầng bị từ chối; cư dân chỉ xem được căn hộ của mình; sửa diện tích và trạng thái sử dụng được ghi nhật ký kiểm toán.

spec [0012](../specs/0012-tim-kiem-quan-ly-can-ho/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/canho/`, `backend/src/main/resources/db/migration/V16__can_ho.sql`, `backend/src/main/resources/db/seed/R__seed_03_can_ho.sql`, `frontend/src/app/(app)/can-ho/`, `frontend/src/app/(app)/can-ho-cua-toi/`

- [x] Design it (spec): `/architect tìm kiếm & quản lý căn hộ`
- [x] Build it: `/develop tìm kiếm & quản lý căn hộ`
  - [x] Đường mỏng danh sách căn: `GET /apartments` có phân trang, sort, trang `/can-ho` (AC-1, AC-4, AC-15, AC-21)
  - [x] Tạo căn: V16, mã do server ghép, `POST /apartments`, kiểm trùng và chạy song song, nhật ký, dialog "Thêm căn hộ" (AC-7, AC-8, AC-9, AC-10, AC-14, AC-18)
  - [x] Bộ lọc và seed: `R__seed_03_can_ho.sql`, sửa 4 assert seed, lọc tòa, tầng, diện tích, trạng thái, `q` trên URL (AC-1, AC-2, AC-3, AC-16, AC-17)
  - [x] Chi tiết và sửa: `GET` và `PUT /apartments/{id}` dưới khóa dòng, nhật ký cũ mới, trang `/can-ho/[maCanHo]` (AC-5, AC-6, AC-11, AC-12, AC-13, AC-14, AC-19)
  - [x] Căn hộ của tôi: `/can-ho-cua-toi` và trang chi tiết của cư dân (AC-6, AC-19, AC-20, AC-21)
- [x] Verify it: `/check verify tìm kiếm & quản lý căn hộ`
- [x] Test it: `/test tìm kiếm & quản lý căn hộ`

## Slice 12: Tạm dừng quyền tiện ích căn hộ

### 16. Tạm dừng quyền tiện ích căn hộ · done

BQL hoặc kế toán bật, tắt cờ tạm dừng tiện ích của một căn hộ khi nợ phí quá hạn (API-UC01-09). Cần chốt cờ này bật tay hay tự động theo công nợ (UC04 chưa có), và ai được mở khóa.
**Done when:** người có quyền bật và tắt được cờ kèm lý do, thay đổi được ghi nhật ký kiểm toán, và trạng thái cờ hiện trên trang chi tiết căn hộ để phân hệ tiện ích (UC09) đọc được sau này.

spec [0013](../specs/0013-tam-dung-tien-ich-can-ho/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/canho/`, `frontend/src/app/(app)/can-ho/`

- [x] Design it (spec): `/architect tạm dừng quyền tiện ích căn hộ`
- [x] Build it: `/develop tạm dừng quyền tiện ích căn hộ`
  - [x] Đường mỏng tạm dừng: V17, `TamDungTienIchService` dưới khóa dòng, `PATCH /facility-suspension`, 409 khi không đổi, nhật ký hai loại, nút và dialog trên `/can-ho/[maCanHo]` (AC-1, AC-2, AC-3, AC-4, AC-5, AC-7, AC-10, AC-13, AC-15, AC-17)
  - [x] Hiện lần đổi: `lanDoiTienIch` có họ tên trên mọi response căn, ẩn người đổi với cư dân, hai dòng mới trên trang chi tiết (AC-8, AC-9, AC-14, AC-17)
  - [x] Bộ lọc và seed: tham số `biTamDungTienIch`, ô lọc "Tiện ích", căn `A-0204` bị tạm dừng trong seed (AC-11, AC-12, AC-16, AC-17)
  - [x] Song song và hoàn tất: test hai yêu cầu cùng lúc, sửa constructor trong test, kiểm kiểu OpenAPI, `mvnw verify` (AC-6, AC-13)
- [x] Verify it: `/check verify tạm dừng quyền tiện ích căn hộ`
- [x] Test it: `/test tạm dừng quyền tiện ích căn hộ`

## Slice 13: Hồ sơ cư trú căn hộ

### 17. Hồ sơ cư trú căn hộ · done

Phần đầu của UC02, nối tiếp `CuTruService` đang cấp phạm vi căn hộ cho cư dân. BQL ghi nhận và cập nhật hồ sơ cư trú cho cư dân đã có tài khoản (`cu_dan`), BQL và cư dân xem nhân khẩu đang ở cùng lịch sử cư trú ngay trên trang chi tiết căn hộ (`API-UC02-01` đến `03`), đồng thời chốt luôn luật đồng bộ với `trang_thai_su_dung` của căn hộ.
**Done when:** BQL thêm, sửa và kết thúc được hồ sơ cư trú kèm nhật ký kiểm toán; nhân khẩu và lịch sử hiện đúng trên `/can-ho/[maCanHo]` và `/can-ho-cua-toi` mà không lộ dữ liệu cá nhân ngoài phạm vi; trạng thái sử dụng của căn hộ và quyền xem căn của cư dân phản ánh đúng hồ sơ hợp lệ.

spec [0014](../specs/0014-ho-so-cu-tru-can-ho/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/cutru/`, `frontend/src/lib/cu-tru.ts`, `frontend/src/app/(app)/can-ho/`, `frontend/src/components/ui/`

- [x] Design it (spec): `/architect hồ sơ cư trú căn hộ`
- [x] Build backend: `/develop hồ sơ cư trú căn hộ backend`
  - [x] Đường mỏng đọc và thêm hồ sơ: `V18`, `CuTruDinhDanhService`, `CanHoCuTruService`, `GET .../residents`, `resident-options`, `POST /residency-records`, nhật ký và đồng bộ căn (AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-9, AC-10, AC-12, AC-13)
  - [x] Làm dày sửa, kết thúc và chặn sửa tay căn hộ: `PUT /residency-records/{id}`, hủy sớm `sapBatDau`, kiểm 422 ở `SuaCanHoService` và `ThemCanHoService` (AC-7, AC-8, AC-10, AC-12, AC-13)
  - [x] Job hết hạn đầu ngày, seed và OpenAPI: `HoSoCuTruHetHanJob` kèm chạy bù lúc khởi động, `R__seed_04_cu_tru.sql`, `mvnw verify` (AC-11, AC-12, AC-13, AC-14)
- [x] Verify backend: `/check verify hồ sơ cư trú căn hộ backend`
- [x] Build frontend: `/develop hồ sơ cư trú căn hộ frontend`
  - [x] Khối Hồ sơ cư trú trên `ChiTietCanHo`: hai tab Hiện tại và Lịch sử, phân quyền hiển thị, ẩn PII và trạng thái tải, rỗng, lỗi độc lập (AC-15, AC-16, AC-18)
  - [x] Hộp thoại thao tác BQL và hoàn tất: Thêm, Sửa, Kết thúc hoặc Hủy cư trú, sửa `ThemCanHoDialog`, làm mới cache và kiểm tra WCAG AA (AC-17, AC-18)
- [x] Verify it: `/check verify hồ sơ cư trú căn hộ`
- [x] Test it: `/test hồ sơ cư trú căn hộ`

## Slice 14: Đề nghị cư trú & tra cứu hồ sơ

### 18. Đề nghị cư trú & tra cứu hồ sơ · done

Cư dân gửi đề nghị thêm nhân khẩu hoặc đăng ký tạm trú từ `/can-ho-cua-toi` ở trạng thái chờ xác minh (`API-UC02-04`), và BQL dùng màn hình tập trung `/ho-so-cu-tru` để lọc hồ sơ toàn tòa cũng như duyệt hoặc từ chối đề nghị mà không phải mở từng căn. Cần chốt cách lưu hồ sơ khi chưa có nhân viên xác minh và luồng từ chối đề nghị.
**Done when:** cư dân gửi được đề nghị cho căn hộ mình đang ở và theo dõi được trạng thái trên web; BQL lọc được danh sách hồ sơ cư trú có phân trang trên `/ho-so-cu-tru`, xử lý được hàng đợi chờ xác minh và mọi quyết định đều có nhật ký kiểm toán.

spec [0015](../specs/0015-de-nghi-cu-tru-tra-cuu/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/cutru/`, `frontend/src/lib/cu-tru.ts`, `frontend/src/app/(app)/can-ho/`, `frontend/src/app/(app)/ho-so-cu-tru/`, `frontend/src/lib/phan-quyen/muc-chuc-nang.ts`

- [x] Design it (spec): `/architect đề nghị cư trú & tra cứu hồ sơ`
- [x] Build backend: `/develop đề nghị cư trú & tra cứu hồ sơ backend`
  - [x] Đường mỏng đề nghị cư trú: `V19`, gửi đề nghị `resident-request`, mảng `deNghiCuTru` trên căn hộ (AC-1, AC-2, AC-3, AC-8, AC-11, AC-12, AC-13)
  - [x] Vòng đời đề nghị: `approve`, `reject`, `cancel` dưới khóa dòng, đồng bộ căn và khóa trạng thái kết thúc (AC-4, AC-5, AC-6, AC-7, AC-11, AC-12, AC-13)
  - [x] Tra cứu tập trung toàn tòa: `GET /residency-records` có phân trang và bộ lọc, seed đề nghị mẫu, OpenAPI (AC-9, AC-10, AC-12, AC-13, AC-14)
- [x] Verify backend: `/check verify đề nghị cư trú & tra cứu hồ sơ backend`
- [x] Build frontend: `/develop đề nghị cư trú & tra cứu hồ sơ frontend`
  - [x] Luồng đề nghị trên trang căn hộ và `/can-ho-cua-toi`: tab Đề nghị cư trú, hộp thoại gửi, hủy, duyệt, từ chối (AC-15, AC-18)
  - [x] Màn hình tập trung `/ho-so-cu-tru` và hoàn tất: thanh lọc nhanh kèm số đếm, bảng sắp xếp, thêm hồ sơ chọn căn, WCAG AA (AC-16, AC-17, AC-18)
- [x] Verify it: `/check verify đề nghị cư trú & tra cứu hồ sơ`
- [x] Test it: `/test đề nghị cư trú & tra cứu hồ sơ`

## Slice 15: Phương tiện gửi xe căn hộ

### 19. Phương tiện gửi xe căn hộ · done

BQL, kế toán và cư dân xem danh sách phương tiện của căn hộ; BQL và cư dân đăng ký xe mới gắn với chủ sở hữu; BQL đổi trạng thái thẻ xe để phục vụ tính phí gửi xe ở UC04 (`API-UC02-05` đến `07`). Cần chốt quy ước biển số (kể cả xe đạp và đăng ký lại biển số đã hủy), điều kiện chủ xe cư trú tại căn và trạng thái ban đầu khi cư dân tự gửi đăng ký.
**Done when:** BQL và cư dân đăng ký được phương tiện trên trang căn hộ, biển số trùng đang hoạt động bị từ chối với mã lỗi rõ ràng; BQL chuyển được trạng thái đăng ký xe kèm nhật ký kiểm toán; BQL, kế toán và cư dân thấy đúng danh sách phương tiện trong phạm vi của mình.

spec [0016](../specs/0016-phuong-tien-gui-xe-can-ho/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/phuongtien/`, `backend/src/main/resources/db/migration/V20__phuong_tien_gui_xe.sql`, `backend/src/main/resources/db/seed/R__seed_05_phuong_tien.sql`, `frontend/src/lib/phuong-tien.ts`, `frontend/src/app/(app)/can-ho/`

- [x] Design it (spec): `/architect phương tiện gửi xe căn hộ`
- [x] Build backend: `/develop phương tiện gửi xe căn hộ backend`
  - [x] Đường mỏng: `V20`, package `phuongtien`, xem danh sách theo góc nhìn và BQL đăng ký, chống trùng biển kể cả khi chạy song song (AC-1 đến AC-8, AC-12)
  - [x] Làm dày: đơn cư dân giới hạn 10, ma trận đổi trạng thái kèm kiểm lại chủ xe và biển khi duyệt, rút đơn (AC-5, AC-7, AC-9, AC-10, AC-11, AC-12)
  - [x] Dữ liệu mẫu `R__seed_05` và khóa OpenAPI (AC-13)
- [x] Verify backend: `/check verify phương tiện gửi xe căn hộ backend`
- [x] Build frontend: `/develop phương tiện gửi xe căn hộ frontend`
  - [x] Khối Phương tiện hai tab trên trang căn hộ, hiện theo vai trò (AC-14)
  - [x] Hộp thoại đăng ký, đổi trạng thái, rút đơn, câu lỗi và WCAG AA (AC-15, AC-16)
- [x] Verify it: `/check verify phương tiện gửi xe căn hộ`
- [x] Test it: `/test phương tiện gửi xe căn hộ`

## Slice 16: Danh mục & quản lý đồng hồ

### 20. Danh mục & quản lý đồng hồ · done

Phần đầu của UC03. BQL và kỹ thuật xem đồng hồ điện, nước của căn hộ và khu vực dùng chung theo tòa, kèm tình trạng ghi của kỳ hiện tại (`API-UC03-01`); BQL lắp mới, ngừng dùng và thay đồng hồ (ngoài 81 API). Cần chốt kỳ hiện tại là tháng đang chạy theo giờ hệ thống, cách tách tình trạng của đồng hồ khỏi tình trạng ghi theo kỳ (cột `trang_thai_dong_ho` đang gộp cả hai), mỗi căn được mấy đồng hồ cho mỗi loại, và chỉ số đầu của đồng hồ mới hoặc đồng hồ thay thế.
**Done when:** BQL thêm, ngừng dùng và thay được đồng hồ kèm nhật ký kiểm toán; BQL và kỹ thuật lọc được danh sách có phân trang trên `/chi-so` và thấy đồng hồ nào chưa ghi trong kỳ; đồng hồ của căn hiện trên trang chi tiết căn hộ cho đúng vai trò; có dữ liệu mẫu.

spec [0017](../specs/0017-quan-ly-dong-ho/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/chiso`, `frontend/src/lib/chi-so.ts`, `frontend/src/app/(app)/chi-so/`, `frontend/src/app/(app)/can-ho/khoi-dong-ho.tsx`, `frontend/src/lib/phan-quyen/muc-chuc-nang.ts`

- [x] Design it (spec): `/architect danh mục & quản lý đồng hồ`
- [x] Build backend: `/develop danh mục & quản lý đồng hồ backend`
  - [x] Đường mỏng: `V21`, package `chiso`, `GET /meters`, lắp đồng hồ kèm chống trùng và nhật ký (AC-1, AC-2, AC-4, AC-7, AC-8, AC-9, AC-14, AC-15)
  - [x] Vòng đời: sửa, ngừng, thay trong một transaction, test chạy song song (AC-10 đến AC-15)
  - [x] Đọc đủ và dữ liệu mẫu: bộ lọc, đồng hồ của căn theo góc nhìn, `R__seed_06`, OpenAPI (AC-3, AC-5, AC-6, AC-16)
- [x] Verify backend: `/check verify danh mục & quản lý đồng hồ backend`
- [x] Build frontend: `/develop danh mục & quản lý đồng hồ frontend`
  - [x] Trang `/chi-so` với bộ lọc và đếm nhanh, khối đồng hồ ở trang căn (AC-17, AC-18, AC-20)
  - [x] Hộp thoại lắp, sửa, thay, ngừng và kiểm WCAG AA (AC-19, AC-20)
- [x] Verify it: `/check verify danh mục & quản lý đồng hồ`
- [x] Test it: `/test danh mục & quản lý đồng hồ`

## Slice 17: Ghi & sửa chỉ số hằng tháng

### 21. Ghi & sửa chỉ số hằng tháng · done

Kỹ thuật chọn đồng hồ, xem chỉ số kỳ trước, loại và vị trí lắp (`API-UC03-02`), rồi nhập chỉ số kỳ hiện tại để hệ thống tính lượng tiêu thụ (`API-UC03-03`, chưa kèm ảnh). Kỹ thuật hoặc BQL sửa được bản ghi của kỳ hiện tại kèm lý do (ngoài 81 API). Cần chốt xử lý chỉ số nhỏ hơn kỳ trước (file đặc tả vừa ghi lỗi 400, vừa có luồng BQL xác minh ngoại lệ ở `API-UC03-05`), ngưỡng nào là tăng bất thường, và chỉ số kỳ trước của lần ghi đầu tiên.
**Done when:** kỹ thuật ghi được chỉ số trên màn hình dùng tốt ở điện thoại và thấy lượng tiêu thụ; ghi trùng đồng hồ trong cùng kỳ bị từ chối với mã lỗi rõ ràng; chỉ số nhỏ hơn kỳ trước không được tính như bản ghi bình thường; sửa chỉ số bắt buộc lý do và có nhật ký kiểm toán giá trị cũ, mới.

spec [0018](../specs/0018-ghi-sua-chi-so/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/chiso`, `frontend/src/lib/chi-so.ts`, `frontend/src/app/(app)/chi-so/`, `frontend/src/lib/phan-quyen/muc-chuc-nang.ts`, `frontend/src/lib/api/error-messages.ts`

- [x] Design it (spec): `/architect ghi & sửa chỉ số hằng tháng`
- [x] Build backend: `/develop ghi & sửa chỉ số hằng tháng backend`
  - [x] Đường mỏng: `V22`, hai hàm mới ở `auth`, `PhanLoaiChiSo`, `GET .../readings/previous`, `POST /meter-readings` kèm khóa, luật bất thường và nhật ký, `tinhTrangKy` lặp được (AC-1 đến AC-6, AC-10, AC-11, AC-12)
  - [x] Sửa và seed: `PUT /meter-readings/{readingId}`, test song song, `R__seed_06`, OpenAPI (AC-7, AC-8, AC-9, AC-11, AC-12, AC-13)
- [x] Verify backend: `/check verify ghi & sửa chỉ số hằng tháng backend`
- [x] Build frontend: `/develop ghi & sửa chỉ số hằng tháng frontend`
  - [x] Đường ghi: `/chi-so/ghi`, `/chi-so/[maDongHo]` với cảnh báo, kết quả, đồng hồ tiếp theo (AC-14 đến AC-17, AC-19)
  - [x] Sửa và hoàn tất: form sửa, cột thao tác trên `/chi-so`, câu lỗi, WCAG AA (AC-15, AC-18, AC-19)
- [x] Verify it: `/check verify ghi & sửa chỉ số hằng tháng`
- [x] Test it: `/test ghi & sửa chỉ số hằng tháng`

## Slice 18: Đồng hồ lỗi & xác minh ngoại lệ

### 22. Đồng hồ lỗi & xác minh ngoại lệ · done

Kỹ thuật báo đồng hồ hỏng, đứt niêm phong hoặc không tiếp cận được (`API-UC03-04`); BQL xác minh các bản ghi bất thường như thay đồng hồ, quay vòng số hoặc số liệu cần giải trình (`API-UC03-05`). Cần chốt vòng đời trạng thái bản ghi, cách tính lượng tiêu thụ khi duyệt, BQL từ chối thì sao, và nối với việc thay đồng hồ ở tính năng 20.
**Done when:** kỹ thuật gửi được báo cáo đồng hồ lỗi kèm lý do; BQL thấy hàng đợi chờ xác minh, duyệt hoặc từ chối được; lượng tiêu thụ sau khi duyệt không âm; mọi quyết định có nhật ký kiểm toán.

spec [0019](../specs/0019-dong-ho-loi-xac-minh/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/chiso`, `frontend/src/lib/xac-minh-chi-so.ts`, `frontend/src/app/(app)/chi-so/`, `frontend/src/lib/phan-quyen/muc-chuc-nang.ts`, `frontend/src/lib/api/error-messages.ts`

- [x] Design it (spec): `/architect đồng hồ lỗi & xác minh ngoại lệ`
- [x] Build backend: `/develop đồng hồ lỗi & xác minh ngoại lệ backend`
  - [x] Đường mỏng: `V23`, `LuongNgoaiLe`, `POST .../exception-report`, `PUT .../verify-exception` kèm khóa và luật, trường mới của bản ghi, nhật ký (AC-1 đến AC-4, AC-6 đến AC-8, AC-11, AC-12, AC-19)
  - [x] Dây chuyền, hàng đợi và sửa: `DayChuyenKyTruoc`, `GET /meter-readings`, đổi `PUT` sửa, `R__seed_06`, OpenAPI (AC-5, AC-9, AC-10, AC-12, AC-13, AC-19)
- [x] Verify backend: `/check verify đồng hồ lỗi & xác minh ngoại lệ backend`
- [x] Build frontend: `/develop đồng hồ lỗi & xác minh ngoại lệ frontend`
  - [x] Trang đồng hồ: báo sự cố, ghi lại bản ghi lỗi, hiện bản ghi đã duyệt và bị từ chối, link trên `/chi-so` (AC-16, AC-17, AC-18)
  - [x] Hàng đợi và hoàn tất: `/chi-so/xac-minh`, hộp thoại xác minh dùng chung, câu lỗi, WCAG AA (AC-14 đến AC-18)
- [x] Verify it: `/check verify đồng hồ lỗi & xác minh ngoại lệ`
- [x] Test it: `/test đồng hồ lỗi & xác minh ngoại lệ`

## Slice 19: Tổng hợp chỉ số cho kế toán

### 23. Tổng hợp chỉ số cho kế toán · done

Kế toán lấy lượng tiêu thụ điện, nước của mọi căn hộ trong một kỳ để chuyển sang tính phí (`API-UC03-06`). Đây là đầu vào của UC04, nên cần chốt hình dạng dữ liệu, bản ghi nào được coi là hợp lệ để tính phí, cách báo căn còn thiếu hoặc chờ xác minh, và khóa sửa chỉ số đã dùng để tính phí ra sao.
**Done when:** kế toán xem được tổng hợp theo kỳ và tòa trên `/chi-so/tong-hop`; chỉ bản ghi hợp lệ được tính vào số liệu; căn thiếu số hoặc đang chờ xác minh được chỉ rõ; vai trò không phải kế toán bị chặn.

spec [0020](../specs/0020-tong-hop-chi-so-ke-toan/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/chiso`, `frontend/src/lib/tong-hop-chi-so.ts`, `frontend/src/app/(app)/chi-so/tong-hop/`, `frontend/src/lib/phan-quyen/muc-chuc-nang.ts`

- [x] Design it (spec): `/architect tổng hợp chỉ số cho kế toán`
- [x] Build backend: `/develop tổng hợp chỉ số cho kế toán backend`
  - [x] Đường mỏng: một câu SQL đồng hồ và bản ghi kỳ, đoạn bản ghi, tình trạng dòng, `TongHopKyService.theoKy`, `GET /meter-readings/batch` (AC-1, AC-2, AC-4, AC-5, AC-7 đến AC-9)
  - [x] Đầy đủ: đoạn ngừng, số tổng hợp và nhãn tính lại, đủ bộ lọc và `sort`, `GET .../batch/summary`, test seed, OpenAPI (AC-2 đến AC-6, AC-8, AC-13, AC-14)
- [x] Verify backend: `/check verify tổng hợp chỉ số cho kế toán backend`
- [x] Build frontend: `/develop tổng hợp chỉ số cho kế toán frontend`
  - [x] Đường mỏng: mục `"Tổng hợp chỉ số"`, trang `/chi-so/tong-hop` với kỳ, tòa, bảng có phân trang (AC-10, AC-11)
  - [x] Hoàn tất: khối tóm tắt, đủ bộ lọc, mở rộng dòng với đoạn và nhãn, WCAG AA (AC-11, AC-12)
- [x] Verify it: `/check verify tổng hợp chỉ số cho kế toán`
- [x] Test it: `/test tổng hợp chỉ số cho kế toán`

## Slice 20: Ảnh minh chứng chỉ số

### 24. Ảnh minh chứng chỉ số · done

Kỹ thuật đính ảnh chụp đồng hồ khi ghi chỉ số hoặc báo lỗi, BQL xem ảnh khi xác minh (phần ảnh của `API-UC03-03`). Cần chốt nơi lưu tệp, giới hạn loại và dung lượng, quyền xem ảnh và thời gian giữ; quyết định này nên dùng lại được cho tệp đính kèm của UC06.
**Done when:** tải ảnh lên được từ điện thoại và gắn với bản ghi chỉ số; tệp sai loại hoặc quá lớn bị từ chối rõ ràng; chỉ người có quyền xem được ảnh.

spec [0021](../specs/0021-anh-minh-chung-chi-so/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/common/tep/`, `backend/src/main/java/vn/edu/hust/chungcu/chiso/`, `frontend/src/components/form/chon-anh-minh-chung.tsx`, `frontend/src/lib/anh-chi-so.ts`, `frontend/src/app/(app)/chi-so/`

- [x] Design it (spec): `/architect ảnh minh chứng chỉ số`
- [x] Build backend: `/develop ảnh minh chứng chỉ số backend`
  - [x] Đường mảnh: `V24`, `common.tep` (`TepService`, `LuuTruTep` trên đĩa, cấu hình và kiểm thư mục), `POST /meter-readings/photos`, `maTepAnh` ở `POST /meter-readings` với gắn trong transaction, `GET .../{readingId}/photo` theo phạm vi (AC-1, AC-2, AC-4, AC-7, AC-8, AC-10)
  - [x] Làm dày: đủ lỗi tải lên và test 25 MB qua cổng thật, luật ảnh bắt buộc, báo sự cố và `PUT`, nhật ký, job dọn, compose, `Dockerfile`, mã lỗi, OpenAPI (AC-3, AC-5, AC-6, AC-9, AC-10, AC-15)
- [x] Verify backend: `/check verify ảnh minh chứng chỉ số backend`
- [x] Build frontend: `/develop ảnh minh chứng chỉ số frontend`
  - [x] Đường mảnh: `apiTep`, `ChonAnhMinhChung` (thu nhỏ, tải ngay, thử lại) trên form ghi, ảnh trên `ket-qua-ban-ghi-card` (AC-12, AC-13, AC-14)
  - [x] Hoàn tất: form sửa và báo sự cố, ảnh bắt buộc, hộp thoại xác minh, cột hàng đợi, câu lỗi, `/dev/ui`, WCAG AA, kiểm qua proxy Next.js (AC-11, AC-13 đến AC-16)
- [x] Verify it: `/check verify ảnh minh chứng chỉ số` (kèm điện thoại thật)
- [x] Test it: `/test ảnh minh chứng chỉ số`

## Slice 21: Gán nhân viên vào tòa nhà

### 25. Gán nhân viên vào tòa nhà · done · GA

Hiện mọi nhân viên phụ trách mọi tòa (giả định từ spec 0004, 0006). Tính năng này thêm bảng gán và màn hình quản lý việc gán, để BQL, kỹ thuật và bảo vệ chỉ làm việc trong tòa được gán, còn BQT và kế toán vẫn thấy toàn khu. Cần chốt ai được gán và gỡ, nhân viên chưa được gán thì thấy gì, dữ liệu sẵn có chuyển sang thế nào, người có nhiều vai trò tính phạm vi ra sao, tòa vừa thêm được gán cho người tạo (spec 0011), và phạm vi quản lý tài khoản của BQL có thu hẹp theo tòa không (spec 0008).
**Done when:** người có quyền gán và gỡ được nhân viên khỏi tòa trên giao diện, có nhật ký kiểm toán; BQL, kỹ thuật và bảo vệ chỉ thấy và thao tác được dữ liệu của tòa được gán trên cả API lẫn giao diện (`phamVi.maToaNha` đúng ở trang hồ sơ); BQT và kế toán vẫn thấy mọi tòa; tòa BQL vừa tạo thì họ thấy ngay; có dữ liệu mẫu cho nhân viên phụ trách các tòa khác nhau.

spec [0022](../specs/0022-gan-nhan-vien-toa-nha/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `backend/src/main/java/vn/edu/hust/chungcu/canho/service/ThemToaNhaService.java`, `backend/src/main/resources/db/migration/V25__phan_cong_toa_nha.sql`, `backend/src/main/resources/db/seed/R__seed_07_phan_cong.sql`, `frontend/src/app/(app)/tai-khoan/[ma]/`, `frontend/src/app/(app)/toa-nha/[maToaNha]/`

- [x] Design it (spec): `/architect gán nhân viên vào tòa nhà`
- [x] Build backend: `/develop gán nhân viên vào tòa nhà backend`
  - [x] Đường mỏng: `V25`, `PhamViTinhToan` đọc phân công, `GET` và `PUT /accounts/{ma}/buildings` có khóa, mã lỗi, nhật ký, seed gán tòa A cho nhân viên cũ (AC-1, AC-2, AC-4 đến AC-9, AC-13, AC-14)
  - [x] Phân công tự động và danh sách nhân viên: gán người tạo tòa, xóa khi mất vai trò theo tòa, `GET /buildings/{id}/staff` (AC-10, AC-11, AC-12)
  - [x] Seed tòa B và test ngoài phạm vi thật ở `canho`, `cutru`, `phuongtien`, `chiso`, sửa assert seed và test cũ, OpenAPI (AC-3, AC-14)
- [x] Verify backend: `/check verify gán nhân viên vào tòa nhà backend`
- [x] Build frontend: `/develop gán nhân viên vào tòa nhà frontend`
  - [x] Thẻ "Tòa phụ trách" trên `/tai-khoan/[ma]` và thẻ "Nhân viên phụ trách" trên `/toa-nha/[maToaNha]`, WCAG AA (AC-15 đến AC-18)
- [x] Verify it: `/check verify gán nhân viên vào tòa nhà`
- [x] Test it: `/test gán nhân viên vào tòa nhà`
- [x] Review it (fresh model): `/check review gán nhân viên vào tòa nhà`
- [x] Document it: `/document gán nhân viên vào tòa nhà`

## Slice 22: Biểu phí dịch vụ

### 26. Biểu phí dịch vụ · done

Phần đầu của UC04. Kế toán, BQL và cư dân xem danh mục biểu phí đang hiệu lực: phí quản lý theo m2, gửi xe, điện sinh hoạt, nước sinh hoạt (`API-UC04-01`); kế toán ban hành biểu phí mới với ngày bắt đầu hiệu lực (`API-UC04-02`). Cần chốt cách biểu diễn bậc giá điện nước, quy tắc ngày hiệu lực (không chồng lấn, có được hiệu lực lùi về quá khứ không), và biểu phí đã dùng để tính phí có được sửa không.
**Done when:** kế toán ban hành được biểu phí mới, cấu hình sai hoặc chồng ngày hiệu lực bị từ chối với mã lỗi rõ ràng; kế toán, BQL và cư dân xem đúng biểu phí đang hiệu lực trên giao diện; mọi lần ban hành có nhật ký kiểm toán; có dữ liệu mẫu.

spec [0023](../specs/0023-bieu-phi-dich-vu/index.md)
code backend in `backend/src/main/java/vn/edu/hust/chungcu/bieuphi/`, `V26__bieu_phi_dich_vu.sql`, `R__seed_08_bieu_phi.sql`
code frontend in `frontend/src/lib/bieu-phi.ts`, `frontend/src/app/(app)/bieu-phi/`, `frontend/src/lib/phan-quyen/muc-chuc-nang.ts`, `frontend/src/lib/api/error-messages.ts`, `frontend/src/components/form/use-api-form.ts`

- [x] Design it (spec): `/architect biểu phí dịch vụ`
- [x] Build backend: `/develop biểu phí dịch vụ backend`
  - [x] Đường mỏng: `V26`, package `bieuphi`, ban hành đơn giá, `GET /service-tariffs`, `BieuPhiApDungService.choThang`, trùng tháng 409 kể cả chạy song song, nhật ký ban hành (AC-1, AC-2, AC-3, AC-5, AC-7, AC-10, AC-11)
  - [x] Làm dày: bậc giá lũy tiến, hủy theo ranh giới tháng hiện tại, lịch sử phân trang (AC-4, AC-6, AC-8, AC-9, AC-11)
  - [x] Seed `R__seed_08_bieu_phi.sql`, `PhanQuyenCoverageTest`, OpenAPI (AC-12)
- [x] Verify backend: `/check verify biểu phí dịch vụ backend`
- [x] Build frontend: `/develop biểu phí dịch vụ frontend`
  - [x] Đường mỏng: bật `/bieu-phi` trong `muc-chuc-nang.ts`, trang danh mục ba nhóm (AC-13)
  - [x] Hoàn tất: trang `/bieu-phi/ban-hanh` với trình nhập bậc, hủy, tab lịch sử, câu lỗi, WCAG AA (AC-14, AC-15)
- [x] Verify it: `/check verify biểu phí dịch vụ`
- [x] Test it: `/test biểu phí dịch vụ`

## Slice 23: Tính thông báo phí kỳ (bản nháp)

### 27. Tính thông báo phí kỳ (bản nháp) · done · GA

Kế toán chạy tính phí cho một kỳ: gộp phí quản lý, phí gửi xe, điện và nước thành các dòng chi tiết cho từng căn hộ, lưu thành thông báo phí ở trạng thái bản nháp (`API-UC04-03`, kiểm tra đủ dữ liệu). Đầu vào là tổng hợp chỉ số của tính năng 23, phương tiện của tính năng 19, diện tích căn hộ và biểu phí của tính năng 26. Cần chốt cách xử lý căn còn thiếu hoặc chờ xác minh chỉ số, cách tính phí xe theo ngày đăng ký, cách làm tròn tiền, tính lại khi chạy lần hai, và khóa sửa chỉ số khi đã dùng để tính phí (spec 0020 đã để ngỏ).
**Done when:** kế toán chạy tính phí cho một kỳ và thấy các thông báo nháp đúng từng dòng (số lượng, đơn giá, thành tiền); căn thiếu dữ liệu được chỉ rõ thay vì tính sai; chạy lại cùng kỳ không tạo trùng; sau khi dùng để tính phí, chỉ số của kỳ đó bị khóa sửa; mọi lần chạy có nhật ký kiểm toán.

spec [0024](../specs/0024-tinh-thong-bao-phi-ky/index.md)

- [x] Design it (spec): `/architect tính thông báo phí kỳ`
- [x] Build backend: `/develop tính thông báo phí kỳ backend`
  - [x] Đường mỏng: `V27`, package `thongbaophi`, chạy tính phí với phí quản lý, khóa advisory, `GET /billing-notices`, nhật ký (AC-1, AC-2, AC-5, AC-8, AC-11, AC-12, AC-15)
  - [x] Làm dày điện nước và phí xe: bậc trên tổng lượng, bỏ căn chờ xác minh, `doan_tinh_phi`, thiếu giá, lịch sử thẻ xe, seed (AC-3, AC-4, AC-6, AC-7, AC-9, AC-17, AC-21)
  - [x] Chạy lại, kiểm tra, chi tiết và khóa ở `chiso`: giữ mã, `GET .../check`, `GET /billing-notices/{id}`, `KhoaTinhPhi`, 409 xác minh, 422 ngừng lùi ngày, OpenAPI (AC-10, AC-13, AC-14, AC-16, AC-18, AC-19, AC-20, AC-21)
  - code in `backend/src/main/java/vn/edu/hust/chungcu/thongbaophi`, `frontend/src/app/(app)/thong-bao-phi`, `frontend/src/lib/thong-bao-phi.ts`
- [x] Verify backend: `/check verify tính thông báo phí kỳ backend`
- [x] Build frontend: `/develop tính thông báo phí kỳ frontend`
  - [x] Đường mỏng: bật `/thong-bao-phi`, chọn kỳ trên URL, bảng thông báo của kỳ (AC-22)
  - [x] Hoàn tất: khối kiểm tra dữ liệu, hộp thoại tính phí, trang chi tiết, câu lỗi `THONGBAOPHI_*` và `CHISO_*`, WCAG AA (AC-22, AC-23, AC-24)
- [x] Verify it: `/check verify tính thông báo phí kỳ`
- [x] Test it: `/test tính thông báo phí kỳ`
- [x] Review it (fresh model): `/check review tính thông báo phí kỳ`
- [x] Document it: `/document tính thông báo phí kỳ`

## Slice 24: Tra cứu thông báo phí

### 28. Tra cứu thông báo phí · done

Kế toán và BQT lọc danh sách thông báo phí theo kỳ và trạng thái (bản nháp, đã phát hành, chưa thanh toán, đã thanh toán, nợ đọng) (`API-UC04-04`); kế toán và cư dân xem chi tiết một thông báo gồm bảng phân bổ từng khoản, dư nợ và lịch sử nộp (`API-UC04-05`). Cần chốt cư dân chỉ thấy thông báo đã phát hành của căn mình, và khi nào một thông báo được coi là nợ đọng.
**Done when:** kế toán và BQT lọc được danh sách có phân trang trên giao diện; cư dân chỉ xem được thông báo đã phát hành của căn mình, không thấy bản nháp; trang chi tiết hiện đúng từng khoản và dư nợ.

spec [0025](../specs/0025-tra-cuu-thong-bao-phi/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/thongbaophi/`, `backend/src/main/resources/db/seed/R__seed_09_thong_bao_phi.sql`, `frontend/src/lib/thong-bao-phi.ts`, `frontend/src/lib/phan-quyen/muc-chuc-nang.ts`, `frontend/src/app/(app)/thong-bao-phi/`, `frontend/src/app/(app)/phi-cua-toi/`

- [x] Design it (spec): `/architect tra cứu thông báo phí`
- [x] Build backend: `/develop tra cứu thông báo phí backend`
  - [x] Đường mỏng: mở BQT và cư dân trên hai endpoint, nợ đọng suy ra theo `:homNay`, dư nợ, bộ lọc hai trục trạng thái, tòa, mã căn, sort (AC-1, AC-2, AC-3, AC-4, AC-6)
  - [x] Số tổng, lịch sử nộp, seed: `GET /billing-notices/summary`, `lichSuNop`, `R__seed_09_thong_bao_phi.sql` (AC-5, AC-7, AC-8, AC-12)
  - [x] Phạm vi cư dân và `cuaToi`, người hai vai trò, đóng backend: coverage, OpenAPI (AC-9, AC-10, AC-11, AC-13)
- [x] Verify backend: `/check verify tra cứu thông báo phí backend`
- [x] Build frontend: `/develop tra cứu thông báo phí frontend`
  - [x] Tách trang: `/thong-bao-phi` tra cứu, `/thong-bao-phi/tinh-phi` tính phí, menu (AC-14, AC-15, AC-16)
  - [x] Chi tiết có dư nợ và lịch sử nộp, trang `/phi-cua-toi`, WCAG AA (AC-17, AC-18, AC-19, AC-20)
- [x] Verify it: `/check verify tra cứu thông báo phí`
- [x] Test it: `/test tra cứu thông báo phí`

## Slice 25: Phát hành thông báo phí hàng loạt

### 29. Phát hành thông báo phí hàng loạt · done

Kế toán duyệt và phát hành hàng loạt thông báo nháp, chuyển sang "Đã phát hành" và báo tới cư dân (`API-UC04-06`). Cần chốt kênh báo khi UC10 Thông báo chưa có (email theo quy ước hiện có hay chỉ hiện trên web), sau khi phát hành có được sửa hay hủy không, và xử lý khi một phần thông báo lỗi.
**Done when:** kế toán phát hành được cả lô, thông báo đổi trạng thái đúng và không phát hành lại lần hai; cư dân thấy thông báo mới và nhận được báo theo kênh đã chốt; một thông báo lỗi không làm hỏng cả lô; có nhật ký kiểm toán.

spec [0026](../specs/0026-phat-hanh-thong-bao-phi/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/thongbaophi`, `frontend/src/lib/thong-bao-phi.ts`, `frontend/src/lib/api/error-messages.ts`, `frontend/src/app/(app)/thong-bao-phi/`

- [x] Design it (spec): `/architect phát hành thông báo phí hàng loạt`
- [x] Build backend: `/develop phát hành thông báo phí hàng loạt backend`
  - [x] Đường mỏng tới Mailpit: `V28` (`thu_bao_phi`, cột người và lúc phát hành, sửa seed và fixture), người nhận theo lô ở `cutru`, `POST /billing-notices/publish` dưới khóa chung, tác vụ gửi qua bảng hàng đợi, nhật ký (AC-1 đến AC-9, AC-11 đến AC-14, AC-18)
  - [x] Làm dày: `GET .../publish/check`, gửi lại theo lô và từng thông báo, chi tiết có `guiThu`, coverage và OpenAPI (AC-10, AC-15, AC-16, AC-17, AC-19)
- [x] Verify backend: `/check verify phát hành thông báo phí hàng loạt backend`
- [x] Build frontend: `/develop phát hành thông báo phí hàng loạt frontend`
  - [x] Khối phát hành trên `/thong-bao-phi/tinh-phi`: chọn tòa, số liệu kiểm tra, hộp thoại với hạn mới (AC-20, AC-23)
  - [x] Tiến độ gửi, gửi lại theo lô, mục "Gửi thông báo" trên chi tiết, câu lỗi mới, WCAG AA (AC-21, AC-22, AC-23)
- [x] Verify it: `/check verify phát hành thông báo phí hàng loạt`
- [x] Test it: `/test phát hành thông báo phí hàng loạt`

## Slice 26: Thu tiền mặt, đối soát & gạch nợ

### 30. Thu tiền mặt, đối soát & gạch nợ · in-progress · GA

Kế toán lập phiếu thu tiền mặt tại quầy (`API-UC04-07`), chạy đối soát để phân loại Khớp, Chênh lệch, Chưa tìm thấy hóa đơn (`API-UC04-08`), rồi xác nhận kết quả để cập nhật số đã thu và gạch nợ (`API-UC04-09`). Đợt này chỉ đối soát giao dịch tiền mặt; thanh toán trực tuyến (UC05) làm sau và sẽ cắm vào cùng bảng giao dịch, nên spec phải để chỗ cho nguồn giao dịch thứ hai. Cần chốt cách xử lý nộp thiếu, nộp thừa, thu cho nhiều kỳ cùng lúc, hủy hoặc đảo phiếu thu, và việc kế toán duyệt kết quả chênh lệch.
**Done when:** kế toán lập được phiếu thu tiền mặt cho một thông báo; đối soát phân loại đúng ba loại; xác nhận xong thì số đã thu và dư nợ cập nhật đúng, thông báo đủ tiền chuyển sang "Đã thanh toán"; xác nhận lặp hoặc đồng thời không gạch nợ hai lần; mọi bước có nhật ký kiểm toán.

spec [0027](../specs/0027-thu-tien-doi-soat-gach-no/index.md)

- [x] Design it (spec): `/architect thu tiền mặt, đối soát & gạch nợ`
- [x] Build backend: `/develop thu tiền mặt, đối soát & gạch nợ backend` (code in `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan`)
  - [x] Nền: `V29` (cột, nạp dữ liệu cũ, CHECK, `seq_phieu_thu`), seed `PT9000000n`, `CongNoThongBaoPhiService` và sửa thứ tự UPDATE của phát hành, gửi lại (AC-18, AC-19)
  - [x] Đường mỏng: gói `thanhtoan`, lập phiếu, chạy đối soát, xác nhận dưới khóa, tính lại số đã thu, nhật ký (AC-1, AC-3, AC-6 đến AC-10, AC-17)
  - [x] Làm dày: nhiều dòng, chặn nộp thừa, `khoaYeuCau`, test đồng thời, hủy kể cả sau gạch nợ (AC-2, AC-4, AC-5, AC-11, AC-12)
  - [x] Tra cứu: danh sách, số tổng, phiếu, chuẩn bị lập phiếu, chuyển lịch sử nộp sang `thanhtoan`, coverage và OpenAPI (AC-13 đến AC-16)
- [x] Verify backend: `/check verify thu tiền mặt, đối soát & gạch nợ backend`
- [x] Build frontend: `/develop thu tiền mặt, đối soát & gạch nợ frontend` (code in `frontend/src/app/(app)/doi-soat`, `frontend/src/lib/doi-soat.ts`)
  - [x] `/doi-soat`: bảng, bộ lọc, ô tổng, chạy đối soát, hộp thoại xác nhận và hủy (AC-20, AC-21, AC-24)
  - [x] Lập phiếu, phiếu in được, lối tắt từ chi tiết thông báo phí, câu lỗi mới (AC-22, AC-23, AC-24)
- [x] Verify it: `/check verify thu tiền mặt, đối soát & gạch nợ`
- [x] Test it: `/test thu tiền mặt, đối soát & gạch nợ`
- [x] Review it (fresh model): `/check review thu tiền mặt, đối soát & gạch nợ`
- [x] Document it: `/document thu tiền mặt, đối soát & gạch nợ`

## Slice 27: Thanh toán trực tuyến

### 31. Thanh toán trực tuyến (UC05) · done · GA

Cư dân xem phí của mình và trả trực tuyến qua cổng thanh toán (5 API, trong đó `API-UC05-01` là "Phí của tôi" và `API-UC05-03` là webhook của cổng, công khai nhưng phải kiểm chữ ký). Giao dịch cổng được chèn vào bảng giao dịch của tính năng 30 ở trạng thái `Đang xác minh`, rồi đi qua đúng đường đối soát, xác nhận và gạch nợ đã có. Cần chốt chọn cổng và môi trường thử, cách kiểm chữ ký và chống nhận webhook lặp, giao dịch thất bại hoặc hết hạn, trả quá số phải thu (tính năng 30 chỉ chặn cho tiền mặt), hủy hoặc hoàn giao dịch cổng, gán lại thông báo cho giao dịch `Không tìm thấy hóa đơn`, và biên nhận điện tử cho cả hai nguồn. Đây là thao tác tiền và có webhook từ bên ngoài, nên làm kỹ.
**Done when:** cư dân thấy phí của mình trên `/phi-cua-toi` và bắt đầu thanh toán được; webhook hợp lệ tạo đúng một giao dịch cổng, webhook sai chữ ký bị từ chối và webhook lặp không tạo thêm; đối soát và xác nhận gạch nợ đúng, không gạch hai lần; giao dịch thất bại không đổi số đã thu; cư dân nhận biên nhận; mọi bước có nhật ký kiểm toán.

spec [0028](../specs/0028-thanh-toan-truc-tuyen/index.md) · cần tính năng 30 xong trước

- [x] Design it (spec): `/architect thanh toán trực tuyến (UC05)`
- [x] Build backend: `/develop thanh toán trực tuyến (UC05) backend` (code in `backend/src/main/java/vn/edu/hust/chungcu/thanhtoan`)
  - [x] Nền: `V30`, gói `thanhtoan.cong` (cấu hình, ký VNPAY, cổng giả lập) (AC-5, AC-7, AC-18)
  - [x] Đường mỏng: tạo yêu cầu, webhook IPN, giả lập, giao dịch cổng đi qua đối soát và xác nhận của 0027 (AC-2, AC-3, AC-6 đến AC-10, AC-17)
  - [x] Làm dày: giữ chỗ trong `tongDangCho`, hết hạn, IPN lặp, trễ, sai số tiền, `VnpayCong`, phí cần trả, trạng thái (AC-1, AC-4, AC-5, AC-9, AC-11)
  - [x] Biên nhận, email, hủy giao dịch cổng, nhật ký, seed, coverage và OpenAPI (AC-12 đến AC-16, AC-18)
  - [x] IP người gọi lấy từ kết nối, không tin `X-Forwarded-For` (spec [0029](../specs/0029-ip-nguoi-goi.md), commit `fix(common)`; sửa dòng `vnp_IpAddr` mà `/check verify` báo lỗi)
  - [x] Seed `TT90000001` gắn kỳ 2026-04 của `A-0101` thay vì `A-0201` (spec 0028 AC-18 đã sửa, commit `fix(thanhtoan)`; sửa dòng seed mà `/check verify` báo lỗi)
- [x] Verify backend: `/check verify thanh toán trực tuyến (UC05) backend`
- [x] Build frontend: `/develop thanh toán trực tuyến (UC05) frontend` (code in `frontend/src/lib/thanh-toan-truc-tuyen.ts`, `frontend/src/app/(app)/phi-cua-toi/`, `frontend/src/app/(app)/thanh-toan/gia-lap/`, `frontend/src/app/(app)/bien-nhan/`, `frontend/src/app/(app)/doi-soat/`)
  - [x] Khối "Cần thanh toán" trên `/phi-cua-toi`, trang giả lập, trang kết quả (AC-19, AC-20, AC-21, AC-23)
  - [x] Trang biên nhận, link biên nhận và nút hủy cổng ở `/doi-soat` (AC-22, AC-23)
- [x] Verify it: `/check verify thanh toán trực tuyến (UC05)`
- [x] Test it: `/test thanh toán trực tuyến (UC05)`
- [x] Review it (fresh model): `/check review thanh toán trực tuyến (UC05)`
- [x] Document it: `/document thanh toán trực tuyến (UC05)`

## Slice 28: Giới hạn đăng nhập theo IP

### 32. Giới hạn đăng nhập theo IP · done · GA

Chặn dò mật khẩu rải trên nhiều tài khoản từ cùng một nơi, và giảm việc cố tình khóa tài khoản người khác (cái giá của khóa theo tài khoản ở tính năng 12). Gồm cả reverse proxy đứng trước Next.js ở bản prod để backend có IP thật (spec 0029, Option 2), vì hiện mọi request đều mang IP của Next.js. Cần chốt ngưỡng và cửa sổ đếm, phản hồi khi bị chặn, cách đếm khi nhiều người dùng chung một IP (mạng tòa nhà, NAT), hành vi ở dev khi không có proxy, và việc IP thật thay đổi gì ở nhật ký, phiên đăng nhập và `vnp_IpAddr`.
**Done when:** ở bản prod, backend nhận IP thật từ proxy và người dùng không tự khai IP giả được; vượt ngưỡng sai từ một IP thì `POST /auth/login` bị chặn tạm cho IP đó mà người ở IP khác vẫn đăng nhập bình thường; thông báo lỗi không tiết lộ tài khoản có tồn tại hay không; sự kiện bị chặn có nhật ký kiểm toán.

spec [0030](../specs/0030-gioi-han-dang-nhap-ip/index.md) · từ spec [0009](../specs/0009-khoa-tam-dang-nhap-sai/index.md) Follow-up và spec [0029](../specs/0029-ip-nguoi-goi.md) Option 2 · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `backend/src/main/java/vn/edu/hust/chungcu/common/web/IpNguoiGoiFilter.java`, `Caddyfile`, `docker-compose.prod.yml`, `frontend/src/lib/api/error-messages.ts`

- [x] Design it (spec): `/architect giới hạn đăng nhập theo IP`
- [x] Build backend: `/develop giới hạn đăng nhập theo IP backend`
  - [x] Đường mỏng: `V31`, `KhoaIp`, giữ lượt IP đầu luồng đăng nhập, 429 `AUTH_IP_RATE_LIMITED` (AC-1, AC-2, AC-5, AC-6, AC-9)
  - [x] Làm dày luật: `lanSaiCu` trong `CauGiuLuot`, hoàn lượt, lượt bị khóa tạm vẫn tính, cửa sổ, song song (AC-3, AC-4, AC-7, AC-8)
  - [x] Nhật ký, log, job dọn, `IpNguoiGoiFilter` (AC-10 đến AC-14)
  - [x] Caddy trong compose prod, OpenAPI, câu chữ ở 0009, 0029, `README` (AC-15, AC-17, AC-18, AC-19)
- [x] Verify backend: `/check verify giới hạn đăng nhập theo IP backend`
- [x] Build frontend: `/develop giới hạn đăng nhập theo IP frontend`
  - [x] Câu báo chặn IP trên `/dang-nhap`, nhãn và bộ lọc trên `/nhat-ky` (AC-10, AC-16)
- [x] Verify it: `/check verify giới hạn đăng nhập theo IP`
- [x] Test it: `/test giới hạn đăng nhập theo IP`
- [x] Review it (fresh model): `/check review giới hạn đăng nhập theo IP`
- [x] Document it: `/document giới hạn đăng nhập theo IP`

## Slice 29: Giới hạn quên mật khẩu theo IP

### 33. Giới hạn quên mật khẩu theo IP · done · GA

Chặn một nơi gửi dồn yêu cầu đặt lại mật khẩu cho nhiều email khác nhau để spam hộp thư người khác hoặc đốt hết trần chung 100 yêu cầu mỗi giờ (spec 0010 AC-4), khiến người thật không nhận được email. Khác tính năng 32 ở chỗ đếm mọi yêu cầu chứ không chỉ lần sai, và dùng lại IP thật từ proxy của spec 0029, 0030. Cần chốt ngưỡng và cửa sổ đếm, có giữ phản hồi giống hệt nhau như AC-2 của spec 0010 hay được trả 429, cách đếm khi nhiều người chung một IP, và quan hệ với giới hạn theo tài khoản và trần chung đang có.
**Done when:** vượt ngưỡng từ một IP thì `POST` yêu cầu đặt lại không tạo dòng và không gửi email cho IP đó, còn người ở IP khác vẫn yêu cầu bình thường; phản hồi không tiết lộ email có tài khoản hay không; sự kiện bị chặn có dấu vết trong nhật ký hoặc log.

spec [0031](../specs/0031-gioi-han-quen-mat-khau-ip/index.md) · từ spec [0030](../specs/0030-gioi-han-dang-nhap-ip/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `frontend/src/lib/api/error-messages.ts`

- [x] Design it (spec): `/architect giới hạn quên mật khẩu theo IP`
- [x] Build it: `/develop giới hạn quên mật khẩu theo IP`
  - [x] Đường mảnh: `V32`, `CauGiuLuot` nhận tên cột mốc, giữ lượt IP đầu luồng yêu cầu, 429 `AUTH_RESET_IP_RATE_LIMITED`, câu báo trên `/quen-mat-khau` (AC-1, AC-2, AC-3, AC-13)
  - [x] Làm dày luật: đếm mọi nhánh của 0010, cửa sổ, song song, khóa IP, lỗi DB ra 500 (AC-4 đến AC-8, AC-11)
  - [x] Nhật ký, log và job dọn (AC-9, AC-10, AC-12)
  - [x] OpenAPI, lệnh gỡ chặn trong `README`, `verify.md` (AC-14, AC-15)
- [x] Verify it: `/check verify giới hạn quên mật khẩu theo IP`
- [x] Test it: `/test giới hạn quên mật khẩu theo IP`
- [x] Review it (fresh model): `/check review giới hạn quên mật khẩu theo IP`
- [x] Document it: `/document giới hạn quên mật khẩu theo IP`

## Slice 30: Admin xem & gỡ sớm IP bị chặn

### 34. Admin xem & gỡ sớm IP bị chặn · done · GA

Admin xem danh sách IP đang bị chặn đăng nhập (`dang_nhap_sai_ip`, spec 0030) và chặn quên mật khẩu (`yeu_cau_dat_lai_ip`, spec 0031), rồi gỡ sớm một IP khi mạng tòa nhà bị chặn nhầm, thay cho lệnh SQL trong `README`. Cần chốt hiển thị khóa IP thế nào (IPv6 gộp theo /64), gỡ riêng từng loại hay cả hai, có xem cả IP đang đếm nhưng chưa bị chặn không, và trang nằm ở đâu trong ma trận phân quyền.
**Done when:** Admin thấy các IP đang bị chặn của cả hai loại kèm thời điểm hết chặn; gỡ một IP thì người ở IP đó đăng nhập hoặc yêu cầu đặt lại được ngay; vai trò khác bị chặn cả API lẫn trang; mỗi lần gỡ có nhật ký kiểm toán.

spec [0032](../specs/0032-go-chan-ip/index.md) · từ spec [0030](../specs/0030-gioi-han-dang-nhap-ip/index.md), [0031](../specs/0031-gioi-han-quen-mat-khau-ip/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `frontend/src/app/(app)/chan-ip/`, `frontend/src/lib/chan-ip.ts`

- [x] Design it (spec): `/architect admin xem & gỡ sớm IP bị chặn`
- [x] Build it: `/develop admin xem & gỡ sớm IP bị chặn`
  - [x] Đường mỏng xem: `GET /api/v1/ip-blocks` gộp hai bảng, chỉ Quản trị viên, mục `/chan-ip` trong ma trận, trang với bảng và các trạng thái (AC-1, AC-2, AC-7, AC-11)
  - [x] Đường gỡ xuyên suốt: `DELETE /api/v1/ip-blocks/{loai}`, nhật ký hai loại mới, hộp thoại xác nhận, toast (AC-4, AC-5, AC-8, AC-9, AC-13)
  - [x] Làm dày: lọc loại, tìm IP có chuẩn hóa, kiểm đầu vào, gỡ song song, IPv6 rút gọn, sắp xếp và phân trang trên URL (AC-2, AC-3, AC-6, AC-10, AC-12)
  - [x] Khóa lại: OpenAPI, bàn phím và tên đọc được, `README` (trang là cách chính, SQL dự phòng) (AC-14, AC-15, AC-16)
- [x] Verify it: `/check verify admin xem & gỡ sớm IP bị chặn`
- [x] Test it: `/test admin xem & gỡ sớm IP bị chặn`
- [x] Review it (fresh model): `/check review admin xem & gỡ sớm IP bị chặn`
- [x] Document it: `/document admin xem & gỡ sớm IP bị chặn`

## Slice 31: Xem IP đang đếm (sắp bị chặn)

### 35. Xem IP đang đếm (sắp bị chặn) · done

Quản trị viên thấy trước mạng nào sắp bị chặn: chế độ xem trên `/chan-ip` liệt kê IP có bộ đếm lớn hơn 0 nhưng chưa tới ngưỡng, ở cả hai loại (đăng nhập sai của spec 0030, quên mật khẩu của spec 0031), thay vì chỉ phản ứng sau khi cả tòa đã bị chặn. Cần chốt hiển thị số lần so với ngưỡng và lúc cửa sổ đếm hết, cách tách với danh sách đang chặn (tab, bộ lọc hay trang riêng), có cho xóa bộ đếm sớm không (spec 0032 cố ý không đụng dòng đang đếm), và có cảnh báo khi một IP gần ngưỡng không.
**Done when:** Quản trị viên thấy các IP đang đếm của cả hai loại kèm số lần, ngưỡng và lúc cửa sổ đếm kết thúc; dòng đang chặn hoặc đã hết cửa sổ không lẫn vào; vai trò khác bị chặn cả API lẫn trang; luật đếm của 0030, 0031 giữ nguyên.

spec [0033](../specs/0033-xem-ip-dang-dem/index.md) · từ spec [0032](../specs/0032-go-chan-ip/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `frontend/src/app/(app)/chan-ip/`, `frontend/src/lib/chan-ip.ts`

- [x] Design it (spec): `/architect xem IP đang đếm (sắp bị chặn)`
- [x] Build it: `/develop xem IP đang đếm (sắp bị chặn)`
  - [x] Đường mỏng: `GET /api/v1/ip-counters` chỉ Quản trị viên, định nghĩa đang đếm, tab "Đang đếm" trên `/chan-ip` với bảng và các trạng thái (AC-1, AC-2, AC-6, AC-8, AC-11)
  - [x] Làm dày backend: `sapBiChan`, sắp xếp `mucDo`/`hetDemLuc`, bộ lọc dùng chung với 0032, chỉ đọc (AC-2 đến AC-5, AC-7)
  - [x] Làm dày giao diện: ô Số lần với thanh mức và nhãn cảnh báo, sắp xếp, luật URL của tab, bàn phím (AC-8 đến AC-12)
  - [x] Khóa lại: OpenAPI, sinh lại `openapi.json` và `schema.d.ts` (AC-13)
- [x] Verify it: `/check verify xem IP đang đếm (sắp bị chặn)`
- [x] Test it: `/test xem IP đang đếm (sắp bị chặn)`

## Slice 32: Xóa bộ đếm IP đang đếm

### 36. Xóa bộ đếm IP đang đếm · done · GA

Quản trị viên xóa sớm bộ đếm của một IP trong tab "Đang đếm" trên `/chan-ip` (spec 0033), khi biết đó là mạng tin cậy (ví dụ mạng tòa nhà) sắp chạm ngưỡng, để khỏi phải chờ bị chặn rồi mới gỡ theo spec 0032. Cần chốt xóa riêng từng loại hay cả hai, có giới hạn số lần xóa hoặc bắt nhập lý do không (để chống lạm dụng, vì đây là nới lỏng một lớp bảo vệ), nhật ký kiểm toán ghi gì, và cách xử lý khi dòng vừa chuyển sang đang chặn hoặc hết cửa sổ ngay lúc bấm.
**Done when:** Quản trị viên xóa bộ đếm của một IP đang đếm thì lần sai hoặc yêu cầu kế tiếp từ IP đó đếm lại từ đầu; dòng đang chặn vẫn đi theo luồng gỡ chặn của 0032; vai trò khác bị chặn cả API lẫn trang; mỗi lần xóa có nhật ký kiểm toán; luật đếm của 0030, 0031 giữ nguyên.

spec [0034](../specs/0034-xoa-bo-dem-ip/index.md) · từ spec [0033](../specs/0033-xem-ip-dang-dem/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `frontend/src/app/(app)/chan-ip/`, `frontend/src/lib/chan-ip.ts`

- [x] Design it (spec): `/architect xóa bộ đếm IP đang đếm`
- [x] Build it: `/develop xóa bộ đếm IP đang đếm`
  - [x] Đường mỏng: `DELETE /api/v1/ip-counters/{loai}` chỉ xóa dòng đang đếm, chỉ Quản trị viên, nút và hộp thoại trên tab "Đang đếm" (AC-1, AC-2, AC-5, AC-9)
  - [x] Làm dày backend: kết quả `DANG_CHAN`/`KHONG_CON_DEM`, kiểm đầu vào dùng chung với 0032, nhật ký hai loại mới, log, ca biên và song song (AC-3, AC-4, AC-6 đến AC-8)
  - [x] Làm dày giao diện: ba nhánh toast, nút sang tab "Đang chặn", focus, bàn phím, `moTa` (AC-10 đến AC-12)
  - [x] Khóa lại: OpenAPI, sinh lại `openapi.json` và `schema.d.ts` (AC-13)
- [x] Verify it: `/check verify xóa bộ đếm IP đang đếm`
- [x] Test it: `/test xóa bộ đếm IP đang đếm`
- [x] Review it (fresh model): `/check review xóa bộ đếm IP đang đếm`
- [x] Document it: `/document xóa bộ đếm IP đang đếm`

## Slice 33: Cảnh báo chủ động khi IP sắp bị chặn

### 37. Cảnh báo chủ động khi IP sắp bị chặn · done · GA

Quản trị viên nhận email khi một IP đang đếm chạm mức `sapBiChan` (spec 0033), ở cả hai loại đăng nhập sai (spec 0030) và quên mật khẩu (spec 0031), để kịp xóa bộ đếm (spec 0034) trước khi cả mạng tòa nhà bị chặn, thay vì phải tự mở tab "Đang đếm". Cần chốt lúc nào thì gửi (ngay khi chạm mức hay gom theo lô), cách chống gửi lặp cho cùng một IP trong một cửa sổ đếm và giới hạn tổng số email khi bị dò từ nhiều IP, gửi cho những Quản trị viên nào, nội dung email (không lộ thông tin tài khoản bị dò), có ghi nhật ký kiểm toán không, và có gửi khi IP thực sự bị chặn không.
**Done when:** một IP vượt mức sắp bị chặn thì Quản trị viên nhận đúng một email cho IP đó trong cửa sổ đếm, kèm link tới `/chan-ip`; bị dò từ nhiều IP thì số email có trần, không thành spam; email gửi sau commit qua `EmailSender`, gửi hỏng không làm hỏng luồng đăng nhập hay quên mật khẩu; luật đếm của 0030, 0031 giữ nguyên.

spec [0035](../specs/0035-canh-bao-ip-sap-chan/index.md) · từ spec [0033](../specs/0033-xem-ip-dang-dem/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `backend/src/main/resources/db/migration/`

- [x] Design it (spec): `/architect cảnh báo chủ động khi IP sắp bị chặn`
- [x] Build it: `/develop cảnh báo chủ động khi IP sắp bị chặn`
  - [x] Đường mỏng đăng nhập: `V33`, `CauGiuLuot` trả `dem_moi` và `chua_canh_bao`, đánh dấu đợt, email tới Quản trị viên sau commit (AC-1, AC-3, AC-6, AC-8)
  - [x] Làm dày luật: móc quên mật khẩu, trần 10 mỗi giờ với khóa advisory, không gửi khi chặn, cô lập lỗi, hồi quy 0030 đến 0034 (AC-2, AC-3, AC-4, AC-5, AC-9, AC-10)
  - [x] Hoàn thiện: nội dung email đầy đủ, `KhoaIp.hienThi`, log, job dọn lịch sử (AC-7, AC-11, AC-12, AC-13)
- [x] Verify it: `/check verify cảnh báo chủ động khi IP sắp bị chặn`
- [x] Test it: `/test cảnh báo chủ động khi IP sắp bị chặn`
- [x] Review it (fresh model): `/check review cảnh báo chủ động khi IP sắp bị chặn`
- [x] Document it: `/document cảnh báo chủ động khi IP sắp bị chặn`

## Slice 34: Tùy chọn nhận cảnh báo IP của Quản trị viên

### 38. Tùy chọn nhận cảnh báo IP của Quản trị viên · done · GA

Mỗi Quản trị viên tự chọn có nhận email cảnh báo IP sắp bị chặn (spec 0035) hay không, và có nhận thêm thư khi IP thực sự bị chặn không, thay vì mọi Quản trị viên đang hoạt động đều nhận cùng một loại thư. Cần chốt cờ nằm ở đâu (cột trên tài khoản hay bảng tùy chọn riêng), giá trị mặc định cho tài khoản cũ và mới, có chặn trường hợp mọi Quản trị viên cùng tắt không (vì tắt hết là mất một lớp bảo vệ), ai được đổi tùy chọn của ai (chỉ chính mình hay cả Admin khác), giao diện đặt ở trang hồ sơ hay `/chan-ip`, thư "đã bị chặn" dùng chung trần 10 mỗi giờ của 0035 hay trần riêng, và có ghi nhật ký kiểm toán khi đổi không.
**Done when:** Quản trị viên bật hoặc tắt được từng loại cảnh báo của mình và thư sau đó đi đúng theo lựa chọn; tài khoản chưa chọn giữ hành vi hiện tại của 0035; vai trò khác không thấy và không đổi được tùy chọn; trần email và luật chống gửi lặp của 0035 giữ nguyên; luật đếm của 0030, 0031 giữ nguyên.

spec [0036](../specs/0036-tuy-chon-canh-bao-ip/index.md) · từ spec [0035](../specs/0035-canh-bao-ip-sap-chan/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `backend/src/main/resources/db/migration/`, `frontend/src/app/(app)/ho-so/`, `frontend/src/lib/canh-bao-ip.ts`

- [x] Design it (spec): `/architect tùy chọn nhận cảnh báo IP của Quản trị viên`
- [x] Build it: `/develop tùy chọn nhận cảnh báo IP của Quản trị viên`
  - [x] Đường mỏng tùy chọn: `V34`, `GET`/`PUT /api/v1/auth/profile/ip-alerts`, nhật ký, người nhận thư sắp chặn lọc theo công tắc, khối trên `/ho-so` lưu ngay khi gạt (AC-1 đến AC-5)
  - [x] Thư "đã bị chặn": nhánh `LuotCuoi` trong `xet`, `xepGuiDaChan` với trần riêng, sự kiện, email, listener, cô lập lỗi (AC-6 đến AC-9, AC-11)
  - [x] Hoàn thiện: chân thư, số người nhận, hộp xác nhận người cuối, neo, trạng thái và bàn phím, hồi quy (AC-10, AC-12 đến AC-16)
- [x] Verify it: `/check verify tùy chọn nhận cảnh báo IP của Quản trị viên`
- [x] Test it: `/test tùy chọn nhận cảnh báo IP của Quản trị viên`
- [x] Review it (fresh model): `/check review tùy chọn nhận cảnh báo IP của Quản trị viên`
- [x] Document it: `/document tùy chọn nhận cảnh báo IP của Quản trị viên`

## Slice 35: Email tóm tắt khi cảnh báo IP vượt trần

### 39. Email tóm tắt khi cảnh báo IP vượt trần · done · GA

Khi trần 10 cảnh báo mỗi 60 phút của spec 0035 đã đầy (hoặc trần riêng của thư "đã bị chặn" ở spec 0036), các cảnh báo sau hiện chỉ để lại log WARN `Bỏ cảnh báo IP sắp bị chặn vì vượt trần`, nên Quản trị viên không biết hệ thống đang bị dò rải từ nhiều IP. Tính năng gửi một thư tóm tắt "đang bị dò từ nhiều IP" thay vì bỏ im lặng. Cần chốt lúc nào gửi (ngay lần vượt trần đầu tiên hay cuối cửa sổ), thư tóm tắt có trần riêng thế nào để chính nó không thành spam, nội dung (số IP bị bỏ, theo loại, vài khóa IP tiêu biểu, link tới `/chan-ip`) mà không lộ tài khoản bị dò, áp cho cả thư sắp chặn lẫn đã chặn hay không, có tôn trọng công tắc của spec 0036 không, và có cần ghi lại các cảnh báo bị bỏ để đếm chính xác thay vì đọc log.
**Done when:** trần cảnh báo IP đầy thì Quản trị viên (theo tùy chọn của 0036) nhận một thư tóm tắt cho biết đang bị dò từ nhiều IP, kèm số lượng và link tới `/chan-ip`; bị dò kéo dài thì số thư tóm tắt có trần riêng; thư gửi sau commit qua `EmailSender`, gửi hỏng không làm hỏng luồng đăng nhập hay quên mật khẩu; trần và luật chống gửi lặp của 0035, 0036 cùng luật đếm của 0030, 0031 giữ nguyên.

spec [0037](../specs/0037-tom-tat-canh-bao-ip/index.md) · từ spec [0035](../specs/0035-canh-bao-ip-sap-chan/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/` (`TomTatCanhBaoIpGhi`, `TomTatCanhBaoIpJob`, `EmailTomTatCanhBaoIp`, `HangChoCanhBaoIpRepository`), `V35`

- [x] Design it (spec): `/architect email tóm tắt khi cảnh báo IP vượt trần`
- [x] Build it: `/develop email tóm tắt khi cảnh báo IP vượt trần`
  - [x] Đường mỏng: `V35`, hàng chờ khi bỏ thư sắp chặn, job gom bằng `UPDATE ... RETURNING`, thư tóm tắt tối thiểu qua listener (AC-1, AC-4, AC-5, AC-9)
  - [x] Làm dày luật: hàng chờ thư đã chặn, rút khi được báo riêng, chia phần theo công tắc, không người nhận, khoảng cách 60 phút, đồng thời (AC-2 đến AC-6)
  - [x] Hoàn thiện: nội dung và bố cục thư, chân thư tập mức, link, cô lập lỗi, dọn, hồi quy (AC-7 đến AC-12)
- [x] Verify it: `/check verify email tóm tắt khi cảnh báo IP vượt trần`
- [x] Test it: `/test email tóm tắt khi cảnh báo IP vượt trần`
- [x] Review it (fresh model): `/check review email tóm tắt khi cảnh báo IP vượt trần`
- [x] Document it: `/document email tóm tắt khi cảnh báo IP vượt trần`

## Slice 36: Gửi & theo dõi phiếu yêu cầu hỗ trợ (UC06)

### 40. Gửi & theo dõi phiếu yêu cầu hỗ trợ · done

Đường mỏng đầu tiên của UC06 Service Desk: cư dân tạo phiếu phản ánh sự cố hoặc yêu cầu hỗ trợ cho căn mình (phân loại Kỹ thuật, An ninh, Vệ sinh, Dịch vụ; tiêu đề, mô tả, vị trí), xem danh sách phiếu của căn theo trạng thái, và mở chi tiết với dòng thời gian xử lý (`API-UC06-01`, `API-UC06-03`, `API-UC06-04`; bảng `PhieuYeuCauHoTro`). Cần chốt: mã ticket tự sinh, ai trong căn được gửi và được xem phiếu của căn, mức ưu tiên do ai đặt, cách lưu dòng thời gian (bảng mới hay suy từ nhật ký), BQL và kỹ thuật xem chi tiết theo phạm vi tòa ra sao khi danh sách điều phối thuộc UC07, và các trường SLA, kỹ thuật viên hiện gì khi UC07 chưa làm.
**Done when:** cư dân gửi được phiếu trên giao diện, phiếu ở trạng thái `Chờ tiếp nhận` và hiện trong danh sách phiếu của căn mình; chi tiết phiếu hiện dòng thời gian và trạng thái; cư dân không xem được phiếu của căn khác, BQL và kỹ thuật chỉ xem trong phạm vi tòa được gán; thiếu trường bắt buộc bị từ chối với lỗi gắn đúng ô nhập.

spec [0038](../specs/0038-gui-theo-doi-phieu-ho-tro/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/hotro/`, `frontend/src/app/(app)/yeu-cau-ho-tro/`, `frontend/src/app/(app)/phieu-ho-tro/`

- [x] Design it (spec): `/architect gửi & theo dõi phiếu yêu cầu hỗ trợ`
- [x] Build it: `/develop gửi & theo dõi phiếu yêu cầu hỗ trợ`
  - [x] Backend đường mảnh: `V36` (cột `vi_tri`, bảng `lich_su_phieu_ho_tro`, bổ sung lịch sử, seed), package `hotro`, gửi phiếu, chi tiết cho cư dân có dòng thời gian (AC-1, AC-3, AC-7, AC-8)
  - [x] Backend làm dày: kiểm đầu vào, nhãn người thực hiện, phạm vi BQL và KT, danh sách và căn của tôi, email BQL sau commit, coverage và OpenAPI (AC-2, AC-4 đến AC-9)
  - [x] Frontend: form `/yeu-cau-ho-tro/moi`, chi tiết `/phieu-ho-tro/[maTicket]`, danh sách `/yeu-cau-ho-tro`, lỗi gắn ô, bàn phím (AC-10 đến AC-13)
- [x] Verify it: `/check verify gửi & theo dõi phiếu yêu cầu hỗ trợ`
- [x] Test it: `/test gửi & theo dõi phiếu yêu cầu hỗ trợ`

## Slice 37: Tệp ảnh, video đính kèm phiếu (UC06)

### 41. Tệp ảnh, video đính kèm phiếu · in-progress

Cư dân (và kỹ thuật) đính ảnh, video minh chứng vào phiếu (`API-UC06-02`; bảng `TepDinhKem`), dùng lại kho tệp dùng chung của spec 0021. Cần chốt: thêm video mp4 và trần 20MB vào kho tệp đang chỉ nhận ảnh thế nào, đính tệp lúc tạo phiếu hay sau đó, số tệp tối đa mỗi phiếu, và ai được xem tệp của phiếu.
**Done when:** cư dân đính được tệp jpg, png, mp4 khi gửi phiếu và xem lại trong chi tiết phiếu; tệp quá 20MB hoặc sai định dạng bị từ chối với thông báo rõ; người ngoài phạm vi phiếu không tải được tệp.

spec [0039](../specs/0039-tep-dinh-kem-phieu-ho-tro/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/common/tep/`, `backend/src/main/java/vn/edu/hust/chungcu/hotro/`, `frontend/src/components/form/`, `frontend/src/app/(app)/yeu-cau-ho-tro/`, `frontend/src/app/(app)/phieu-ho-tro/`

- [x] Design it (spec): `/architect tệp ảnh, video đính kèm phiếu`
- [x] Build it: `/develop tệp ảnh, video đính kèm phiếu`
  - [x] Backend đường mảnh: `V37` (nới CHECK `tep_luu_tru`, `tep_dinh_kem` thành bảng nối), MP4 và MOV, mục đích `Minh chứng sự cố`, tải lên, gắn khi gửi phiếu, `tepDinhKem` và đường xem tệp (AC-1 đến AC-3, AC-5, AC-7, AC-8, AC-10, AC-11)
  - [x] Backend làm dày: giới hạn 10 tệp chưa gắn trước khi đọc body, xóa tệp chưa gắn, gắn theo thứ tự chống deadlock, đủ lỗi, coverage và OpenAPI (AC-4, AC-6, AC-6a, AC-8, AC-9)
  - [x] Frontend: tải XHR có tiến trình, `ChonTepDinhKem`, form gửi phiếu, mục tệp đính kèm có phát video và tải về, WCAG (AC-12 đến AC-17); kiểm qua proxy và trên điện thoại thật (AC-18) để `/check verify`
- [ ] Verify it: `/check verify tệp ảnh, video đính kèm phiếu`
- [x] Test it: `/test tệp ảnh, video đính kèm phiếu`

## Slice 38: Công tắc riêng cho thư tóm tắt cảnh báo IP

### 42. Công tắc riêng cho thư tóm tắt cảnh báo IP · done · GA

Hiện thư tóm tắt "đang bị dò từ nhiều IP" (spec 0037) đi theo hai công tắc "sắp bị chặn" và "đã bị chặn" của spec 0036, nên Quản trị viên muốn vẫn nhận cảnh báo từng IP nhưng không nhận thư tóm tắt thì không có cách nào. Tính năng thêm một công tắc riêng cho thư tóm tắt. Cần chốt: cột mới trên bảng tùy chọn của 0036 hay chỗ khác, giá trị mặc định cho tài khoản cũ và mới (giữ hành vi hiện tại), công tắc mới kết hợp với hai công tắc cũ thế nào khi chia phần thư (AC-6 của 0037), mở rộng `GET`/`PUT /api/v1/auth/profile/ip-alerts` hay thêm endpoint, có tính vào hộp xác nhận "người cuối cùng tắt" của 0036 không, chân thư cảnh báo nhắc tới công tắc mới ra sao, và ghi nhật ký kiểm toán khi đổi.
**Done when:** Quản trị viên tắt được riêng thư tóm tắt trên `/ho-so` mà vẫn nhận cảnh báo từng IP theo 0036; tài khoản chưa chọn giữ đúng hành vi hiện tại của 0037; người tắt không còn nhận thư tóm tắt, hàng chờ vẫn được gom và trần 60 phút giữ nguyên; vai trò khác không thấy và không đổi được công tắc; trần, luật chống gửi lặp của 0035, 0036, 0037 và luật đếm của 0030, 0031 giữ nguyên.

spec [0040](../specs/0040-cong-tac-tom-tat-canh-bao-ip/index.md) · từ spec [0037](../specs/0037-tom-tat-canh-bao-ip/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `backend/src/main/resources/db/migration/`, `frontend/src/app/(app)/ho-so/`

- [x] Design it (spec): `/architect công tắc riêng cho thư tóm tắt cảnh báo IP`
- [x] Build it: `/develop công tắc riêng cho thư tóm tắt cảnh báo IP`
  - [x] Đường mỏng: migration cột `nhan_tom_tat_canh_bao_ip`, `PUT` ba trường, lọc người nhận tóm tắt, công tắc thứ ba tối thiểu (AC-1, AC-2, AC-3, AC-5, AC-12)
  - [x] Làm dày backend: số người nhận tóm tắt, nhật ký, WARN người cuối, chân thư tóm tắt (AC-4, AC-6, AC-7, AC-8)
  - [x] Hoàn thiện giao diện và hồi quy: tách `CongTac`, câu nhắc, focus, hộp xác nhận 0036, Vitest, WCAG (AC-9, AC-10, AC-11, AC-13)
- [x] Verify it: `/check verify công tắc riêng cho thư tóm tắt cảnh báo IP`
- [x] Test it: `/test công tắc riêng cho thư tóm tắt cảnh báo IP`
- [x] Review it (fresh model): `/check review công tắc riêng cho thư tóm tắt cảnh báo IP`
- [x] Document it: `/document công tắc riêng cho thư tóm tắt cảnh báo IP`

## Slice 39: Nâng trần hoặc gộp thư cảnh báo IP theo đợt

### 43. Nâng trần hoặc gộp thư cảnh báo IP theo đợt · done · GA

Hiện mỗi mức cảnh báo IP có trần 10 thư mỗi 60 phút (spec 0035, 0036), phần vượt trần dồn vào thư tóm tắt tối đa một thư mỗi giờ (spec 0037). Khi bị dò rải thường xuyên, Quản trị viên chủ yếu nhận thư tóm tắt muộn tới 60 phút thay vì cảnh báo kịp lúc. Tính năng xem lại cách gửi: nâng trần, hoặc gộp các cảnh báo riêng trong một đợt ngắn thành một thư nhiều IP, thay vì giảm khoảng cách 60 phút của thư tóm tắt. Cần chốt: dấu hiệu nào cho thấy thư tóm tắt "xuất hiện thường xuyên" (đọc từ bảng `tom_tat_canh_bao_ip` hay log), nâng trần hay gộp theo đợt (hay cả hai), đợt dài bao lâu và gom theo mức, loại thế nào, trần mới có cấu hình được không, thư gộp tương tác với hàng chờ và thư tóm tắt của 0037 ra sao (gộp thay thế hay đứng trước tóm tắt), có tôn trọng ba công tắc của 0036, 0040 không, và tổng số thư tối đa mỗi giờ sau thay đổi là bao nhiêu.
**Done when:** khi bị dò rải từ nhiều IP, Quản trị viên nhận cảnh báo về các IP mới trong thời gian ngắn hơn 60 phút mà tổng số thư mỗi giờ vẫn có trần đã chốt; mỗi IP vẫn chỉ được báo một lần trong đợt đếm; công tắc của 0036, 0040 được tôn trọng; thư gửi sau commit qua `EmailSender`, gửi hỏng không làm hỏng luồng đăng nhập hay quên mật khẩu; luật đếm của 0030, 0031 giữ nguyên.

spec [0041](../specs/0041-gop-thu-canh-bao-ip/index.md) · từ spec [0037](../specs/0037-tom-tat-canh-bao-ip/index.md) Follow-up · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `backend/src/main/resources/db/migration/`

- [x] Design it (spec): `/architect nâng trần hoặc gộp thư cảnh báo IP theo đợt`
- [x] Build it: `/develop nâng trần hoặc gộp thư cảnh báo IP theo đợt`
  - [x] Đường mỏng: `V39`, `DotGopCanhBaoIpRepository`, cờ gộp và cron, thư riêng mở đợt, IP sau vào đợt, job đóng đợt, thư gộp tối thiểu trong Mailpit (AC-1, AC-3, AC-4, AC-7, AC-10)
  - [x] Làm dày luật: trần theo thư (đợt đếm theo lúc đóng), không trùng thành viên, kiểm trần khi cần chỗ mới, rút khỏi hàng chờ 0037, đợt nối tiếp, đợt quá hạn, mức đã chặn (AC-2, AC-4, AC-5, AC-6, AC-7, AC-13)
  - [x] Hoàn thiện: nội dung đầy đủ, link và chân thư, cô lập lỗi, dọn đợt, sửa cơ học test cũ, `README` (AC-8, AC-9, AC-10, AC-11, AC-12, AC-14)
- [x] Verify it: `/check verify nâng trần hoặc gộp thư cảnh báo IP theo đợt`
- [x] Test it: `/test nâng trần hoặc gộp thư cảnh báo IP theo đợt`
- [x] Review it (fresh model): `/check review nâng trần hoặc gộp thư cảnh báo IP theo đợt`
- [x] Document it: `/document nâng trần hoặc gộp thư cảnh báo IP theo đợt`

## Slice 40: Thu hẹp phạm vi tài khoản của BQL theo tòa

### 44. Thu hẹp phạm vi tài khoản của BQL theo tòa · done · GA

Hiện BQL quản lý mọi tài khoản cư dân trên toàn khu (spec 0008), dù từ tính năng 25 họ chỉ làm việc trong tòa được gán (spec 0022). Tính năng này thu hẹp phạm vi quản lý tài khoản của BQL theo tòa cư trú của cư dân, qua `TaiKhoanPhamViService`. Cần chốt: cư dân chưa có hồ sơ cư trú nào (tài khoản vừa tạo) thì ai thấy và ai sửa, để không gãy luồng tạo tài khoản rồi thêm hồ sơ; cư dân có hồ sơ ở nhiều tòa, hoặc chỉ còn hồ sơ đã kết thúc, tính theo tòa nào; BQL chưa được gán tòa nào thì thấy gì; tìm kiếm, chi tiết, sửa, khóa, đặt lại mật khẩu cùng chặn một luật; Admin vẫn thấy toàn bộ.
**Done when:** BQL chỉ tìm, xem và thao tác được tài khoản cư dân thuộc tòa mình phụ trách trên cả API lẫn giao diện `/tai-khoan`; tài khoản ngoài phạm vi trả lỗi có mã rõ ràng và không lộ thông tin; luồng BQL tạo tài khoản cư dân rồi thêm hồ sơ cư trú vẫn chạy trọn; Admin không bị ảnh hưởng; có dữ liệu mẫu và test cho cư dân ở tòa khác.

spec [0042](../specs/0042-pham-vi-tai-khoan-bql-toa/index.md) · từ Deferred (spec [0022](../specs/0022-gan-nhan-vien-toa-nha/index.md) Follow-up, spec [0008](../specs/0008-quan-ly-tai-khoan/index.md))

- [x] Design it (spec): `/architect thu hẹp phạm vi tài khoản của BQL theo tòa`
- [x] Build it: `/develop thu hẹp phạm vi tài khoản của BQL theo tòa`
  - [x] Đường mỏng: `ToaCuDanQuery`, `PhamViToaTaiKhoan`, `kiemThay` mới ở danh sách, chi tiết và bảy endpoint ghi, seed `0900000015`, test hai tòa và chạy đua (AC-1 đến AC-6, AC-10, AC-12, AC-13)
  - [x] Bộ lọc `maToaNha`, `chuaCoHoSo` và trường `toaNha`, OpenAPI (AC-7, AC-8, AC-10)
  - [x] Giao diện `/tai-khoan`: cột Tòa, ô lọc Tòa cho BQL, dòng "Tòa cư trú", WCAG AA (AC-11)
  - [x] Ô chọn cư dân khớp chính xác và `dinhDanhXacNhan` khi thêm hồ sơ cư trú, test hiệu năng, `verify.md` (AC-4, AC-9, AC-14)
- [x] Verify it: `/check verify thu hẹp phạm vi tài khoản của BQL theo tòa`
- [x] Test it: `/test thu hẹp phạm vi tài khoản của BQL theo tòa`
- [x] Review it (fresh model): `/check review thu hẹp phạm vi tài khoản của BQL theo tòa`
- [x] Document it: `/document thu hẹp phạm vi tài khoản của BQL theo tòa`

## Slice 41: Ô lọc Tòa cho Admin trên `/tai-khoan`

### 45. Ô lọc Tòa cho Admin trên `/tai-khoan` · done

Tính năng 44 đã thêm bộ lọc `maToaNha` và `chuaCoHoSo` trên API cho cả Admin, nhưng ô lọc Tòa trên giao diện chỉ hiện với BQL, vì danh sách tòa lấy từ `GET /api/v1/buildings` mà Admin không gọi được (spec 0042, AC-11). Tính năng này cho Admin cũng có ô lọc Tòa. Cần chốt: mở `GET /api/v1/buildings` cho Admin (Admin thấy mọi tòa) hay trả danh sách tòa kèm trang tài khoản; nếu mở endpoint thì Admin có được thấy thêm gì khác ở trang tòa nhà không, và ma trận `muc-chuc-nang.ts` có đổi không.
**Done when:** Admin thấy ô chọn có nhãn "Tòa" trên `/tai-khoan` với "Tất cả", mọi tòa và "Chưa có hồ sơ", lựa chọn nằm trên URL và về trang 1 như của BQL; phạm vi và luật của BQL theo spec 0042 giữ nguyên; Admin không được thêm quyền ghi nào mới; `PhanQuyenCoverageTest` vẫn xanh; đạt WCAG AA.

từ Deferred (spec [0042](../specs/0042-pham-vi-tai-khoan-bql-toa/index.md) Follow-up)

spec [0043](../specs/0043-o-loc-toa-admin-tai-khoan/index.md)

code in `backend/src/main/java/vn/edu/hust/chungcu/auth/controller/LuaChonToaNhaController.java`, `frontend/src/app/(app)/tai-khoan/tai-khoan-view.tsx`

- [x] Design it (spec): `/architect ô lọc tòa cho admin trên /tai-khoan`
- [x] Build backend: `/develop ô lọc tòa cho admin trên /tai-khoan backend`
  - [x] Endpoint `GET /api/v1/accounts/building-options` chỉ Admin, sắp theo tên, test phân quyền và không hồi quy, OpenAPI (AC-1, AC-2, AC-3, AC-10)
- [x] Verify backend: `/check verify ô lọc tòa cho admin trên /tai-khoan backend`
- [x] Build frontend: `/develop ô lọc tòa cho admin trên /tai-khoan frontend`
  - [x] Ô Tòa cho Admin: nguồn theo vai trò, dòng gợi ý, lựa chọn tạm, lỗi tải, test Vitest, bàn phím và tương phản (AC-4, AC-5, AC-6, AC-7, AC-8, AC-9, AC-10)
- [x] Verify it: `/check verify ô lọc tòa cho admin trên /tai-khoan`
- [x] Test it: `/test ô lọc tòa cho admin trên /tai-khoan`

## Slice 42: Lọc nhân viên theo tòa phụ trách trên `/tai-khoan`

### 46. Lọc nhân viên theo tòa phụ trách trên `/tai-khoan` · done

Ô "Tòa" hiện có trên `/tai-khoan` chỉ lọc theo hồ sơ cư trú của cư dân (spec 0042, 0043), nên Admin chưa tìm được nhân viên (BQL, kỹ thuật, ...) theo tòa họ được gán trong `phan_cong_toa_nha` (spec 0022). Tính năng này thêm một bộ lọc riêng cho việc đó, không đổi nghĩa ô "Tòa" cũ. Cần chốt: một ô mới (ví dụ `maToaNhaPhuTrach`) hay một chế độ của ô cũ; chỉ Admin hay cả BQL cũng dùng; kết hợp thế nào với bộ lọc vai trò và với ô "Tòa" theo hồ sơ cư trú khi chọn cả hai; có tính phân công đã kết thúc không; có cần lựa chọn "Chưa được gán tòa" không; danh sách tòa lấy từ nguồn nào (dùng lại `GET /api/v1/accounts/building-options` của spec 0043 hay không).
**Done when:** Admin chọn một tòa trong ô lọc có nhãn rõ ràng trên `/tai-khoan` và chỉ thấy nhân viên đang được phân công ở tòa đó; lựa chọn nằm trên URL và về trang 1; ô "Tòa" theo hồ sơ cư trú và phạm vi của BQL theo spec 0042 giữ nguyên; không thêm quyền ghi nào mới; `PhanQuyenCoverageTest` vẫn xanh; có test cho nhân viên gán nhiều tòa và nhân viên chưa được gán; đạt WCAG AA.

từ Deferred (spec [0043](../specs/0043-o-loc-toa-admin-tai-khoan/index.md) Follow-up)

spec [0044](../specs/0044-loc-nhan-vien-toa-phu-trach/index.md)

code in `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/ToaPhuTrachQuery.java`

- [x] Design it (spec): `/architect lọc nhân viên theo tòa phụ trách trên /tai-khoan`
- [x] Build backend: `/develop lọc nhân viên theo tòa phụ trách trên /tai-khoan backend`
  - [x] Tham số `maToaNhaPhuTrach` và `chuaPhanCongToa` qua `ToaPhuTrachQuery`, kiểm lỗi, ghép VÀ, BQL ra trang rỗng, test tích hợp (AC-1, AC-2, AC-3, AC-5)
  - [x] Trường `chuaGanToa` và `toaNhaPhuTrach` trong `TaiKhoanTomTat`, đọc theo lô, sửa chỗ dựng record, OpenAPI (AC-4, AC-5, AC-12)
- [x] Verify backend: `/check verify lọc nhân viên theo tòa phụ trách trên /tai-khoan backend`
- [x] Build frontend: `/develop lọc nhân viên theo tòa phụ trách trên /tai-khoan frontend`
  - [x] Tách component ô lọc; ô "Tòa phụ trách" cho Admin với dòng gợi ý, lựa chọn tạm, "Chưa được gán tòa", dùng chung query `building-options`, test Vitest (AC-6, AC-7, AC-8, AC-9)
  - [x] Cột "Tòa phụ trách" cho Admin qua `hienToaPhuTrach`, sửa fixture, bàn phím và tương phản (AC-10, AC-11, AC-12)
- [x] Verify it: `/check verify lọc nhân viên theo tòa phụ trách trên /tai-khoan`
- [x] Test it: `/test lọc nhân viên theo tòa phụ trách trên /tai-khoan`

## Slice 43: Sắp tòa cư trú theo tên trong danh sách tài khoản

### 47. Sắp tòa cư trú theo tên trong danh sách tài khoản · in-progress

Trên cùng một dòng của `/tai-khoan`, `toaNha` (tòa cư trú, spec 0042 AC-8) đang sắp theo mã tòa, còn `toaNhaPhuTrach` (spec 0044 AC-4) và ô chọn tòa (spec 0043) sắp theo tên, nên cư dân ở nhiều tòa thấy thứ tự lệch. Tính năng này cho `toaNha` sắp theo `ten_toa_nha` (collation `vi-VN-x-icu`) rồi `ma_toa_nha`, trong `ToaCuDanQuery.toaCua`. Cần chốt: chi tiết tài khoản và phản hồi các thao tác ghi (cùng đi qua `timChiTiet`) có đổi theo không; ghi lại thay đổi hợp đồng của AC-8 thế nào (spec mới thay thế một phần spec 0042).
**Done when:** `toaNha` trong danh sách và chi tiết tài khoản sắp theo tên tòa rồi mã, không lặp, vẫn chỉ một truy vấn theo lô cho cả trang; cột "Tòa" trên `/tai-khoan` hiện đúng thứ tự đó; có test với hai tòa có tên sắp khác thứ tự mã; lọc, phạm vi của BQL và OpenAPI không đổi gì khác.

từ Deferred (spec [0044](../specs/0044-loc-nhan-vien-toa-phu-trach/index.md) Hệ quả, spec [0042](../specs/0042-pham-vi-tai-khoan-bql-toa/index.md) AC-8)

spec [0045](../specs/0045-sap-toa-cu-tru-theo-ten.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/repository/ToaCuDanQuery.java`

- [x] Design it (spec): `/architect sắp tòa cư trú theo tên trong danh sách tài khoản`
- [x] Build backend: `/develop sắp tòa cư trú theo tên trong danh sách tài khoản backend`
  - [x] `ORDER BY` theo tên rồi mã trong `ToaCuDanQuery.toaCua`, `ToaCuDanQueryIntegrationTest`, kiểm thứ tự ở chi tiết và thao tác sửa (AC-1, AC-2, AC-3)
  - [x] Mô tả `@Schema` cho `toaNha` ở hai DTO, ghi lại `openapi.json`, ghi chú thay thế ở AC-8 của spec 0042 (AC-3, AC-4)
- [x] Verify backend: `/check verify sắp tòa cư trú theo tên trong danh sách tài khoản backend`
- [x] Build frontend: `/develop sắp tòa cư trú theo tên trong danh sách tài khoản frontend`
  - [x] `pnpm gen:api`, JSDoc và case Vitest cho `hienToaCuTru` giữ thứ tự server trả (AC-4, AC-5)
- [x] Verify it: `/check verify sắp tòa cư trú theo tên trong danh sách tài khoản`
- [x] Test it: `/test sắp tòa cư trú theo tên trong danh sách tài khoản`

## Slice 44: Ẩn hoặc hiện cột trên bảng tài khoản

### 48. Ẩn hoặc hiện cột trên bảng tài khoản · done

Bảng `/tai-khoan` của Admin có tám cột (BQL có bảy), nên dễ phải cuộn ngang trên màn hình nhỏ. Tính năng này cho người dùng tự chọn cột nào hiện trên bảng, chỉ đổi cách hiển thị ở giao diện. Cần chốt: cột nào luôn hiện (ví dụ "Họ tên", vì chứa link vào chi tiết); mặc định hiện đủ cột hay ẩn bớt trên màn hình nhỏ; lựa chọn được nhớ ở đâu (URL, trình duyệt hay tài khoản) và có tách theo người dùng trên máy dùng chung không; làm riêng cho `/tai-khoan` hay thêm vào `DataTable` dùng chung để bảng khác bật sau.
**Done when:** Admin và BQL ẩn, hiện được từng cột cho phép ẩn trên `/tai-khoan` và đưa về mặc định được; cột luôn hiện không ẩn được; lựa chọn còn nguyên khi đổi trang, đổi bộ lọc và theo cách nhớ đã chốt; BQL không thấy cột "Tòa phụ trách" trong danh sách chọn; bộ lọc, phân trang, API và các bảng khác không đổi; dùng được hoàn toàn bằng bàn phím và đạt WCAG AA.

từ Deferred (spec [0044](../specs/0044-loc-nhan-vien-toa-phu-trach/index.md) Follow-up)

spec [0046](../specs/0046-an-hien-cot-tai-khoan.md) · code in `frontend/src/components/data/`, `frontend/src/app/(app)/tai-khoan/`

- [x] Design it (spec): `/architect ẩn hoặc hiện cột trên bảng tài khoản`
- [x] Build frontend: `/develop ẩn hoặc hiện cột trên bảng tài khoản frontend`
  - [x] Đường mỏng: nút "Cột" trong `DataTable`, nhớ lựa chọn theo người dùng, bật ở `/tai-khoan` (AC-1, AC-2, AC-3, AC-4, AC-7, AC-8, AC-12, AC-14)
  - [x] Số cột ẩn trên nút, "Hiện tất cả cột", focus và bàn phím (AC-5, AC-6, AC-13)
  - [x] Lưu trữ bền: dữ liệu hỏng, trình duyệt chặn lưu, đồng bộ tab (AC-9, AC-10, AC-11)
  - [x] Test theo kịch bản của spec, cập nhật `frontend/design.md` (AC-4, AC-13, AC-14)
- [x] Verify it: `/check verify ẩn hoặc hiện cột trên bảng tài khoản`
- [x] Test it: `/test ẩn hoặc hiện cột trên bảng tài khoản`

## Slice 45: Ẩn cư dân cũ khỏi danh sách tài khoản của tòa

### 49. Ẩn cư dân cũ khỏi danh sách tài khoản của tòa · done

Hồ sơ `Hết hiệu lực` vẫn được tính vào tòa của cư dân (spec 0042 AC-3), nên người đã chuyển đi nằm mãi trong danh sách `/tai-khoan` của BQL tòa cũ và danh sách dài dần. Tính năng này mặc định ẩn cư dân chỉ còn hồ sơ `Hết hiệu lực` đã quá lâu, và cho người dùng bật hiện lại khi cần. Cần chốt: mốc "quá lâu" là bao nhiêu và tính từ ngày nào; cư dân có hồ sơ ở nhiều tòa thì xét theo từng tòa hay toàn khu; Admin và ô lọc "Tòa" có theo cùng mặc định không; tìm đúng tên hay số điện thoại của một người đang bị ẩn thì báo thế nào.
**Done when:** BQL mở `/tai-khoan` mặc định không thấy cư dân chỉ còn hồ sơ `Hết hiệu lực` quá mốc đã chốt, và bật hiện lại được bằng một lựa chọn có nhãn, nằm trên URL và về trang 1; cư dân còn hồ sơ `Hợp lệ` hoặc `Chờ xác minh` ở tòa đang xét, và cư dân chưa có hồ sơ nào, vẫn hiện như cũ; tổng số và phân trang khớp với danh sách đang hiện; đây chỉ là cách lọc danh sách, nên BQL tòa cũ vẫn mở được chi tiết và thao tác theo phạm vi của spec 0042.

từ Deferred (spec [0042](../specs/0042-pham-vi-tai-khoan-bql-toa/index.md) Follow-up)

spec [0047](../specs/0047-an-cu-dan-cu-tai-khoan/index.md) · code in `backend/src/main/java/vn/edu/hust/chungcu/auth/`, `frontend/src/app/(app)/tai-khoan/`

- [x] Design it (spec): `/architect ẩn cư dân cũ khỏi danh sách tài khoản của tòa`
- [x] Build backend: `/develop ẩn cư dân cũ khỏi danh sách tài khoản của tòa backend`
  - [x] Luật ẩn theo tòa và mốc 90 ngày, tham số `hienCuDanCu`, Admin và phạm vi không đổi (AC-1, AC-2, AC-3, AC-4, AC-5, AC-6, AC-7)
  - [x] Cư dân cũ mẫu trong seed, test hiệu năng, `openapi.json` (AC-1, AC-5, AC-11)
- [x] Verify backend: `/check verify ẩn cư dân cũ khỏi danh sách tài khoản của tòa backend`
- [x] Build frontend: `/develop ẩn cư dân cũ khỏi danh sách tài khoản của tòa frontend`
  - [x] Ô "Hiện cả cư dân cũ" nối với URL và "Xóa bộ lọc" (AC-8, AC-10)
  - [x] Câu nhắc và nút bật hiện trong khung rỗng, chuyển focus (AC-9, AC-10)
- [x] Verify it: `/check verify ẩn cư dân cũ khỏi danh sách tài khoản của tòa`
- [x] Test it: `/test ẩn cư dân cũ khỏi danh sách tài khoản của tòa`

## Deferred

Ngoài phạm vi đợt này, ghi lại để kế hoạch trung thực. Mỗi phân hệ sẽ được chia thành các tính năng nhỏ khi bạn chạy lại `/scope` tới lượt nó.

- **Ẩn hoặc hiện cột cho các bảng nhiều cột khác**: bật `khoaChonCot` của `DataTable` cho `/thong-bao-phi`, `/nhat-ky` khi có người cần · from spec 0046
- **Đợt gộp cảnh báo IP dài hơn khi nối tiếp**: nếu dò liên tục quá 50 phút xảy ra thường xuyên (xem `dot_gop_canh_bao_ip`, `tom_tat_canh_bao_ip`), cho đợt nối tiếp dài hơn thay vì nâng trần · needs a decision · from spec 0041
- **Bảng tùy chọn thông báo riêng cho Quản trị viên**: chỉ khi có thêm loại thư cảnh báo IP thứ tư, thay cho mẫu một cột boolean mỗi loại · needs a decision · from spec 0040
- **Bổ sung tệp sau khi gửi phiếu và tua video**: cư dân thêm tệp khi phiếu chưa hoàn thành (ghi dòng thời gian), hỗ trợ `Range` để tua video khi chưa tải xong · needs a decision · from spec 0039
- **Danh sách IP tin cậy miễn đếm**: nếu một mạng tin cậy phải xóa bộ đếm lặp lại nhiều lần (bảng mới, hạn dùng, nhật ký) · needs a decision · from spec 0034
- **Lý do hoặc giới hạn số lần xóa bộ đếm IP**: nếu nhật ký cho thấy xóa bộ đếm bị lạm dụng · needs a decision · from spec 0034
- **Gỡ chặn IP không cần đăng nhập**: nếu bản demo hay tự chặn chính Quản trị viên, một lệnh quản trị chạy trong container thay cho SQL tay · needs a decision · from spec 0032
- **CAPTCHA trên trang quên mật khẩu**: nếu trần chung 100 mỗi giờ thực sự bị đốt từ nhiều IP (log WARN `GIOI_HAN_CHUNG`) · needs a decision · from spec 0031
- **Mở, chốt và ghi bù kỳ chỉ số**: kỳ hiện tính theo tháng đang chạy, nên tháng bị lỡ không ghi bù được; làm khi cần khóa sổ kỳ hoặc ghi muộn (ngoài 81 API) · needs a decision · from UC03
- **Cư dân xem lịch sử tiêu thụ**: cư dân xem chỉ số và lượng điện, nước của căn mình qua các kỳ (ngoài 81 API) · needs a decision · from UC03
- **Điều chỉnh hoặc thu hồi thông báo phí đã phát hành**: sửa sai sót sau phát hành khi chưa có giao dịch, kèm email đính chính (ngoài 81 API); tính năng 30 đã để lại luật nối (chỉ thu hồi thông báo không có giao dịch nào ngoài 'Đã hủy') · needs a decision · from spec 0026, spec 0027
- **Hủy quyết định xác minh chỉ số**: BQL hoàn tác một lần duyệt hoặc từ chối nhầm; hiện không làm được, phải sửa trong database · needs a decision · from spec 0019
- **Siết kho tệp dùng chung**: giới hạn số tệp chưa gắn mỗi người, job đối chiếu tệp lạc trên đĩa, quy định thời gian giữ ảnh và hướng dẫn sao lưu volume `tep-data-prod` · needs a decision · from spec 0021
- **BQL xem ảnh cũ đã thay của bản ghi chỉ số**: hiện ảnh cũ chỉ còn trên đĩa và trong nhật ký (ngoài 81 API) · needs a decision · from spec 0021
- **Xuất tổng hợp chỉ số ra tệp**: kế toán tải tổng hợp của kỳ và tòa ra CSV (ngoài 81 API) · needs a decision · from spec 0020
- **Lượng đồng hồ khu vực chung**: kế toán xem lượng của đồng hồ khu vực dùng chung để đối chiếu tổng tòa hoặc phân bổ (ngoài 81 API) · needs a decision · from spec 0020
- **Gán lại thông báo cho giao dịch 'Không tìm thấy hóa đơn'**: kế toán gắn một thông báo thu được cho giao dịch chuyển khoản chờ không có thông báo, rồi chạy đối soát lại; giao dịch cổng luôn có thông báo nên không cần · needs a decision · from spec 0028
- **Truy vấn chủ động VNPAY khi mất IPN**: gọi `querydr` cho yêu cầu quá hạn chưa có kết quả, để không phải đối chiếu sao kê bằng tay; kèm cân nhắc giới hạn tần suất webhook · needs a decision · from spec 0028
- **Khóa sổ thu tiền theo ngày**: không cho hủy giao dịch đã gạch nợ sau khi chốt quỹ cuối ngày; hiện hủy được bất kỳ lúc nào, chỉ có nhật ký làm chốt chặn · needs a decision · from spec 0027
- **UC07 Điều phối & nghiệm thu SLA**: giao việc, tạm hoãn, đánh giá (7 API) · needs a decision
- **UC08 Bảo trì & thiết bị kỹ thuật**: kế hoạch, checklist, phiếu công việc (7 API) · needs a decision
- **UC09 Tiện ích & đặt chỗ**: slot, giữ chỗ 10 phút, QR check in (7 API) · needs a decision
- **UC10 Thông báo & truyền thông**: soạn, phát hành, lượt đọc (5 API) · needs a decision
- **UC11 Khảo sát & biểu quyết**: đợt khảo sát, nộp phiếu, kết quả (6 API) · needs a decision
- **UC12 Báo cáo & thống kê**: KPI, báo cáo, xuất file nền (5 API) · needs a decision
- **Nhãn "Cư dân cũ" trên bảng tài khoản**: đánh dấu dòng là cư dân cũ khi đã bật hiện, cần thêm một trường trong API · needs a decision · from spec 0047
- **Phạm vi tòa riêng theo từng vai trò**: người vừa có vai trò toàn khu (BQT, kế toán) vừa có vai trò theo tòa chỉ ghi được ở tòa được gán; phải đổi `PhamViTruyCap` và các chỗ kiểm phạm vi · needs a decision · from spec 0022
- **Sửa và xóa tòa nhà, tầng**: sửa tên, địa chỉ tòa; xóa tòa hoặc tầng chưa có căn hộ (ngoài 81 API) · needs a decision · from spec 0011
- **Xóa căn hộ và đổi tầng của căn nhập nhầm**: xóa căn chưa có dữ liệu liên quan, chuyển căn sang tầng khác (ngoài 81 API) · needs a decision · from spec 0012
- **Tầng hầm và đánh số tầng đặc biệt**: tầng hầm, tầng lửng, bỏ số 13; mô hình hiện chỉ có tầng 1 đến 99 liên tục · needs a decision · from spec 0011
- **Nhân khẩu phụ thuộc không có tài khoản**: ghi nhận trẻ nhỏ hoặc người phụ thuộc chưa có số điện thoại và email riêng trong `cu_dan` · needs a decision
- **Tra cứu phương tiện toàn tòa**: màn hình danh sách để BQL và kế toán tìm xe theo biển số, loại xe và trạng thái thẻ xe trên toàn khu (ngoài 81 API) · needs a decision
- **Sửa thông tin phương tiện**: BQL sửa nhãn hiệu màu sắc hoặc biển số của xe đã đăng ký thay vì hủy rồi đăng ký lại (ngoài 81 API) · needs a decision · from spec 0016
- **Tự tạm dừng thẻ xe khi chủ xe thôi cư trú**: nối sự kiện sau commit từ `cutru` sang `phuongtien` nếu nhãn cảnh báo không đủ · needs a decision · from spec 0016

## Legend

**The decision box.** Mỗi tính năng có đúng một ô quyết định, là ô có nhãn kết thúc bằng `(spec)`. Chữ có thể khác nhau (`Design it (spec)` thông thường, `Decide the stack (spec)` ở Stack & kiến trúc), nên các skill tìm nó theo hậu tố `(spec)`, không theo nhãn chính xác. Mọi ô khác là ô thực thi, và `/architect` không bao giờ tick chúng.

**Feature lifecycle**: scope cập nhật khi một tính năng tiến lên; mỗi dòng là trạng thái nó hiển thị và ai đặt nó:

| State                            | Set by                                                                            | The feature shows                                                                                                                                                                                                                                                                                                                                                       |
| -------------------------------- | --------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `planned` · needs a decision     | `/scope`                                                                          | một ô: `Design it (spec): /architect <feature>`                                                                                                                                                                                                                                                                                                                         |
| `in-progress` (designed)         | **`/architect` khi chốt spec**                                                    | `Design it` đã tick (một spec cho cả backend và frontend); có link spec; `Build backend: /develop <feature> backend` và `Build frontend: /develop <feature> frontend`, mỗi ô kèm các mốc của phần đó (tổng **2 đến 5 mốc**); `Verify backend` sau `Build backend`; các ô kết thúc theo tier (`Verify it` từ Alpha, `Test it` từ Beta, `Review it` + `Document it` ở GA) |
| `in-progress` (building)         | `/develop`                                                                        | các ô mốc được tick dần; có đường dẫn code                                                                                                                                                                                                                                                                                                                              |
| `in-progress` (backend verified) | `/check verify <feature> backend`                                                 | `Build backend` và các mốc của nó đã tick; `Verify backend` đã tick                                                                                                                                                                                                                                                                                                     |
| `in-progress` (verified)         | `/check verify <feature>`                                                         | `Build frontend` và các mốc đã tick; `Verify it` (cả backend lẫn frontend) đã tick                                                                                                                                                                                                                                                                                      |
| `done`                           | **bạn, khi bạn thấy đủ** (skill nào cũng đặt được khi bạn bảo); `/sync` đối chiếu | các ô bạn đã chạy được tick, ô bỏ qua ghi là skipped; bước cuối của tier (`Prototype` sau `/develop`; `Alpha` sau `/check verify`; `Beta`/`GA` sau `/test`) là thời điểm gợi ý để gọi là xong                                                                                                                                                                           |

- **Bước tiếp theo** = ô đầu tiên chưa tick (luôn là một lệnh hoặc một mốc được theo dõi).
- **Hình dạng ô từ tính năng 17** (tính năng 1 đến 16 giữ nguyên dạng cũ làm lịch sử):

  ```markdown
  - [ ] Design it (spec): `/architect <feature>`
  - [ ] Build backend: `/develop <feature> backend`
    - [ ] <mốc backend> (AC-...)
  - [ ] Verify backend: `/check verify <feature> backend`
  - [ ] Build frontend: `/develop <feature> frontend`
    - [ ] <mốc frontend> (AC-...)
  - [ ] Verify it: `/check verify <feature>`
  - [ ] Test it: `/test <feature>`
  ```

  `Verify backend` chỉ gọi API và xem database (không mở giao diện); `Verify it` chạy lại toàn bộ đường đi qua giao diện. Tính năng chỉ có backend thì bỏ `Build frontend` và gộp hai lần verify làm một. Commit một lần sau `Verify it`.

- **Git**: một nhánh cho mỗi phân hệ, `feat/<phân hệ>` theo tên package (`feat/canho`, `feat/cutru`); mỗi tính năng nhỏ trong phân hệ là đúng một commit `feat(<phân hệ>): ...`, tạo khi đã xong cả backend lẫn frontend.
- **needs a decision** = chạy `/architect` trước; nếu không có tag này thì đi thẳng `/develop` (hoặc `/audit` cho quy chuẩn & công cụ). Tag mất đi khi spec được chốt.
- **Việc build chi tiết nằm trong `## Build plan` của spec, không nằm ở đây**: scope chỉ giữ phần tóm tắt theo mốc.
- **Status** `planned` → `in-progress` → `done`, cộng thêm `existing` (có trước workflow) và `dropped` (bỏ khỏi phạm vi, giữ lại làm lịch sử).
- **Approach tag** cạnh tiêu đề (ví dụ `· Facade`) ghi đè cách làm mặc định cho riêng tính năng đó; không có tag là dùng mặc định.
- **Workflow tier tag** cạnh tiêu đề (ví dụ `· GA`) đặt mức kỹ lưỡng riêng cho tính năng đó; không có tag là dùng mặc định. Nó quyết định các ô kiểm tra và gợi ý tiếp theo của mỗi skill.
- **Workflow** (dòng đầu file) là mặc định của dự án, những gì chạy sau `/develop`: **Prototype** = không gì cả; **Alpha** = `/check verify`; **Beta** = `/check verify` rồi `/test`; **GA** = thêm `/check review` bằng model khác, rồi `/document`. Tính năng xây trên một quyết định chưa phê duyệt (spec `Assumed`) vẫn bị đánh dấu, nhưng không bao giờ chặn `done`.
- **Pointer line** (`spec <n> · code in <path>`): link spec do `/architect` thêm, đường dẫn code do `/develop` thêm.
