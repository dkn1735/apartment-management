-- Đồng hồ và bản ghi chỉ số mẫu (spec 0017, AC-16). Chạy sau R__seed_01 đến 03: dùng căn hộ,
-- khu vực dùng chung của tòa A, BQL 0900000002 và kỹ thuật viên 0900000003.
-- Chạy lại an toàn: mỗi đồng hồ mẫu có so_seri cố định và duy nhất trong seed.

-- Đồng hồ (kể cả đồng hồ đã ngừng)
INSERT INTO dong_ho_tieu_thu (ma_can_ho, ma_khu_vuc, loai_dong_ho, vi_tri_lap_dat, so_seri, chi_so_ban_dau,
    ngay_lap_dat, trang_thai_dong_ho, chi_so_cuoi, ngay_ngung, ly_do_ngung, ma_nvbql_cap_nhat)
SELECT v.ma_can_ho, k.ma_khu_vuc, v.loai, v.vi_tri, v.so_seri, v.chi_so_ban_dau, DATE '2026-01-05',
    CASE WHEN v.ngay_ngung IS NULL THEN 'Đang hoạt động' ELSE 'Ngừng sử dụng' END,
    v.chi_so_cuoi, v.ngay_ngung, v.ly_do, b.ma_nv
FROM (VALUES
        ('A-0101', NULL, 'Điện', 'Hộp kỹ thuật tầng 1', 'SEED-DH-001', 1200.00, NULL::numeric, NULL::date, NULL),
        ('A-0101', NULL, 'Nước', 'Hộp kỹ thuật tầng 1', 'SEED-DH-002', 85.50, NULL, NULL, NULL),
        ('A-0201', NULL, 'Điện', 'Hộp kỹ thuật tầng 2', 'SEED-DH-003', 640.00, NULL, NULL, NULL),
        ('A-0201', NULL, 'Nước', 'Hộp kỹ thuật tầng 2', 'SEED-DH-004', 42.00, NULL, NULL, NULL),
        ('A-0301', NULL, 'Điện', 'Hộp kỹ thuật tầng 3', 'SEED-DH-005', 300.00, 455.50, DATE '2026-06-15',
            'Thay đồng hồ định kỳ'),
        ('A-0103', NULL, 'Nước', 'Hộp kỹ thuật tầng 1', 'SEED-DH-006', 10.00, NULL, DATE '2026-07-01',
            'Vỡ mặt kính, không đọc được số'),
        (NULL, 'Sảnh chính', 'Điện', 'Tủ điện sảnh', 'SEED-DH-007', 5000.00, NULL, NULL, NULL),
        (NULL, 'Phòng kỹ thuật điện nước', 'Nước', 'Đường ống cấp tổng', 'SEED-DH-008', 900.00, NULL, NULL, NULL))
    AS v (ma_can_ho, ten_khu_vuc, loai, vi_tri, so_seri, chi_so_ban_dau, chi_so_cuoi, ngay_ngung, ly_do)
LEFT JOIN khu_vuc_dung_chung k ON k.ma_toa_nha = 'A' AND k.ten_khu_vuc = v.ten_khu_vuc
CROSS JOIN (
    SELECT q.ma_nv FROM nhan_vien_bql q
    JOIN nguoi_dung_he_thong nq ON nq.ma_nguoi_dung = q.ma_nguoi_dung
    WHERE nq.so_dien_thoai = '0900000002') AS b
WHERE NOT EXISTS (SELECT 1 FROM dong_ho_tieu_thu d WHERE d.so_seri = v.so_seri)
ON CONFLICT DO NOTHING;

-- Đồng hồ thay thế cho SEED-DH-005
INSERT INTO dong_ho_tieu_thu (ma_can_ho, loai_dong_ho, vi_tri_lap_dat, so_seri, chi_so_ban_dau, ngay_lap_dat,
    ma_dong_ho_thay_cho, ma_nvbql_cap_nhat)
SELECT cu.ma_can_ho, cu.loai_dong_ho, cu.vi_tri_lap_dat, 'SEED-DH-009', 0.00, cu.ngay_ngung, cu.ma_dong_ho,
    cu.ma_nvbql_cap_nhat
FROM dong_ho_tieu_thu cu
WHERE cu.so_seri = 'SEED-DH-005' AND cu.trang_thai_dong_ho = 'Ngừng sử dụng'
    AND NOT EXISTS (SELECT 1 FROM dong_ho_tieu_thu d WHERE d.so_seri = 'SEED-DH-009')
ON CONFLICT DO NOTHING;

-- Bản ghi tháng liền trước cho kịch bản demo (docs/demo/kich-ban-demo.md): kế toán tính được phí của kỳ đó.
-- Bản ghi của SEED-DH-003 chờ xác minh, nên căn A-0201 bị bỏ qua khi tính phí cho tới khi BQL duyệt.
-- Đứng trước bản ghi của tháng lúc seed để tháng này nối tiếp số tháng trước. Chỉ chèn khi đồng hồ chưa có
-- bản ghi nào.
INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc, chi_so_hien_tai,
    luong_tieu_thu, ghi_chu_bat_thuong, trang_thai_ghi, loai_su_co, thoi_gian_ghi)
SELECT d.ma_dong_ho, kt.ma_nv, to_char(t.thang, 'YYYY-MM'), d.chi_so_ban_dau, d.chi_so_ban_dau + v.tieu_thu,
    CASE WHEN v.loai_su_co IS NULL THEN v.tieu_thu END, v.ghi_chu,
    CASE WHEN v.loai_su_co IS NULL THEN 'Đã ghi nhận' ELSE 'Chờ xác minh ngoại lệ' END, v.loai_su_co,
    (t.thang + interval '24 days 9 hours') AT TIME ZONE 'Asia/Ho_Chi_Minh'
FROM (VALUES
        ('SEED-DH-001', 180.00::numeric, NULL, NULL),
        ('SEED-DH-002', 12.00, NULL, NULL),
        ('SEED-DH-003', 150.00, 'Niêm phong bị đứt, số vẫn đọc được', 'Đứt niêm phong'),
        ('SEED-DH-009', 130.00, NULL, NULL))
    AS v (so_seri, tieu_thu, ghi_chu, loai_su_co)
CROSS JOIN (
    SELECT date_trunc('month', now() AT TIME ZONE 'Asia/Ho_Chi_Minh') - interval '1 month' AS thang) AS t
JOIN dong_ho_tieu_thu d ON d.so_seri = v.so_seri AND d.trang_thai_dong_ho = 'Đang hoạt động'
    AND t.thang >= date_trunc('month', d.ngay_lap_dat::timestamp)
CROSS JOIN (
    SELECT k.ma_nv FROM nhan_vien_ky_thuat k
    JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE n.so_dien_thoai = '0900000003') AS kt
WHERE NOT EXISTS (SELECT 1 FROM bang_ghi_chi_so g WHERE g.ma_dong_ho = d.ma_dong_ho);

-- Bản ghi của tháng lúc seed, đủ ba trạng thái; các đồng hồ còn lại chưa ghi. Chỉ số kỳ trước là số ghi nhận
-- gần nhất, chưa có thì là chỉ số ban đầu.
INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc, chi_so_hien_tai,
    luong_tieu_thu, ghi_chu_bat_thuong, trang_thai_ghi, loai_su_co)
SELECT d.ma_dong_ho, kt.ma_nv, ky.ky, truoc.chi_so, COALESCE(v.chi_so_giam, truoc.chi_so + v.tieu_thu),
    v.tieu_thu, v.ghi_chu, v.trang_thai, v.loai_su_co
FROM (VALUES
        ('SEED-DH-001', 125.00::numeric, NULL::numeric, NULL, 'Đã ghi nhận', NULL),
        ('SEED-DH-002', NULL, 80.00, 'Chỉ số mới nhỏ hơn chỉ số kỳ trước', 'Chờ xác minh ngoại lệ', NULL),
        ('SEED-DH-003', NULL, NULL, 'Mặt đồng hồ mờ, không đọc được', 'Chưa ghi nhận/Đồng hồ lỗi',
            'Đồng hồ hỏng'))
    AS v (so_seri, tieu_thu, chi_so_giam, ghi_chu, trang_thai, loai_su_co)
JOIN dong_ho_tieu_thu d ON d.so_seri = v.so_seri AND d.trang_thai_dong_ho = 'Đang hoạt động'
CROSS JOIN (SELECT to_char(now() AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM') AS ky) AS ky
CROSS JOIN LATERAL (
    SELECT COALESCE((
        SELECT g.chi_so_hien_tai FROM bang_ghi_chi_so g
        WHERE g.ma_dong_ho = d.ma_dong_ho AND g.trang_thai_ghi = 'Đã ghi nhận' AND g.ky_ghi_chi_so < ky.ky
        ORDER BY g.ky_ghi_chi_so DESC LIMIT 1), d.chi_so_ban_dau) AS chi_so) AS truoc
CROSS JOIN (
    SELECT t.ma_nv FROM nhan_vien_ky_thuat t
    JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = t.ma_nguoi_dung
    WHERE n.so_dien_thoai = '0900000003') AS kt
WHERE NOT EXISTS (
    SELECT 1 FROM bang_ghi_chi_so g WHERE g.ma_dong_ho = d.ma_dong_ho AND g.ky_ghi_chi_so = ky.ky);

-- Lịch sử ba tháng liền trước của SEED-DH-004 (spec 0018, AC-13), để thử cảnh báo tăng vọt:
-- trung bình 9, không có bản ghi kỳ hiện tại. Chỉ chèn khi đồng hồ chưa có bản ghi nào.
INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc, chi_so_hien_tai,
    luong_tieu_thu, trang_thai_ghi)
SELECT d.ma_dong_ho, kt.ma_nv, to_char(t.thang, 'YYYY-MM'),
    d.chi_so_ban_dau + SUM(v.tieu_thu) OVER w - v.tieu_thu, d.chi_so_ban_dau + SUM(v.tieu_thu) OVER w,
    v.tieu_thu, 'Đã ghi nhận'
FROM (VALUES (3, 8.00::numeric), (2, 9.00), (1, 10.00)) AS v (lui, tieu_thu)
CROSS JOIN LATERAL (
    SELECT date_trunc('month', now() AT TIME ZONE 'Asia/Ho_Chi_Minh') - make_interval(months => v.lui) AS thang) AS t
JOIN dong_ho_tieu_thu d ON d.so_seri = 'SEED-DH-004' AND d.trang_thai_dong_ho = 'Đang hoạt động'
    AND t.thang >= date_trunc('month', d.ngay_lap_dat::timestamp)
CROSS JOIN (
    SELECT k.ma_nv FROM nhan_vien_ky_thuat k
    JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE n.so_dien_thoai = '0900000003') AS kt
WHERE NOT EXISTS (SELECT 1 FROM bang_ghi_chi_so g WHERE g.ma_dong_ho = d.ma_dong_ho)
WINDOW w AS (ORDER BY t.thang);

-- Bản ghi chờ của tháng liền trước (spec 0019, AC-13): mặt số đã quay vòng, để thử duyệt
-- "Quay vòng số". Chỉ chèn khi đồng hồ chưa có bản ghi nào.
INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc, chi_so_hien_tai,
    ghi_chu_bat_thuong, trang_thai_ghi)
SELECT d.ma_dong_ho, kt.ma_nv, to_char(t.thang, 'YYYY-MM'), d.chi_so_ban_dau, 40.00, 'Mặt số đã quay về 0',
    'Chờ xác minh ngoại lệ'
FROM (SELECT date_trunc('month', now() AT TIME ZONE 'Asia/Ho_Chi_Minh') - interval '1 month' AS thang) AS t
JOIN dong_ho_tieu_thu d ON d.so_seri = 'SEED-DH-007' AND d.trang_thai_dong_ho = 'Đang hoạt động'
    AND t.thang >= date_trunc('month', d.ngay_lap_dat::timestamp)
CROSS JOIN (
    SELECT k.ma_nv FROM nhan_vien_ky_thuat k
    JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE n.so_dien_thoai = '0900000003') AS kt
WHERE NOT EXISTS (SELECT 1 FROM bang_ghi_chi_so g WHERE g.ma_dong_ho = d.ma_dong_ho);

-- Báo đứt niêm phong của tháng lúc seed (spec 0019, AC-13)
INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc, chi_so_hien_tai,
    ghi_chu_bat_thuong, trang_thai_ghi, loai_su_co)
SELECT d.ma_dong_ho, kt.ma_nv, ky.ky, d.chi_so_ban_dau, 960.00, 'Niêm phong bị cắt, số vẫn đọc được',
    'Chờ xác minh ngoại lệ', 'Đứt niêm phong'
FROM dong_ho_tieu_thu d
CROSS JOIN (SELECT to_char(now() AT TIME ZONE 'Asia/Ho_Chi_Minh', 'YYYY-MM') AS ky) AS ky
CROSS JOIN (
    SELECT k.ma_nv FROM nhan_vien_ky_thuat k
    JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE n.so_dien_thoai = '0900000003') AS kt
WHERE d.so_seri = 'SEED-DH-008' AND d.trang_thai_dong_ho = 'Đang hoạt động'
    AND NOT EXISTS (
        SELECT 1 FROM bang_ghi_chi_so g WHERE g.ma_dong_ho = d.ma_dong_ho AND g.ky_ghi_chi_so = ky.ky);
