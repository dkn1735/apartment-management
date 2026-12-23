# Hệ thống Quản lý Chung cư

Đồ án IT3930. Backend Spring Boot 4.1 (Java 25), frontend Next.js 16, PostgreSQL 18. Quyết định stack và kiến trúc nằm ở [spec 0001](docs/specs/0001-stack-kien-truc/index.md).

## Cần có trên máy

Java 25, Node.js 24, pnpm 12.17.0 (`npm i -g pnpm@12.17.0`), Docker Desktop.

## Chạy local

1. Tạo file cấu hình từ các bản mẫu và điền mật khẩu, khóa của bạn (ba file này không commit):
   - `.env.example` → `.env`
   - `backend/.env.example` → `backend/.env` (mật khẩu DB phải trùng `POSTGRES_PASSWORD`)
   - `frontend/.env.example` → `frontend/.env.local`
2. Bật PostgreSQL (cổng 5433 trên máy) và Mailpit: `docker compose up -d`. Mailpit là hộp thư giả cho dev: mọi email của hệ thống (đặt lại mật khẩu, thông báo phí, biên nhận, phiếu hỗ trợ) gửi tới đây khi `backend/.env` không đặt `MAIL_HOST`, xem ở http://localhost:8025
3. Chạy backend: `cd backend` rồi `mvnw.cmd spring-boot:run` (http://localhost:8080, Swagger ở `/swagger-ui.html`)
4. Chạy frontend: `cd frontend`, `pnpm install`, rồi `pnpm dev` (http://localhost:3000)

Trình duyệt chỉ gọi `http://localhost:3000/api/v1/...`; Next.js chuyển tiếp sang backend, nên backend không bật CORS.

## Database và dữ liệu mẫu

Backend khởi động là Flyway tự tạo schema từ `backend/src/main/resources/db/migration` ([spec 0002](docs/specs/0002-mo-hinh-du-lieu/index.md)). Không sửa file `V<n>` đã chạy; thay đổi schema là một file `V<n>` mới.

Dữ liệu mẫu nằm ở `db/seed` và chỉ được nạp khi bật profile `seed`: `SPRING_PROFILES_ACTIVE=dev,seed` trong `backend/.env` (có sẵn trong bản mẫu), `prod,seed` trong `docker-compose.prod.yml`. Test không bật seed.

Mọi tài khoản mẫu dùng chung mật khẩu **`ChungCu@2026`**. Mật khẩu này công khai trong repo, nên chỉ bật seed trên máy cá nhân, không bao giờ trên máy chủ mở ra Internet.

| Số điện thoại | Email                  | Vai trò                       |
| ------------- | ---------------------- | ----------------------------- |
| 0900000001    | admin@chungcu.test     | Admin                         |
| 0900000002    | bql@chungcu.test       | Ban quản lý tòa A             |
| 0900000003    | kythuat@chungcu.test   | Kỹ thuật tòa A                |
| 0900000004    | ketoan@chungcu.test    | Kế toán                       |
| 0900000005    | baove@chungcu.test     | Bảo vệ tòa A                  |
| 0900000006    | bqt@chungcu.test       | Cư dân A-0101 và Ban quản trị |
| 0900000007    | cudan@chungcu.test     | Cư dân A-0201                 |
| 0900000008    | bikhoa@chungcu.test    | Cư dân, tài khoản `Tạm khóa`  |
| 0900000009    | chuho@chungcu.test     | Cư dân, chủ hộ A-0103         |
| 0900000010    | khachthue@chungcu.test | Cư dân, khách thuê A-0204     |
| 0900000011    | bql.b@chungcu.test     | Ban quản lý tòa B             |
| 0900000012    | kythuat.b@chungcu.test | Kỹ thuật tòa B                |
| 0900000013    | baove.b@chungcu.test   | Bảo vệ tòa B                  |
| 0900000014    | cudan.b@chungcu.test   | Cư dân B-0101                 |
| 0900000015    | chuahoso@chungcu.test  | Cư dân chưa có hồ sơ cư trú   |
| 0900000016    | cudan.cu@chungcu.test  | Cư dân cũ của tòa B           |

Seed chỉ thêm dòng còn thiếu, không cập nhật dòng đã có. Muốn làm sạch database và nạp lại từ đầu: `docker compose down -v` (xóa volume dữ liệu dev), rồi `docker compose up -d` và chạy lại backend. Với bản demo: `docker compose -f docker-compose.prod.yml down -v`.

Chỉ số điện nước và phiếu hỗ trợ mẫu được tính theo ngày nạp seed: chỉ số có sẵn cho tháng trước (để tính phí ngay) và một phần tháng này. Database đã nạp seed từ trước không nhận đủ chỉ số tháng trước, nên hãy làm sạch rồi nạp lại trước khi demo.

## Kịch bản demo

[docs/demo/kich-ban-demo.md](docs/demo/kich-ban-demo.md) hướng dẫn từng bước các luồng chính từ UC01 đến UC06: căn hộ, cư trú, chỉ số, tính phí và đối soát, thanh toán trực tuyến, yêu cầu hỗ trợ. Kịch bản dùng bản dev để xem email trong Mailpit.

## Đăng nhập

Mở http://localhost:3000, trang được bảo vệ sẽ chuyển về `/dang-nhap`. Đăng nhập bằng số điện thoại hoặc email của một tài khoản mẫu ở bảng trên, mật khẩu `ChungCu@2026` (cần bật profile `seed`). Sau khi đăng nhập bạn vào trang Tổng quan (`/`). Tài khoản `0900000008` đang `Tạm khóa`, dùng để thử thông báo bị khóa. Cách hoạt động nằm ở [spec 0004](docs/specs/0004-dang-nhap-ho-so/index.md).

- Token nằm trong cookie `HttpOnly` (`access_token` sống 15 phút, `refresh_token` và `phien` sống 7 ngày); JavaScript không đọc được. Phiên được tự làm mới khi `access_token` hết hạn; muốn đổi tài khoản thì đăng xuất rồi đăng nhập lại.
- `JWT_SECRET` phải dài ít nhất 32 byte và khác chuỗi mẫu trong `.env.example`, nếu không backend dừng lúc khởi động. Sinh một khóa bằng `openssl rand -base64 48`.
- `COOKIE_SECURE`: cookie có cờ `Secure` theo mặc định (prod), dev tắt sẵn. Chạy bản demo qua `http://` trên một máy khác `localhost` (ví dụ mạng LAN) thì đặt `COOKIE_SECURE=false` trong `.env`, nếu không trình duyệt bỏ cookie và bạn không đăng nhập được.
- Mọi request `POST`, `PUT`, `PATCH`, `DELETE` tới `/api/**` cần header `X-Requested-With: XMLHttpRequest` (chống CSRF). Hàm `api` ở frontend tự gắn. Trong Swagger, bấm **Authorize**, nhập `XMLHttpRequest` vào `csrfHeader` một lần trước khi thử. Gọi bằng curl hay Postman thì tự thêm header này.

## Quản lý tài khoản

Đăng nhập bằng `0900000001` (Admin) rồi mở **Tài khoản** ở menu (`/tai-khoan`). Admin tạo, tìm, sửa, khóa, mở lại tài khoản của mọi vai trò và đặt lại mật khẩu; `0900000002` (Ban quản lý) chỉ thấy và quản lý tài khoản cư dân. Cách hoạt động nằm ở [spec 0008](docs/specs/0008-quan-ly-tai-khoan/index.md).

- Tạo tài khoản hoặc đặt lại mật khẩu thì hệ thống sinh một **mật khẩu tạm** và chỉ hiện nó một lần. Người dùng đăng nhập bằng mật khẩu tạm sẽ được đưa thẳng tới `/doi-mat-khau`; mọi API khác trả 403 `AUTH_PASSWORD_CHANGE_REQUIRED` cho tới khi đổi xong.
- Khóa, ngừng hoạt động hay đặt lại mật khẩu thì người dùng bị đăng xuất khỏi mọi thiết bị khi phiên làm mới (access token đang cầm còn dùng được tối đa 15 phút).
- Không xóa được tài khoản; người đã nghỉ hoặc chuyển đi thì chuyển sang `Ngừng hoạt động`. Hệ thống luôn giữ ít nhất một Admin đang hoạt động, và không ai tự khóa hay tự đặt lại mật khẩu của chính mình ở màn này.

## Đồng bộ kiểu API

1. `cd backend` rồi `mvnw.cmd verify` (cần Docker đang chạy): test `OpenApiExportTest` ghi `docs/api/openapi.json`
2. `cd frontend` rồi `pnpm gen:api`: sinh `src/lib/api/schema.d.ts`

Commit cả hai file kèm thay đổi API.

## Thêm một endpoint mới

Quyền theo spec 0006. Bạn có thể làm theo ba bước sau mỗi khi thêm API:

1. **Khai quyền trên method controller**, đúng một trong ba annotation của `auth/phanquyen`:
   `@ChoPhep({BAN_QUAN_LY, KE_TOAN})` khi cần vai trò (sai vai trò trả 403 `FORBIDDEN` trước khi đọc tham số),
   `@DaDangNhap` cho mọi người đã đăng nhập, `@CongKhai` cho đường không cần đăng nhập (thêm cặp method và
   đường dẫn vào `PublicPaths.CONG_KHAI`). Cột RBAC của file đặc tả đổi sang enum theo bảng *Ánh xạ cột RBAC*
   của spec 0006. Quên khai thì `PhanQuyenCoverageTest` báo đỏ. Không dùng `@PreAuthorize`.
2. **Lọc dữ liệu theo phạm vi** bằng `PhamViTruyCapService.cuaNguoiDangGoi()`: truyền `maToaNha` hoặc `maCanHo`
   xuống service, hoặc gọi `yeuCauToaNha(ma)`, `yeuCauCanHo(ma)`. Dữ liệu ngoài phạm vi trả 404 giống dữ liệu
   không tồn tại. API danh sách đọc `page`, `size`, `sort` bằng `TrangYeuCau.tu(...)`.
3. **Có trang ở giao diện** thì thêm hoặc bật một dòng trong `frontend/src/lib/phan-quyen/muc-chuc-nang.ts`
   (`sanSang: true` kèm `icon`, `moTa`): menu, trang Tổng quan và chặn trang tự theo dòng đó.

## Chạy bản demo

`docker compose -f docker-compose.prod.yml up --build`, mở http://localhost:3000. Cần `.env` ở gốc có `POSTGRES_PASSWORD`, `JWT_SECRET`, `MAIL_HOST`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `APP_PUBLIC_URL` và `APP_BIEN_NHAN_KHOA` (xem `.env.example`); thiếu một biến thì compose báo lỗi và không chạy. Thanh toán dùng cổng giả lập. Tài khoản mẫu có email `@chungcu.test` nên thư gửi qua Gmail không tới; muốn xem email thì dùng bản dev với Mailpit. Cổng 3000 là của Caddy (reverse proxy), cửa vào duy nhất: Caddy chuyển `/api` tới backend và các đường khác tới frontend, đồng thời ghi IP thật cho backend (spec 0030).

Đăng nhập sai 20 lần từ cùng một IP thì IP đó bị chặn đăng nhập 15 phút. Ở Docker Desktop mọi người dùng chung một IP, nên 20 lần sai chặn cả bản demo. Quản trị viên gỡ chặn ở trang `/chan-ip` (spec 0032). Nếu chính Quản trị viên cũng bị chặn đăng nhập thì gỡ bằng: `docker compose -f docker-compose.prod.yml exec db psql -U chungcu -d chungcu -c "DELETE FROM dang_nhap_sai_ip"` (đổi `-U`, `-d` nếu `.env` đặt `POSTGRES_USER`, `POSTGRES_DB` khác).

Gửi 10 yêu cầu quên mật khẩu từ cùng một IP thì IP đó bị chặn yêu cầu đặt lại mật khẩu 60 phút, và ở Docker Desktop điều này chặn cả bản demo. Quản trị viên gỡ chặn ở trang `/chan-ip` (spec 0032); lệnh dự phòng khi không vào được trang: `docker compose -f docker-compose.prod.yml exec db psql -U chungcu -d chungcu -c "DELETE FROM yeu_cau_dat_lai_ip"` (đổi `-U`, `-d` nếu `.env` đặt `POSTGRES_USER`, `POSTGRES_DB` khác).

Khi một IP chạm 75% ngưỡng (15 lần đăng nhập sai hoặc 8 yêu cầu quên mật khẩu), mọi Quản trị viên đang hoạt động có email nhận một thư cảnh báo kèm link tới tab "Đang đếm" của `/chan-ip`, để kịp xóa bộ đếm trước khi bị chặn (spec 0035). Mỗi IP chỉ báo một lần mỗi đợt đếm, cả hệ thống tối đa 10 cảnh báo mỗi giờ. Ở dev, thư nằm trong Mailpit.

Mỗi Quản trị viên tự bật hoặc tắt thư của mình ở trang `/ho-so`, khối "Cảnh báo IP" (spec 0036): thư "sắp bị chặn" ở trên (mặc định bật) và thư "đã bị chặn", gửi khi một IP thật sự bị chặn (mặc định tắt, trần riêng 10 thư mỗi giờ).

Khi một trong hai trần 10 thư mỗi giờ đã đầy, cảnh báo bị bỏ không còn chỉ nằm trong log: hệ thống ghi vào hàng chờ trong database, và cứ 15 phút một job gom hàng chờ thành một thư tóm tắt "đang bị dò từ nhiều IP" (số IP, tổng số lần bị bỏ, tối đa 5 IP tiêu biểu, link tới `/chan-ip`), gửi theo công tắc của từng Quản trị viên (nay có thêm công tắc riêng "Thư tóm tắt khi cảnh báo vượt trần" trên trang Hồ sơ, tắt đi vẫn nhận cảnh báo từng IP; spec 0040), nhiều nhất một thư mỗi 60 phút cho cả hệ thống (spec 0037). Lịch của job đặt ở `app.security.ip-alert-summary-cron` (mặc định `0 */15 * * * *`, đặt `-` để tắt).

Khi bị dò rải từ nhiều IP, cảnh báo không phải đợi thư tóm tắt (spec 0041): thư riêng của IP đầu tiên vẫn gửi ngay và mở một "đợt gộp" 5 phút cho mức đó; các IP chạm mức trong đợt được gộp vào một thư nhiều IP (tối đa 20 dòng, kèm link tới `/chan-ip`) gửi khi đợt kết thúc, và đợt có IP thì nối tiếp ngay. Trần 10 mỗi giờ của mỗi mức nay tính theo số thư, nên 10 chỗ báo được rất nhiều IP; tổng vẫn 10 + 10 + 1 thư mỗi giờ. Công tắc `app.security.ip-alert-batch-enabled` (mặc định `true` ở `application.yml`, đặt `false` rồi khởi động lại để quay về cách gửi cũ) và lịch job đóng đợt `app.security.ip-alert-batch-cron` (mặc định `0 * * * * *`, đặt `-` để tắt; khi job tắt, đợt quá hạn nên IP mới tự đi thư riêng).

## Kiểm tra code

- Frontend: `pnpm lint`, `pnpm format:check`, `pnpm typecheck` (sửa nhanh: `pnpm lint:fix`, `pnpm format`)
- Backend: `mvnw.cmd verify` đã gồm kiểm tra định dạng; sửa nhanh bằng `mvnw.cmd spring-javaformat:apply`
- Trước mỗi commit, Lefthook tự chạy các kiểm tra trên. Hook được cài khi bạn chạy `pnpm install` trong `frontend/`.
- CI (`.github/workflows/ci.yml`) chạy lại tất cả khi push lên `main` và khi mở PR, kể cả kiểm tra `openapi.json` và `schema.d.ts` có bị quên cập nhật không.
