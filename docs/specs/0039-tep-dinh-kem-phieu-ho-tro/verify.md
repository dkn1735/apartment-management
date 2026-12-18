# Verify: Tệp ảnh, video đính kèm phiếu · spec 0039 · updated 2026-12-18
_Steps derived from spec 0039 acceptance criteria. `/check verify` runs these; `/test` locks the durable ones._

## UI / manual
- [x] Đăng nhập cư dân, vào `/yeu-cau-ho-tro/moi`, chọn một ảnh JPEG và một video MP4 → hai dòng có tên, dung lượng, thanh phần trăm chạy rồi "Đã tải lên"; nút Gửi mở lại        → AC-13, AC-14
- [x] Chọn 7 tệp một lần → chỉ 5 dòng, thấy "Mỗi phiếu đính tối đa 5 tệp."        → AC-13
- [x] Chọn một tệp `.avi` và một video 21MB → bị từ chối ngay với đúng câu, không có request tải        → AC-13
- [x] Trong lúc tải, nút Gửi khóa và đọc "Đang tải tệp, vui lòng chờ."; ngắt mạng giữa chừng → dòng lỗi, nút khóa với "Có tệp tải lỗi…", "Thử lại" gửi lại được        → AC-14
- [x] Gửi phiếu có hai tệp → chuyển tới chi tiết, mục "Tệp đính kèm" hiện ảnh (alt "Ảnh minh chứng 1 của phiếu TK…") và ô "Video 2 (… MB)" chưa tự tải        → AC-8, AC-10, AC-15
- [x] Bấm "Xem ảnh lớn" → hộp thoại giữ focus, Esc đóng và focus về nút mở        → AC-15, AC-17
- [x] Bấm "Phát video" → "Đang tải video...", rồi trình phát có focus và phát được; video HEVC trên Chrome máy tính (nếu có) → "Trình duyệt không phát được video này." và nút "Tải về" đặt tên `tep-TEP….mov`        → AC-15
- [x] Mở chi tiết phiếu bằng BQL của tòa và kỹ thuật của tòa → thấy và phát được; BQL tòa khác và cư dân căn khác → 404 ở trang chi tiết        → AC-11
- [x] Tải tệp, đợi hơn 24 giờ (hoặc chạy job dọn) rồi gửi phiếu → 422, tệp bị bỏ khỏi danh sách, nội dung các ô khác còn nguyên, câu "Tệp đính kèm đã hết hạn…" (không phải câu về ảnh)        → AC-8, AC-14, AC-16
- [x] Để hết phiên rồi chọn tệp (làm mới thất bại) → chuyển sang đăng nhập với `ly-do=het-phien`        → AC-12
- [x] Chỉ dùng bàn phím: chọn tệp, hủy, thử lại, bỏ, xem ảnh lớn, phát video, tải về; focus nhìn thấy; trình đọc màn hình đọc được % tiến trình và lỗi của từng dòng        → AC-17
- [x] `/dev/ui` mục "Ảnh, video đính kèm phiếu" hiện đủ ba mẫu (tải được, chậm, lỗi rồi thử lại)        → AC-13
- [x] **Qua proxy** (`pnpm build && pnpm start`, gọi `http://localhost:3000/api/...`): video 19MB tải nguyên vẹn, SHA-256 trong DB khớp tệp gốc, cả khi DevTools giả lập mạng chậm; tệp 21MB nhận 413 có vỏ bọc; tài khoản đã có 10 tệp chưa gắn gửi 15MB nhận 429 có vỏ bọc; thanh phần trăm chạy thật        → AC-18
- [ ] **Điện thoại thật**: iPhone gửi được video quay bằng camera mặc định (ghi lại gửi MOV hay MP4), Android gửi được MP4, video phát được ở trang chi tiết trên trình duyệt điện thoại (cần `COOKIE_SECURE=false` khi mở qua http trong LAN)        → AC-18

## Commands
- [x] `cd backend && mvnw.cmd verify` → xanh, `docs/api/openapi.json` có `upload-attachment`, `attachments/{maTep}` và `maTepDinhKem: string[]`        → AC-1 đến AC-11
- [x] `cd backend && mvnw.cmd test -Dtest=TepPhieuHoTroIntegrationTest,TepPhieuHoTroCongThatIntegrationTest` → xanh (gắn, 422 theo chỉ số, song song, 429 trước khi đọc body với body 15MB và 25MB, 413)        → AC-4 đến AC-9
- [x] `cd frontend && pnpm gen:api && git diff --exit-code src/lib/api/schema.d.ts` → không đổi        → AC-12
- [x] `cd frontend && pnpm typecheck && pnpm lint && pnpm format:check && pnpm build` → xanh        → AC-12 đến AC-17
- [x] `cd frontend && pnpm vitest run` → xanh        → AC-12 đến AC-17
- [x] Giá trị mẫu: MOV brand `qt  ` ghi `video/quicktime`; MP4 brand `isom` ghi `video/mp4`; HEIC đổi đuôi `.mp4` bị `TEP_LOAI_KHONG_HO_TRO`; MP4 gửi vào `POST /meter-readings/photos` vẫn bị từ chối        → AC-2, AC-3
- [x] Mỗi dòng Value sourcing: đổi tòa, vai trò và mã tệp rồi kiểm `Content-Type`, `Content-Length`, tên `tep-<maTep>.<đuôi>`, thứ tự `tepDinhKem` (tăng dần `ma_tep`) và `maTepDinhKem[i]` đúng vị trí trong mảng gửi        → AC-8, AC-10, AC-11

## Acceptance-criteria coverage
- AC-1 … V37, `SchemaMigrationTest` · AC-2, AC-3 … `NhanDienTepTest`, test tích hợp loại tệp · AC-4 … `TepServiceTest` · AC-5, AC-6 … tích hợp và cổng thật · AC-6a … `gioiHanMuoiTepChuaGanVaBoTep` · AC-7 … `kiemDauVaoMaTepDinhKem`, `NhapLieuPhieuHoTroTest` · AC-8, AC-9 … `ganSaiTraBaDuLieuVaRollback`, `haiRequestChungMaChiMotThanhCong`, `TepDinhKemPhieuServiceTest` · AC-10, AC-11 … `taiGuiVaXemAnhCungVideo`, `xemTepNgoaiPhamViTra404` · AC-12 … `phieu-ho-tro.test.ts` · AC-13 … `chon-tep-dinh-kem.test.tsx` · AC-14 … `gui-phieu-view.test.tsx` · AC-15 … `tep-dinh-kem-phieu.test.tsx` · AC-16 … `error-messages`, `gui-phieu-view.test.tsx` · AC-17 … axe trong các test trên · AC-18 … chỉ kiểm tay ở trên (proxy, điện thoại thật)
