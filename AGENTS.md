# Hệ thống Quản lý Chung cư

## Stack

- **Language / Runtime**: Java 25 (backend), TypeScript `strict` trên Node.js 24 (frontend)
- **Framework**: Spring Boot 4.1 (modular monolith, package gốc `vn.edu.hust.chungcu`), Next.js 16 App Router + React 19
- **Key dependencies**: Spring Data JPA, Flyway, Spring Security (tự ký JWT), springdoc 3.x; TanStack Query, openapi-fetch, Tailwind CSS v4 + shadcn/ui; PostgreSQL 18 trong Docker
- **Package manager**: Maven Wrapper (`mvnw.cmd`) cho backend, pnpm 12.17.0 cho frontend

Chi tiết (hợp đồng API, mã lỗi, phân trang, ngày giờ, quy ước DB) ở [spec 0001](docs/specs/0001-stack-kien-truc/index.md); spec thắng khi mâu thuẫn.

## Build approach

**Tracer Bullet**: mỗi lát cắt chạy thật xuyên suốt DB, API và giao diện; lát sau làm dày thêm một đoạn của đường đã chạy.

## Commands

```bash
docker compose up -d                          # PostgreSQL dev cổng 5433, Mailpit (SMTP 1025, xem thư ở http://localhost:8025)
cd backend && mvnw.cmd spring-boot:run        # backend :8080, Swagger ở /swagger-ui.html (dev)
cd backend && mvnw.cmd verify                 # build + test (cần Docker), ghi docs/api/openapi.json
cd frontend && pnpm install && pnpm dev       # frontend :3000, gọi /api qua rewrites
cd frontend && pnpm gen:api && pnpm typecheck && pnpm build   # sinh kiểu API rồi kiểm tra
cd frontend && pnpm lint && pnpm format:check   # sửa nhanh: pnpm lint:fix, pnpm format
cd backend && mvnw.cmd spring-javaformat:apply  # tự format Java khi validate báo lỗi
docker compose -f docker-compose.prod.yml up --build   # bản demo cả ba phần
```

## Specs

`docs/specs/NNNN-title.md` hoặc `docs/specs/NNNN-title/index.md`; scope ở `docs/scope/scope.md`.

## Rules

- SOLID OOP: mỗi lớp một trách nhiệm (dưới khoảng 200 dòng), inject qua constructor, không service locator, ưu tiên composition hơn kế thừa quá một tầng, interface nhỏ và chỉ tạo khi có hơn một cách cài hoặc cần thay trong test.
- Mỗi phân hệ là một package ngang hàng (`auth`, `canho`, ...), bên trong chia controller, service, repository, dto, entity. Phân hệ khác chỉ gọi qua service công khai, không đọc repository của nhau. Controller trả DTO hoặc record, không trả entity; service giữ transaction.
- Lỗi: service ném `ApiException` (hoặc lớp con) với `errorCode` cố định viết hoa, mã riêng có tiền tố phân hệ (`AUTH_...`). Mọi lỗi đi qua `GlobalExceptionHandler`; không bắt lỗi rồi tự dựng response. Frontend gọi API chỉ qua hàm `api` và xử lý `ApiError` theo `errorCode`, không theo `message`. Thành công bọc bằng `ApiResponse.ok/created`. Lấy giờ qua bean `Clock`, không gọi `Instant.now()` trong nghiệp vụ.
- Vi phạm ràng buộc của PostgreSQL (UNIQUE, khóa ngoại) đổi thành `ApiException` bằng helper dùng chung `common.error.LoiCoSoDuLieu` (đọc tên ràng buộc và SQLSTATE), không tự viết lại trong từng phân hệ.
- Đặt tên: khái niệm nghiệp vụ dùng tiếng Việt không dấu (`CanHoService`, `maCanHo`, bảng `can_ho`), khái niệm kỹ thuật dùng tiếng Anh (`Controller`, `Repository`, `Dto`). Component React PascalCase, hook `useXxx`. Chữ viết tắt trong tên field Java viết như một từ (`maNvbql`, `soCccd`, không phải `maNVBQL`) để naming strategy ánh xạ đúng sang cột `ma_nvbql`, `so_cccd`; sai thì Hibernate `validate` báo lỗi lúc khởi động. Thông báo cho người dùng viết tiếng Việt có dấu, lưu UTF-8 NFC.
- Phân quyền: mỗi handler controller mang đúng một annotation ở mức method, `@ChoPhep(VaiTro...)`, `@DaDangNhap` hoặc `@CongKhai` (package `auth.phanquyen`), không dùng `@PreAuthorize`; `PhanQuyenCoverageTest` báo đỏ khi thiếu. Giới hạn theo dữ liệu đi qua `PhamViTruyCapService`. Trang mới của giao diện khai trong ma trận `frontend/src/lib/phan-quyen/muc-chuc-nang.ts` để có menu và được chặn trang ([spec 0006](docs/specs/0006-phan-quyen-bo-cuc-app/index.md)).
- Database: đổi schema bằng một file Flyway `V<n>` mới trong `backend/src/main/resources/db/migration`, không sửa file `V<n>` đã chạy. Quy ước (mã tự sinh tiền tố cộng 8 chữ số, collation `vi-VN-x-icu`, CHECK định dạng, mọi khóa ngoại có index) ở [spec 0002](docs/specs/0002-mo-hinh-du-lieu/index.md). Dữ liệu mẫu ở `db/seed`, chỉ nạp khi bật profile `seed`; test mặc định chạy trên database trống, test cần seed dùng `SeedTestcontainersConfiguration`.
- Email: gửi qua `common.email.EmailSender`, sau commit (`@TransactionalEventListener(AFTER_COMMIT)`) và trên bean `emailExecutor` có giới hạn, không gửi trong transaction hay trên executor mặc định. Profile `prod` cần `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `APP_PUBLIC_URL` (thiếu thì không khởi động); link gửi đi chỉ dựng từ `app.public-url` ([spec 0010](docs/specs/0010-quen-mat-khau-email/index.md)).
- Giao diện đạt WCAG AA: dùng được hoàn toàn bằng bàn phím, focus nhìn thấy được, mọi ô nhập có nhãn, lỗi gắn với ô nhập, đủ tương phản.
- Test: unit test cho service (inject fake qua constructor), integration test với PostgreSQL thật qua Testcontainers cho API và repository (không dùng H2). Frontend: Vitest + Testing Library.
- Commit theo Conventional Commits, phạm vi là phân hệ: `feat(auth): ...`, `fix(common): ...`, `chore(tooling): ...`. Mỗi tính năng (feat) gom thành một commit khi xong, không chia nhỏ theo milestone hay từng bước, để lịch sử dễ theo dõi.
- Agent luôn phản hồi người dùng bằng tiếng Việt có dấu (giữ nguyên tên kỹ thuật, code, lệnh bằng tiếng Anh).

## Tooling

Đã cài. Cấu hình ở `frontend/eslint.config.mjs`, `frontend/.prettierrc.json`, `lefthook.yml`, `.github/workflows/ci.yml` và plugin trong `backend/pom.xml`.
- Backend: Spring Java Format (`spring-javaformat-maven-plugin`, thụt lề tab), `validate` chặn build, `apply` để tự format.
- Frontend: ESLint flat config (`eslint-config-next`, `jsx-a11y`) + Prettier (`eslint-config-prettier`); script `lint`, `format`, `format:check`.
- Pre-commit: Lefthook ở gốc repo, chạy ESLint, Prettier, `tsc` cho frontend và Spring Java Format validate cho backend. Không chạy test.
- Lefthook là devDependency của `frontend`; hook được cài khi chạy `pnpm install` trong `frontend/` (script `prepare`). CI tắt hook bằng `LEFTHOOK=0`.
- `pnpm typecheck` chạy `next typegen` trước `tsc`, vì kiểu route như `LayoutProps` do Next.js sinh ra và không có trên checkout mới.
- Giữ ESLint 9 cho tới khi `eslint-plugin-react`, `eslint-plugin-import` và `eslint-plugin-jsx-a11y` hỗ trợ ESLint 10.
- CI: GitHub Actions khi push và PR: `mvnw verify`, lint, typecheck, build frontend, sinh lại `openapi.json` rồi `git diff --exit-code`.

## Git

- integration: on
- branch prefix: feat/
- commit: per-feature

## Agent skills

Chỉ còn bộ skill quy trình `jsmastery-pro/skills` trong `.claude/skills/` (`architect`, `audit`, `check`, `debug`, `develop`, `document`, `scope`, `sync`, `test`). Các skill triển khai cũ (`java-springboot`, `next-dev-loop`, `tanstack-table`, `ui-styling`, `design-system`, ...) đã gỡ vì không dùng; spec cũ còn nhắc tới chúng là ghi chép lịch sử. Lỗi vẫn theo vỏ bọc của spec 0001, không theo `ProblemDetail`.

Declined: thêm skill cho ESLint, Prettier, Lefthook, Spring Java Format, GitHub Actions · MCP servers: next-devtools (connected, cần `pnpm dev` đang chạy)

Declined: `claude-dev-suite@spring-mail`, `testland/qa@mailpit-testing` · MCP server Mailpit

## Context files

- [frontend/AGENTS.md](frontend/AGENTS.md) (do `next dev` tự ghi: đọc tài liệu Next.js 16 trong `node_modules/next/dist/docs/` trước khi viết code)
- [backend/src/main/java/vn/edu/hust/chungcu/bieuphi/AGENTS.md](backend/src/main/java/vn/edu/hust/chungcu/bieuphi/AGENTS.md): biểu phí dịch vụ, phiên bản giá và quy tắc áp dụng
- [backend/src/main/java/vn/edu/hust/chungcu/thongbaophi/AGENTS.md](backend/src/main/java/vn/edu/hust/chungcu/thongbaophi/AGENTS.md): tính, tra cứu và xem chi tiết thông báo phí
- [frontend/src/app/(app)/bieu-phi/AGENTS.md](<frontend/src/app/(app)/bieu-phi/AGENTS.md>): giao diện danh mục, ban hành và hủy biểu phí
- [frontend/src/app/(app)/thong-bao-phi/AGENTS.md](<frontend/src/app/(app)/thong-bao-phi/AGENTS.md>): giao diện tính phí, tra cứu và phí của cư dân
- [backend/src/main/java/vn/edu/hust/chungcu/chiso/AGENTS.md](backend/src/main/java/vn/edu/hust/chungcu/chiso/AGENTS.md): phân hệ chỉ số (thứ tự khóa, công thức lượng ba bản, mốc kỳ trước, tổng hợp dùng chung cho UC04)
- [backend/src/main/java/vn/edu/hust/chungcu/common/tep/AGENTS.md](backend/src/main/java/vn/edu/hust/chungcu/common/tep/AGENTS.md): kho tệp dùng chung cho nội dung đính kèm
- [frontend/src/app/(app)/chi-so/AGENTS.md](<frontend/src/app/(app)/chi-so/AGENTS.md>): màn hình chỉ số, ghi chi số, xác minh và tổng hợp
- [backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/AGENTS.md](backend/src/main/java/vn/edu/hust/chungcu/thanhtoan/AGENTS.md): thu tiền mặt, đối soát, gạch nợ và tra cứu phiếu
- [frontend/src/app/(app)/doi-soat/AGENTS.md](<frontend/src/app/(app)/doi-soat/AGENTS.md>): giao diện thu tiền mặt, đối soát, xác nhận và hủy giao dịch
- [frontend/src/app/(app)/chan-ip/AGENTS.md](<frontend/src/app/(app)/chan-ip/AGENTS.md>): giao diện Quản trị viên xem và gỡ sớm IP bị chặn, xem và xóa bộ đếm IP đang đếm
- [backend/src/main/java/vn/edu/hust/chungcu/auth/AGENTS.md](backend/src/main/java/vn/edu/hust/chungcu/auth/AGENTS.md): phân hệ xác thực, phân quyền, khóa tạm, giới hạn và cảnh báo IP
- [backend/src/main/java/vn/edu/hust/chungcu/hotro/AGENTS.md](backend/src/main/java/vn/edu/hust/chungcu/hotro/AGENTS.md): phân hệ hỗ trợ cư dân (UC06 Service Desk) và tệp đính kèm phiếu
- [frontend/src/app/(app)/ho-so/AGENTS.md](<frontend/src/app/(app)/ho-so/AGENTS.md>): trang hồ sơ, đổi mật khẩu và công tắc cảnh báo IP của Quản trị viên

_Drafted by /audit from the repo, worth a quick human pass. Edit freely: once a line stops matching this draft, later runs treat it as curated and will flag rather than overwrite it._
