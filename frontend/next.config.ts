import type { NextConfig } from "next";

// rewrites được đóng cứng vào bản build lúc `next build`; đổi BACKEND_URL lúc chạy không có tác dụng.
const backendUrl = process.env.BACKEND_URL ?? "http://127.0.0.1:8080";

const nextConfig: NextConfig = {
  // Image demo chạy bằng `node server.js` từ bản standalone
  output: "standalone",
  experimental: {
    // `proxy.ts` đệm body, mặc định chỉ 10MB rồi cắt phần còn lại, làm hỏng multipart. Đặt bằng trần
    // 21MB của backend để tệp quá lớn nhận đúng 413 có vỏ bọc (spec 0021, AC-11).
    proxyClientMaxBodySize: "21mb",
  },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
  // Link đặt lại mật khẩu mang token trong fragment; trang này không gửi Referer đi đâu cả (spec 0010, AC-15)
  async headers() {
    return [{ source: "/dat-lai-mat-khau", headers: [{ key: "Referrer-Policy", value: "no-referrer" }] }];
  },
  // Trình duyệt chỉ gọi /api/... trên tên miền của Next.js; Next.js chuyển tiếp sang Spring Boot.
  // Vì vậy không đặt Route Handler nào dưới src/app/api (rewrite sẽ nuốt mất).
  async rewrites() {
    return [
      {
        source: "/api/:path*",
        destination: `${backendUrl}/api/:path*`,
      },
    ];
  },
};

export default nextConfig;
