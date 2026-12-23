-- Phân công nhân viên theo tòa và tòa B mẫu (spec 0022, AC-14). Chạy sau R__seed_01 đến 06.
-- Chạy lại an toàn: mọi INSERT có ON CONFLICT hoặc NOT EXISTS. Mật khẩu chung: ChungCu@2026.

-- Tài khoản nhân viên và cư dân của tòa B
INSERT INTO nguoi_dung_he_thong (ho_ten, so_dien_thoai, email, mat_khau_hash, trang_thai_tai_khoan)
VALUES
    ('Lương Ban Quản Lý B', '0900000011', 'bql.b@chungcu.test', '{bcrypt}$2a$10$VjcLJeAGTK7tD96AcArQyOIIwobXVsCc//Rdi/1MqhcZUi0ykFExq', 'Hoạt động'),
    ('Mai Kỹ Thuật B', '0900000012', 'kythuat.b@chungcu.test', '{bcrypt}$2a$10$VjcLJeAGTK7tD96AcArQyOIIwobXVsCc//Rdi/1MqhcZUi0ykFExq', 'Hoạt động'),
    ('Trịnh Bảo Vệ B', '0900000013', 'baove.b@chungcu.test', '{bcrypt}$2a$10$VjcLJeAGTK7tD96AcArQyOIIwobXVsCc//Rdi/1MqhcZUi0ykFExq', 'Hoạt động'),
    ('Cao Cư Dân B', '0900000014', 'cudan.b@chungcu.test', '{bcrypt}$2a$10$VjcLJeAGTK7tD96AcArQyOIIwobXVsCc//Rdi/1MqhcZUi0ykFExq', 'Hoạt động'),
    ('Hà Chưa Hồ Sơ', '0900000015', 'chuahoso@chungcu.test', '{bcrypt}$2a$10$VjcLJeAGTK7tD96AcArQyOIIwobXVsCc//Rdi/1MqhcZUi0ykFExq', 'Hoạt động'),
    ('Đinh Cư Dân Cũ', '0900000016', 'cudan.cu@chungcu.test', '{bcrypt}$2a$10$VjcLJeAGTK7tD96AcArQyOIIwobXVsCc//Rdi/1MqhcZUi0ykFExq', 'Hoạt động')
ON CONFLICT (so_dien_thoai) DO NOTHING;

INSERT INTO nhan_vien_bql (ma_nguoi_dung, chuc_vu, bo_phan)
SELECT ma_nguoi_dung, 'Trưởng ban tòa B', 'Vận hành' FROM nguoi_dung_he_thong WHERE so_dien_thoai = '0900000011'
ON CONFLICT (ma_nguoi_dung) DO NOTHING;

INSERT INTO nhan_vien_ky_thuat (ma_nguoi_dung, chuyen_mon_ky_thuat)
SELECT ma_nguoi_dung, 'Điện nước' FROM nguoi_dung_he_thong WHERE so_dien_thoai = '0900000012'
ON CONFLICT (ma_nguoi_dung) DO NOTHING;

INSERT INTO nhan_vien_bao_ve (ma_nguoi_dung, vi_tri_truc)
SELECT ma_nguoi_dung, 'Sảnh tòa B' FROM nguoi_dung_he_thong WHERE so_dien_thoai = '0900000013'
ON CONFLICT (ma_nguoi_dung) DO NOTHING;

INSERT INTO cu_dan (ma_nguoi_dung, so_cccd)
SELECT n.ma_nguoi_dung, c.cccd FROM nguoi_dung_he_thong n
JOIN (VALUES ('0900000014', '001026000014'), ('0900000015', '001026000015'),
    ('0900000016', '001026000016')) AS c (sdt, cccd) ON c.sdt = n.so_dien_thoai
ON CONFLICT (ma_nguoi_dung) DO NOTHING;

-- Không gian tòa B: 2 tầng, 2 căn hộ, 1 khu vực dùng chung
INSERT INTO toa_nha (ma_toa_nha, ten_toa_nha, so_tang, dia_chi_khu_vuc)
VALUES ('B', 'Tòa B', 2, 'Khu đô thị mẫu, Hà Nội')
ON CONFLICT (ma_toa_nha) DO NOTHING;

INSERT INTO tang (ma_tang, ma_toa_nha, so_tang)
VALUES ('B-01', 'B', 1), ('B-02', 'B', 2)
ON CONFLICT (ma_tang) DO NOTHING;

INSERT INTO can_ho (ma_can_ho, ma_tang, dien_tich, trang_thai_su_dung, bi_tam_dung_tien_ich)
VALUES
    ('B-0101', 'B-01', 68.00, 'Đang sử dụng', FALSE),
    ('B-0201', 'B-02', 68.00, 'Trống', FALSE)
ON CONFLICT (ma_can_ho) DO NOTHING;

INSERT INTO khu_vuc_dung_chung (ma_toa_nha, ten_khu_vuc, vi_tri)
SELECT v.ma_toa_nha, v.ten_khu_vuc, v.vi_tri
FROM (VALUES ('B', 'Sảnh tòa B', 'Tầng 1')) AS v (ma_toa_nha, ten_khu_vuc, vi_tri)
WHERE NOT EXISTS (
    SELECT 1 FROM khu_vuc_dung_chung k
    WHERE k.ma_toa_nha = v.ma_toa_nha AND k.ten_khu_vuc = v.ten_khu_vuc
);

-- Hồ sơ cư trú Hợp lệ của cư dân 0900000014 ở B-0101, xác minh bởi BQL tòa B
INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
    ngay_bat_dau, ngay_ket_thuc, trang_thai_ho_so, tao_luc, cap_nhat_luc)
SELECT 'B-0101', c.ma_cu_dan, b.ma_nv, 'Chủ căn hộ', 'Thường trú', DATE '2026-01-01', NULL, 'Hợp lệ',
    TIMESTAMPTZ '2026-01-01 08:00:00+07', TIMESTAMPTZ '2026-01-01 08:00:00+07'
FROM nguoi_dung_he_thong n
JOIN cu_dan c ON c.ma_nguoi_dung = n.ma_nguoi_dung
CROSS JOIN (
    SELECT q.ma_nv FROM nhan_vien_bql q
    JOIN nguoi_dung_he_thong nq ON nq.ma_nguoi_dung = q.ma_nguoi_dung
    WHERE nq.so_dien_thoai = '0900000011') AS b
WHERE n.so_dien_thoai = '0900000014'
    AND NOT EXISTS (SELECT 1 FROM ho_so_cu_tru h WHERE h.ma_can_ho = 'B-0101' AND h.ma_cu_dan = c.ma_cu_dan);

-- Cư dân cũ của tòa B (spec 0047, AC-11): hồ sơ Hết hiệu lực đã kết thúc từ lâu
INSERT INTO ho_so_cu_tru (ma_can_ho, ma_cu_dan, ma_nvbql_xac_minh, vai_tro_cu_tru, tinh_trang_cu_tru,
    ngay_bat_dau, ngay_ket_thuc, trang_thai_ho_so, tao_luc, cap_nhat_luc)
SELECT 'B-0201', c.ma_cu_dan, b.ma_nv, 'Khách thuê', 'Tạm trú', DATE '2025-01-01', DATE '2025-06-30', 'Hết hiệu lực',
    TIMESTAMPTZ '2025-01-01 08:00:00+07', TIMESTAMPTZ '2025-07-01 08:00:00+07'
FROM nguoi_dung_he_thong n
JOIN cu_dan c ON c.ma_nguoi_dung = n.ma_nguoi_dung
CROSS JOIN (
    SELECT q.ma_nv FROM nhan_vien_bql q
    JOIN nguoi_dung_he_thong nq ON nq.ma_nguoi_dung = q.ma_nguoi_dung
    WHERE nq.so_dien_thoai = '0900000011') AS b
WHERE n.so_dien_thoai = '0900000016'
    AND NOT EXISTS (SELECT 1 FROM ho_so_cu_tru h WHERE h.ma_can_ho = 'B-0201' AND h.ma_cu_dan = c.ma_cu_dan);

-- Một phương tiện đang hoạt động của cư dân tòa B
INSERT INTO phuong_tien (ma_can_ho, ma_cu_dan_so_huu, loai_phuong_tien, bien_so, nhan_hieu_mau_sac,
    trang_thai_dang_ky, ma_cu_dan_dang_ky, ma_nvbql_cap_nhat, ly_do_trang_thai, tao_luc, cap_nhat_luc)
SELECT 'B-0101', c.ma_cu_dan, 'Xe máy', '29B198765', 'Honda Lead trắng', 'Đang hoạt động', NULL, b.ma_nv, NULL,
    TIMESTAMPTZ '2026-01-05 08:00:00+07', TIMESTAMPTZ '2026-01-05 08:00:00+07'
FROM nguoi_dung_he_thong n
JOIN cu_dan c ON c.ma_nguoi_dung = n.ma_nguoi_dung
CROSS JOIN (
    SELECT q.ma_nv FROM nhan_vien_bql q
    JOIN nguoi_dung_he_thong nq ON nq.ma_nguoi_dung = q.ma_nguoi_dung
    WHERE nq.so_dien_thoai = '0900000011') AS b
WHERE n.so_dien_thoai = '0900000014'
    AND NOT EXISTS (
        SELECT 1 FROM phuong_tien p
        WHERE (p.ma_can_ho = 'B-0101' AND p.loai_phuong_tien = 'Xe máy' AND p.bien_so = '29B198765')
            OR (p.bien_so = '29B198765' AND p.trang_thai_dang_ky IN ('Đang hoạt động', 'Tạm dừng')));

-- Một đồng hồ điện đang dùng của căn B-0101
INSERT INTO dong_ho_tieu_thu (ma_can_ho, loai_dong_ho, vi_tri_lap_dat, so_seri, chi_so_ban_dau, ngay_lap_dat,
    trang_thai_dong_ho, ma_nvbql_cap_nhat)
SELECT 'B-0101', 'Điện', 'Hộp kỹ thuật tầng 1', 'SEED-DH-B01', 100.00, DATE '2026-01-05', 'Đang hoạt động', b.ma_nv
FROM (
    SELECT q.ma_nv FROM nhan_vien_bql q
    JOIN nguoi_dung_he_thong nq ON nq.ma_nguoi_dung = q.ma_nguoi_dung
    WHERE nq.so_dien_thoai = '0900000011') AS b
WHERE NOT EXISTS (SELECT 1 FROM dong_ho_tieu_thu d WHERE d.so_seri = 'SEED-DH-B01')
ON CONFLICT DO NOTHING;

-- Chỉ số điện tháng liền trước của căn B-0101, để tính phí kỳ đó đủ cả hai tòa (docs/demo/kich-ban-demo.md)
INSERT INTO bang_ghi_chi_so (ma_dong_ho, ma_nv_ky_thuat, ky_ghi_chi_so, chi_so_ky_truoc, chi_so_hien_tai,
    luong_tieu_thu, trang_thai_ghi, thoi_gian_ghi)
SELECT d.ma_dong_ho, kt.ma_nv, to_char(t.thang, 'YYYY-MM'), d.chi_so_ban_dau, d.chi_so_ban_dau + 110.00, 110.00,
    'Đã ghi nhận', (t.thang + interval '24 days 9 hours') AT TIME ZONE 'Asia/Ho_Chi_Minh'
FROM (SELECT date_trunc('month', now() AT TIME ZONE 'Asia/Ho_Chi_Minh') - interval '1 month' AS thang) AS t
JOIN dong_ho_tieu_thu d ON d.so_seri = 'SEED-DH-B01' AND d.trang_thai_dong_ho = 'Đang hoạt động'
    AND t.thang >= date_trunc('month', d.ngay_lap_dat::timestamp)
CROSS JOIN (
    SELECT k.ma_nv FROM nhan_vien_ky_thuat k
    JOIN nguoi_dung_he_thong n ON n.ma_nguoi_dung = k.ma_nguoi_dung
    WHERE n.so_dien_thoai = '0900000012') AS kt
WHERE NOT EXISTS (SELECT 1 FROM bang_ghi_chi_so g WHERE g.ma_dong_ho = d.ma_dong_ho);

-- Phân công: nhân viên cũ chỉ tòa A, nhân viên mới chỉ tòa B
INSERT INTO phan_cong_toa_nha (ma_nguoi_dung, ma_toa_nha)
SELECT n.ma_nguoi_dung, v.ma_toa_nha
FROM (VALUES
        ('0900000002', 'A'), ('0900000003', 'A'), ('0900000005', 'A'),
        ('0900000011', 'B'), ('0900000012', 'B'), ('0900000013', 'B'))
    AS v (so_dien_thoai, ma_toa_nha)
JOIN nguoi_dung_he_thong n ON n.so_dien_thoai = v.so_dien_thoai
ON CONFLICT DO NOTHING;
