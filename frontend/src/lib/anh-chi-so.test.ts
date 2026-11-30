// @vitest-environment node
// FormData, Blob và Request phải cùng một môi trường thì body multipart mới đúng như trên trình duyệt
import createClient from "openapi-fetch";
import { beforeEach, describe, expect, it } from "vitest";
import { layAnhChiSo, taiAnhChiSo } from "./anh-chi-so";
import { ApiError, csrfHeaderMiddleware } from "./api/api";
import { refreshMiddleware, resetRefreshState } from "./api/refresh";
import type { paths } from "./api/schema";

const REFRESH = "/api/v1/auth/refresh-token";

function json(status: number, body: unknown): Response {
  return new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });
}

const HET_PHIEN = () => json(401, { success: false, errorCode: "UNAUTHENTICATED", message: "x" });

function taoClient(traLoi: (path: string, lan: number) => Response) {
  const goi: Request[] = [];
  const client = createClient<paths>({
    baseUrl: "http://localhost",
    fetch: async (request: Request) => {
      goi.push(request.clone());
      const path = new URL(request.url).pathname;
      return traLoi(path, goi.filter((r) => new URL(r.url).pathname === path).length);
    },
  });
  client.use(csrfHeaderMiddleware, refreshMiddleware);
  return { client, goi };
}

beforeEach(() => resetRefreshState());

describe("tải ảnh (spec 0021, AC-12)", () => {
  it("gửi multipart có boundary, header CSRF, tên .jpg; 401 thì làm mới rồi gửi lại nguyên body", async () => {
    const { client, goi } = taoClient((path, lan) => {
      if (path === REFRESH) return json(200, { success: true, data: { lamMoi: true } });
      return lan === 1 ? HET_PHIEN() : json(201, { success: true, data: { maTep: "TLT00000001" } });
    });

    const ketQua = await taiAnhChiSo(new Blob(["noi-dung"], { type: "image/jpeg" }), "dong-ho.jpg", client);

    expect(ketQua.maTep).toBe("TLT00000001");
    const taiLen = goi.filter((r) => r.url.endsWith("/photos"));
    expect(taiLen).toHaveLength(2);
    for (const request of taiLen) {
      expect(request.headers.get("Content-Type")).toMatch(/^multipart\/form-data; boundary=/);
      expect(request.headers.get("X-Requested-With")).toBe("XMLHttpRequest");
      const tep = (await request.formData()).get("tep") as File;
      expect(tep.name).toBe("dong-ho.jpg");
      expect(await tep.text()).toBe("noi-dung");
    }
  });
});

describe("apiTep (spec 0021, AC-14)", () => {
  it("401 thì làm mới phiên, gửi lại và trả Blob", async () => {
    const { client, goi } = taoClient((path, lan) => {
      if (path === REFRESH) return json(200, { success: true, data: { lamMoi: true } });
      return lan === 1 ? HET_PHIEN() : new Response("anh", { headers: { "Content-Type": "image/jpeg" } });
    });

    const blob = await layAnhChiSo("BG00000001", client);

    expect(await blob.text()).toBe("anh");
    expect(goi.map((r) => new URL(r.url).pathname)).toEqual([
      "/api/v1/meter-readings/BG00000001/photo",
      REFRESH,
      "/api/v1/meter-readings/BG00000001/photo",
    ]);
  });

  it("lỗi vỏ bọc thành ApiError đúng mã", async () => {
    const { client } = taoClient(() => json(404, { success: false, errorCode: "NOT_FOUND", message: "x" }));
    const loi = await layAnhChiSo("BG00000001", client).catch((e: unknown) => e);
    expect(loi).toBeInstanceOf(ApiError);
    expect((loi as ApiError).errorCode).toBe("NOT_FOUND");
  });

  it("body lỗi không phải JSON thành BACKEND_UNAVAILABLE", async () => {
    const { client } = taoClient(() => new Response("Bad Gateway", { status: 502 }));
    await expect(layAnhChiSo("BG00000001", client)).rejects.toMatchObject({ errorCode: "BACKEND_UNAVAILABLE" });
  });
});
