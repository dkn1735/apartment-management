import { keepPreviousData, QueryClient, QueryClientProvider, useQuery } from "@tanstack/react-query";
import { act, render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/lib/api/api";
import type { PageResponse } from "@/lib/api/page";
import { expectNoA11yViolations } from "@/test/axe";
import { DataTable } from "./data-table";
import { dataTableColumns, type DataTableColumn } from "./data-table-columns";
import type { PageSize, TableSort } from "./table-params";

type Row = { ma: string; ten: string; moTa: string };
type Params = { page: number; size: number; sort?: TableSort };

const col = dataTableColumns<Row>();
const columns = col.columns([
  col.accessor("ma", { header: "Mã", meta: { sortField: "ma" } }),
  col.accessor("ten", { header: "Tên" }),
  col.accessor("moTa", {
    header: "Mô tả",
    meta: {
      description: true,
      sortOptions: [
        { field: "batDau", label: "Bắt đầu" },
        { field: "ketThuc", label: "Kết thúc" },
      ],
    },
  }),
]);

function pageOf(params: Params, total: number): PageResponse<Row> {
  const start = (params.page - 1) * params.size;
  const count = Math.max(0, Math.min(params.size, total - start));
  return {
    items: Array.from({ length: count }, (_, i) => ({
      ma: `M${start + i + 1}`,
      ten: `Tên ${start + i + 1}`,
      moTa: "Dài",
    })),
    page: params.page,
    size: params.size,
    totalItems: total,
    totalPages: Math.ceil(total / params.size),
  };
}

function Harness({
  fetcher,
  khoaChonCot,
  cot = columns,
  moRong,
}: {
  fetcher: (params: Params) => Promise<PageResponse<Row>>;
  khoaChonCot?: string;
  cot?: DataTableColumn<Row>[];
  moRong?: string;
}) {
  const [page, setPage] = useState(1);
  const [size, setSize] = useState<PageSize>(10);
  const [sort, setSort] = useState<TableSort>();
  const query = useQuery<PageResponse<Row>, ApiError>({
    queryKey: ["t", page, size, sort],
    queryFn: () => fetcher({ page, size, sort }),
    placeholderData: keepPreviousData,
  });
  return (
    <DataTable
      caption="Danh sách thử"
      columns={cot}
      renderExpandedRow={(row) => (row.ma === moRong ? { id: "mo-rong", content: <p>Mở rộng</p> } : null)}
      khoaChonCot={khoaChonCot}
      query={query}
      page={page}
      size={size}
      sort={sort}
      onPageChange={setPage}
      onSizeChange={(next) => setSize(next as PageSize)}
      onSortChange={setSort}
    />
  );
}

function setup(
  fetcher: (params: Params) => Promise<PageResponse<Row>>,
  khoaChonCot?: string,
  them: { cot?: DataTableColumn<Row>[]; moRong?: string } = {},
) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  const user = userEvent.setup();
  const view = render(
    <QueryClientProvider client={client}>
      <Harness fetcher={fetcher} khoaChonCot={khoaChonCot} {...them} />
    </QueryClientProvider>,
  );
  return { user, client, ...view };
}

/** Lời gọi giả có thể giữ lại để quan sát trạng thái đang tải. */
function controllableFetcher(total = 35) {
  let release: () => void = () => {};
  let hold = false;
  const fetcher = vi.fn(async (params: Params) => {
    if (hold) await new Promise<void>((resolve) => (release = resolve));
    return pageOf(params, total);
  });
  return { fetcher, holdNext: () => (hold = true), release: () => ((hold = false), release()) };
}

describe("DataTable (AC-9, AC-10)", () => {
  it("tải đầu thấy skeleton, rồi có dữ liệu, caption và vùng cuộn có nhãn; không vi phạm axe", async () => {
    const { fetcher } = controllableFetcher();
    const { container } = setup(fetcher);
    expect(screen.getByRole("table")).toHaveAttribute("aria-busy", "true");
    expect(screen.getByText("Đang tải")).toBeInTheDocument();
    expect(await screen.findByText("M1")).toBeInTheDocument();
    expect(screen.getByRole("table", { name: "Danh sách thử" })).not.toHaveAttribute("aria-busy");
    const vungCuon = screen.getByRole("region", { name: "Danh sách thử" });
    expect(vungCuon).toHaveAttribute("tabindex", "0");
    // Khung cuộn phải là khối chứa của phần tử `absolute` (như `sr-only`), nếu không cả trang tràn ngang ở 360 px
    expect(vungCuon).toHaveClass("relative", "overflow-x-auto");
    expect(screen.getByText("35 kết quả")).toBeInTheDocument();
    expect(screen.getByText("Trang 1 / 4")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /Trang trước/ })).toHaveAttribute("aria-disabled", "true");
    await expectNoA11yViolations(container);
  });

  it("dòng rê chuột dùng nền --muted để link màu --primary trong ô vẫn đạt 4,5:1", async () => {
    // --primary trên --accent chỉ 4,40:1; cặp --primary trên --muted được kiểm trong contrast.test.ts
    setup(controllableFetcher().fetcher);
    const dong = (await screen.findByText("M1")).closest("tr");
    expect(dong).toHaveClass("hover:bg-muted");
    expect(dong).not.toHaveClass("hover:bg-accent");
  });

  it("chuyển trang giữ dòng cũ với aria-busy rồi hiện trang mới", async () => {
    const control = controllableFetcher();
    const { user } = setup(control.fetcher);
    await screen.findByText("M1");
    control.holdNext();
    await user.click(screen.getByRole("button", { name: /Trang sau/ }));
    expect(screen.getByText("M1")).toBeInTheDocument();
    await waitFor(() => expect(screen.getByRole("table")).toHaveAttribute("aria-busy", "true"));
    control.release();
    expect(await screen.findByText("M11")).toBeInTheDocument();
    expect(screen.getByText("Trang 2 / 4")).toBeInTheDocument();
  });

  it("đổi số dòng thì về trang 1", async () => {
    const { fetcher } = controllableFetcher();
    const { user } = setup(fetcher);
    await screen.findByText("M1");
    await user.click(screen.getByRole("button", { name: /Trang sau/ }));
    await screen.findByText("M11");
    await user.click(screen.getByRole("combobox", { name: "Số dòng mỗi trang" }));
    await user.click(await screen.findByRole("option", { name: "20" }));
    await screen.findByText("Trang 1 / 2");
    expect(fetcher).toHaveBeenLastCalledWith({ page: 1, size: 20, sort: undefined });
  });

  it("bấm tiêu đề ba lần đi qua tăng, giảm, bỏ; cột không có sortField không bấm được", async () => {
    const { fetcher } = controllableFetcher();
    const { user } = setup(fetcher);
    await screen.findByText("M1");
    const header = () => screen.getByRole("columnheader", { name: /Mã/ });
    expect(within(screen.getByRole("columnheader", { name: "Tên" })).queryByRole("button")).toBeNull();
    await user.click(within(header()).getByRole("button"));
    await waitFor(() => expect(header()).toHaveAttribute("aria-sort", "ascending"));
    expect(fetcher).toHaveBeenLastCalledWith({ page: 1, size: 10, sort: { field: "ma", dir: "asc" } });
    await user.click(within(header()).getByRole("button"));
    await waitFor(() => expect(header()).toHaveAttribute("aria-sort", "descending"));
    await user.click(within(header()).getByRole("button"));
    await waitFor(() => expect(header()).not.toHaveAttribute("aria-sort"));

    const multiHeader = () => screen.getByRole("columnheader", { name: /Mô tả/ });
    await user.click(within(multiHeader()).getByRole("button", { name: "Bắt đầu" }));
    await waitFor(() => expect(multiHeader()).toHaveAttribute("aria-sort", "ascending"));
    expect(fetcher).toHaveBeenLastCalledWith({ page: 1, size: 10, sort: { field: "batDau", dir: "asc" } });
    await user.click(within(multiHeader()).getByRole("button", { name: "Kết thúc" }));
    await waitFor(() => expect(multiHeader()).toHaveAttribute("aria-sort", "ascending"));
    expect(fetcher).toHaveBeenLastCalledWith({ page: 1, size: 10, sort: { field: "ketThuc", dir: "asc" } });
  });

  it("rỗng thì hiện EmptyState và ẩn thanh phân trang", async () => {
    setup(async (params) => pageOf(params, 0));
    expect(await screen.findByText("Chưa có dữ liệu")).toBeInTheDocument();
    expect(screen.queryByRole("navigation", { name: "Phân trang" })).not.toBeInTheDocument();
  });

  it("lỗi khi chưa có dữ liệu thì thay bảng bằng ErrorState có Thử lại", async () => {
    const fetcher = vi.fn(() =>
      Promise.reject(new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "raw" })),
    );
    const { user } = setup(fetcher);
    expect(await screen.findByRole("heading", { name: "Không tải được dữ liệu" })).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Thử lại" }));
    await waitFor(() => expect(fetcher).toHaveBeenCalledTimes(2));
  });

  it("lỗi khi đã có dữ liệu thì giữ bảng, hiện Thử lại và bấm thì gọi lại", async () => {
    let fail = false;
    const fetcher = vi.fn(async (params: Params) => {
      if (fail) throw new ApiError({ status: 409, errorCode: "CONFLICT", message: "raw" });
      return pageOf(params, 35);
    });
    const { user, client } = setup(fetcher);
    await screen.findByText("M1");
    // Tải lại cùng trang (ví dụ khi quay lại tab) và thất bại: dữ liệu cũ vẫn còn
    fail = true;
    await act(() => client.refetchQueries());
    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Dữ liệu bị trùng");
    expect(screen.getByText("M1")).toBeInTheDocument();
    fail = false;
    await user.click(within(alert).getByRole("button", { name: "Thử lại" }));
    await waitFor(() => expect(screen.queryByRole("alert")).not.toBeInTheDocument());
    expect(fetcher).toHaveBeenCalledTimes(3);
  });

  it("trang vượt quá tổng số trang thì về trang cuối", async () => {
    let total = 35;
    const { user } = setup(async (params) => pageOf(params, total));
    await screen.findByText("M1");
    await user.click(screen.getByRole("button", { name: /Trang sau/ }));
    await user.click(await screen.findByRole("button", { name: /Trang sau/ }));
    await user.click(await screen.findByRole("button", { name: /Trang sau/ }));
    await screen.findByText("Trang 4 / 4");
    total = 25;
    await user.click(screen.getByRole("button", { name: /Trang trước/ }));
    await user.click(screen.getByRole("button", { name: /Trang sau/ }));
    expect(await screen.findByText("Trang 3 / 3")).toBeInTheDocument();
  });

  it("hỗ trợ mở rộng và thu gọn dòng với aria-expanded, aria-controls và đạt axe", async () => {
    function ExpandHarness() {
      const [mo, setMo] = useState<string | null>(null);
      const expandCols = col.columns([
        col.accessor("ma", { header: "Mã" }),
        col.display({
          id: "chiTiet",
          header: "Chi tiết",
          cell: (info) => {
            const ma = info.row.original.ma;
            const dangMo = mo === ma;
            return (
              <button
                type="button"
                aria-expanded={dangMo}
                aria-controls={`chi-tiet-${ma}`}
                onClick={() => setMo(dangMo ? null : ma)}
              >
                {dangMo ? "Thu gọn" : "Xem"}
              </button>
            );
          },
        }),
      ]);
      const query = useQuery<PageResponse<Row>, ApiError>({
        queryKey: ["t-expand"],
        queryFn: () => Promise.resolve(pageOf({ page: 1, size: 10 }, 2)),
      });
      return (
        <DataTable
          caption="Bảng có dòng mở rộng"
          columns={expandCols}
          query={query}
          page={1}
          size={10}
          onPageChange={() => {}}
          onSizeChange={() => {}}
          onSortChange={() => {}}
          renderExpandedRow={(row) =>
            mo === row.ma ? { id: `chi-tiet-${row.ma}`, content: <p>Chi tiết của {row.ma}</p> } : null
          }
        />
      );
    }

    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const user = userEvent.setup();
    const { container } = render(
      <QueryClientProvider client={client}>
        <ExpandHarness />
      </QueryClientProvider>,
    );

    const buttons = await screen.findAllByRole("button", { name: "Xem" });
    expect(buttons[0]).toHaveAttribute("aria-expanded", "false");
    expect(buttons[0]).toHaveAttribute("aria-controls", "chi-tiet-M1");

    await user.click(buttons[0]);
    const nutDangMo = screen.getByRole("button", { name: "Thu gọn" });
    expect(nutDangMo).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByText("Chi tiết của M1")).toBeInTheDocument();
    await expectNoA11yViolations(container);

    await user.click(nutDangMo);
    expect(screen.queryByText("Chi tiết của M1")).not.toBeInTheDocument();
  });
});

describe("DataTable ẩn cột (spec 0046)", () => {
  beforeEach(() => window.localStorage.clear());

  const nut = () => screen.getByRole("button", { name: /^Cột/ });

  it("không có khoaChonCot thì không có nút, không đụng localStorage (AC-14)", async () => {
    const doc = vi.spyOn(Storage.prototype, "getItem");
    setup(controllableFetcher().fetcher);
    await screen.findByText("M1");
    expect(screen.queryByRole("button", { name: /^Cột/ })).not.toBeInTheDocument();
    expect(screen.getAllByRole("columnheader")).toHaveLength(3);
    expect(doc).not.toHaveBeenCalled();
    doc.mockRestore();
  });

  it("khung chờ và dòng rỗng khớp số cột đang hiện (AC-4)", async () => {
    window.localStorage.setItem("k", '["ten"]');
    const control = controllableFetcher(0);
    control.holdNext();
    setup(control.fetcher, "k");
    const dong = screen.getByText("Đang tải").closest("tr")!;
    expect(within(dong).getAllByRole("cell")).toHaveLength(2);
    await waitFor(() => expect(control.fetcher).toHaveBeenCalled());
    control.release();
    await waitFor(() => expect(screen.queryByText("Đang tải")).not.toBeInTheDocument());
    expect(screen.getAllByRole("cell")[0]).toHaveAttribute("colspan", "2");
  });

  it("danh sách giữ mở, bàn phím dùng được, Hiện tất cả giữ focus (AC-4, AC-5, AC-6, AC-13)", async () => {
    const { user } = setup(controllableFetcher().fetcher, "k");
    await screen.findByText("M1");
    nut().focus();
    await user.keyboard("{Enter}");
    const muc = (ten: string) => screen.getByRole("menuitemcheckbox", { name: ten });
    const tatCa = () => screen.getByRole("menuitem", { name: "Hiện tất cả cột" });
    expect(tatCa()).toHaveAttribute("aria-disabled", "true");
    await waitFor(() => expect(muc("Mã")).toHaveFocus());
    await user.keyboard(" ");
    expect(muc("Mã")).toHaveAttribute("aria-checked", "false");
    await user.keyboard("{ArrowDown}{Enter}");
    expect(muc("Tên")).toHaveAttribute("aria-checked", "false");
    expect(screen.getByRole("button", { name: "Cột (ẩn 2)", hidden: true })).toBeInTheDocument();
    expect(screen.getAllByRole("columnheader", { hidden: true })).toHaveLength(1);
    expect(within(screen.getAllByText("Dài", { selector: "div" })[0]!.closest("tbody")!).queryByText("M1")).toBeNull();
    await expectNoA11yViolations(screen.getByRole("menu"));
    await user.keyboard("{End}{Enter}");
    expect(screen.getAllByRole("columnheader", { hidden: true })).toHaveLength(3);
    expect(window.localStorage.getItem("k")).toBeNull();
    expect(tatCa()).toHaveFocus();
    await user.keyboard("{ArrowDown}");
    expect(muc("Mã")).toHaveFocus();
    await user.keyboard("{End}");
    tatCa().focus();
    await user.keyboard("{ArrowUp}");
    expect(muc("Mô tả")).toHaveFocus();
    await user.keyboard("{Escape}");
    await waitFor(() => expect(nut()).toHaveFocus());
  });
});

describe("DataTable ẩn cột, trường hợp biên (spec 0046)", () => {
  beforeEach(() => window.localStorage.clear());

  const nut = () => screen.queryByRole("button", { name: /^Cột/ });
  const tieuDe = () => screen.getAllByRole("columnheader").map((th) => th.textContent);
  const tuTabKhac = () => act(() => void window.dispatchEvent(new StorageEvent("storage", { key: "k" })));

  it("cột mới tự hiện, cột đã ẩn vẫn ẩn (AC-11)", async () => {
    window.localStorage.setItem("k", '["ten"]');
    const cot = col.columns([...columns, col.display({ id: "moi", header: "Cột mới", cell: () => "x" })]);
    setup(controllableFetcher().fetcher, "k", { cot });
    await screen.findByText("M1");
    expect(tieuDe()).toContain("Cột mới");
    expect(tieuDe()).not.toContain("Tên");
  });

  it("cột cố định và cột có header không phải chuỗi luôn hiện, không nằm trong danh sách (AC-2)", async () => {
    window.localStorage.setItem("k", '["coDinh","nut"]');
    const cot = col.columns([
      col.accessor("ma", { header: "Mã" }),
      col.display({ id: "coDinh", header: "Cố định", enableHiding: false, cell: () => "x" }),
      col.display({ id: "nut", header: () => <span>Thao tác</span>, cell: () => "y" }),
    ]);
    const { user } = setup(controllableFetcher().fetcher, "k", { cot });
    await screen.findByText("M1");
    expect(tieuDe()).toEqual(["Mã", "Cố định", "Thao tác"]);
    await user.click(screen.getByRole("button", { name: "Cột" }));
    expect(screen.getAllByRole("menuitemcheckbox").map((m) => m.textContent)).toEqual(["Mã"]);
  });

  it("dòng mở rộng, thanh đang tải và từng dòng khớp số cột đang hiện khi chuyển trang (AC-4, AC-7)", async () => {
    window.localStorage.setItem("k", '["ten"]');
    const control = controllableFetcher();
    const { user, container } = setup(control.fetcher, "k", { moRong: "M1" });
    await screen.findByText("M1");
    expect(screen.getByText("Mở rộng").closest("td")).toHaveAttribute("colspan", "2");
    control.holdNext();
    await user.click(screen.getByRole("button", { name: /Trang sau/ }));
    await waitFor(() => expect(screen.getByRole("table")).toHaveAttribute("aria-busy", "true"));
    expect(container.querySelector("thead tr[aria-hidden] td")).toHaveAttribute("colspan", "2");
    control.release();
    const dong = (await screen.findByText("M11")).closest("tr")!;
    expect(within(dong).getAllByRole("cell")).toHaveLength(2);
    expect(tieuDe()).toHaveLength(2);
  });

  it("bảng đang hiện đổi theo tab khác, không cần tải lại (AC-9)", async () => {
    const { fetcher } = controllableFetcher();
    setup(fetcher, "k");
    await screen.findByText("M1");
    window.localStorage.setItem("k", '["ten","moTa"]');
    tuTabKhac();
    expect(tieuDe()).toHaveLength(1);
    expect(screen.getByRole("button", { name: "Cột (ẩn 2)" })).toBeInTheDocument();
    expect(fetcher).toHaveBeenCalledTimes(1);
  });

  it("trình duyệt chặn lưu trữ thì vẫn ẩn được cột và không báo lỗi (AC-10)", async () => {
    const nem = () => {
      throw new Error("bị chặn");
    };
    const doc = vi.spyOn(Storage.prototype, "getItem").mockImplementation(nem);
    const ghi = vi.spyOn(Storage.prototype, "setItem").mockImplementation(nem);
    // Khóa riêng, vì bản dự phòng trong bộ nhớ sống theo module
    const { user } = setup(controllableFetcher().fetcher, "bi-chan");
    await screen.findByText("M1");
    await user.click(screen.getByRole("button", { name: "Cột" }));
    await user.click(screen.getByRole("menuitemcheckbox", { name: "Tên" }));
    await user.keyboard("{Escape}");
    expect(tieuDe()).toHaveLength(2);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    doc.mockRestore();
    ghi.mockRestore();
  });

  it("nút Cột vẫn còn khi lỗi mà có dữ liệu cũ, không có khi lỗi và chưa có dữ liệu", async () => {
    let hong = false;
    const fetcher = vi.fn(async (params: Params) => {
      if (hong) throw new ApiError({ status: 500, errorCode: "INTERNAL_ERROR", message: "raw" });
      return pageOf(params, 3);
    });
    const lan1 = setup(fetcher, "k");
    await screen.findByText("M1");
    hong = true;
    await act(() => lan1.client.refetchQueries());
    await screen.findByRole("alert");
    expect(nut()).toBeInTheDocument();
    lan1.unmount();

    setup(fetcher, "k");
    await screen.findByRole("heading", { name: "Không tải được dữ liệu" });
    expect(nut()).not.toBeInTheDocument();
  });

  it("nút mở được bằng phím Space (AC-13)", async () => {
    const { user } = setup(controllableFetcher().fetcher, "k");
    await screen.findByText("M1");
    nut()!.focus();
    await user.keyboard(" ");
    expect(await screen.findByRole("menu")).toBeInTheDocument();
  });
});
