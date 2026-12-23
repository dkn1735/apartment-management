import { act, renderHook } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { khoaCot, useCotAn } from "./use-cot-an";

// Mỗi test một khóa riêng, vì bản dự phòng trong bộ nhớ sống theo module
let so = 0;
let khoa = "";

beforeEach(() => {
  window.localStorage.clear();
  khoa = `chungcu:cot-an:thu:ND${so++}`;
});

afterEach(() => {
  vi.restoreAllMocks();
});

const dung = () => renderHook(() => useCotAn(khoa)).result;
const nem = () => {
  throw new Error("bị chặn");
};
const tuTabKhac = (key: string | null) => act(() => void window.dispatchEvent(new StorageEvent("storage", { key })));

describe("useCotAn (spec 0046)", () => {
  it("khóa tách theo bảng và người dùng; chưa biết người dùng thì không có khóa (AC-8)", () => {
    expect(khoaCot("tai-khoan", "ND00000020")).toBe("chungcu:cot-an:tai-khoan:ND00000020");
    expect(khoaCot("tai-khoan", undefined)).toBeUndefined();
  });

  it("ẩn rồi hiện; danh sách rỗng thì xóa hẳn mục (AC-7)", () => {
    const r = dung();
    act(() => r.current.datAn("email", true));
    expect(window.localStorage.getItem(khoa)).toBe('["email"]');
    act(() => r.current.datAn("email", false));
    expect(window.localStorage.getItem(khoa)).toBeNull();
    expect(r.current.cotAn).toEqual([]);
  });

  it.each(["{hong", '"email"', '{"a":1}'])("dữ liệu hỏng %s coi như chưa chọn (AC-10)", (tho) => {
    window.localStorage.setItem(khoa, tho);
    expect(dung().current.cotAn).toEqual([]);
  });

  it("giữ mã lạ, bỏ phần tử không phải chuỗi (AC-10)", () => {
    window.localStorage.setItem(khoa, '["la",1]');
    const r = dung();
    act(() => r.current.datAn("email", true));
    expect(r.current.cotAn).toEqual(["la", "email"]);
  });

  it("theo tab khác và không đè thay đổi của tab đó (AC-9)", () => {
    const r = dung();
    window.localStorage.setItem(khoa, '["email"]');
    tuTabKhac(khoa);
    expect(r.current.cotAn).toEqual(["email"]);
    window.localStorage.setItem(khoa, '["email","vaiTro"]');
    act(() => r.current.datAn("toaNha", true));
    expect(r.current.cotAn).toEqual(["email", "vaiTro", "toaNha"]);
    window.localStorage.clear();
    tuTabKhac(null);
    expect(r.current.cotAn).toEqual([]);
  });

  it("ghi hỏng thì giữ trong bộ nhớ, tới khi tab khác đổi (AC-9, AC-10)", () => {
    const ghi = vi.spyOn(Storage.prototype, "setItem").mockImplementation(nem);
    const r = dung();
    act(() => r.current.datAn("email", true));
    expect(r.current.cotAn).toEqual(["email"]);
    ghi.mockRestore();
    window.localStorage.setItem(khoa, '["vaiTro"]');
    tuTabKhac(khoa);
    expect(r.current.cotAn).toEqual(["vaiTro"]);
  });

  it("xóa hỏng thì Hiện tất cả vẫn hiện đủ (AC-6, AC-10)", () => {
    window.localStorage.setItem(khoa, '["email"]');
    vi.spyOn(Storage.prototype, "removeItem").mockImplementation(nem);
    const r = dung();
    act(() => r.current.hienTatCa());
    expect(r.current.cotAn).toEqual([]);
  });

  it("đọc bị chặn thì vẫn ẩn được và không ghi đè (AC-10)", () => {
    vi.spyOn(Storage.prototype, "getItem").mockImplementation(nem);
    const ghi = vi.spyOn(Storage.prototype, "setItem");
    const r = dung();
    act(() => r.current.datAn("email", true));
    act(() => r.current.datAn("toaNha", true));
    expect(r.current.cotAn).toEqual(["email", "toaNha"]);
    expect(ghi).not.toHaveBeenCalled();
  });

  it("không có khóa thì không đọc, không ghi (AC-14)", () => {
    const doc = vi.spyOn(Storage.prototype, "getItem");
    const ghi = vi.spyOn(Storage.prototype, "setItem");
    const r = renderHook(() => useCotAn(undefined)).result;
    act(() => r.current.datAn("email", true));
    expect(r.current.cotAn).toEqual([]);
    expect(doc).not.toHaveBeenCalled();
    expect(ghi).not.toHaveBeenCalled();
  });
});
