package vn.edu.hust.chungcu.bieuphi.dto;

/**
 * Một bậc giá cho tính năng tính phí (spec 0023, AC-10). {@code tuMuc} là ngưỡng trên của
 * bậc liền trước (0 ở bậc 1); {@code denMuc} null ở bậc cuối.
 */
public record BacGia(int thuTu, long tuMuc, Integer denMuc, long donGia) {
}
