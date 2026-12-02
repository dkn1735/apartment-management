import { webcrypto } from "node:crypto";
import { describe, expect, it } from "vitest";
import { taoUuid } from "./uuid";

const UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

describe("taoUuid", () => {
  it("dùng randomUUID khi trình duyệt có sẵn", () => {
    expect(taoUuid({ randomUUID: () => "uuid-goc", getRandomValues: webcrypto.getRandomValues.bind(webcrypto) })).toBe(
      "uuid-goc",
    );
  });

  it("ngoài secure context vẫn sinh UUID v4 hợp lệ và không lặp lại", () => {
    const khongCoRandomUuid = { getRandomValues: webcrypto.getRandomValues.bind(webcrypto) } as Pick<
      Crypto,
      "getRandomValues"
    >;
    const a = taoUuid(khongCoRandomUuid);
    const b = taoUuid(khongCoRandomUuid);
    expect(a).toMatch(UUID_V4);
    expect(b).toMatch(UUID_V4);
    expect(a).not.toBe(b);
  });
});
