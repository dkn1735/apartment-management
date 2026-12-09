"use client";

import { useIsFetching, useQueryClient } from "@tanstack/react-query";
import { RefreshCw } from "lucide-react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useCallback, useId } from "react";
import { ChonLoc, OTimKiem } from "@/components/data/bo-loc";
import { useCapNhatUrl } from "@/components/data/use-cap-nhat-url";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { docCheDo, docLoaiChanIp, LOAI_CHAN_IP, NHAN_LOAI_CHAN_IP, type CheDo } from "@/lib/chan-ip";
import { DangChanTab } from "./dang-chan-tab";
import { DangDemTab } from "./dang-dem-tab";

/** Gốc khóa query của mỗi tab, cho nút "Tải lại". */
const GOC_QUERY: Record<CheDo, string> = { "dang-chan": "chan-ip", "dang-dem": "dem-ip" };

/**
 * Trang IP bị chặn: tab "Đang chặn" (spec 0032) và "Đang đếm" (spec 0033). Tab, bộ lọc loại, ô tìm, trang và sắp xếp
 * nằm trên URL; bộ lọc dùng chung cho cả hai tab.
 */
export function ChanIpView() {
  const searchParams = useSearchParams();
  const cheDo = docCheDo(searchParams.get("che-do"));
  const loai = docLoaiChanIp(searchParams.get("loai"));
  const q = searchParams.get("q") ?? "";
  const capNhatUrl = useCapNhatUrl(searchParams);
  const idKhungTim = useId();
  const queryClient = useQueryClient();
  const queryKey = [GOC_QUERY[cheDo]];
  const dangTai = useIsFetching({ queryKey }) > 0;
  const router = useRouter();
  const pathname = usePathname();

  // Toast gọi hàm này sau khi người dùng có thể đã đổi bộ lọc, nên đọc URL lúc bấm (spec 0034, AC-10)
  const moTabDangChan = useCallback(
    (khoaIp: string) => {
      // Bấm toast khi đã sang trang khác thì không mang tham số của trang đó theo
      const params = new URLSearchParams(window.location.pathname === pathname ? window.location.search : "");
      ["che-do", "page", "sort"].forEach((ten) => params.delete(ten));
      params.set("q", khoaIp);
      router.push(`${pathname}?${params}`, { scroll: false });
    },
    [router, pathname],
  );

  function loc(thamSo: Record<string, string | undefined>) {
    capNhatUrl({ ...thamSo, page: undefined }, { themLichSu: true });
  }

  // Hai tab có trường sắp xếp khác nhau nên đổi tab bỏ cả sort (spec 0033, AC-8)
  function doiTab(giaTri: string) {
    loc({ "che-do": giaTri === "dang-dem" ? giaTri : undefined, sort: undefined });
  }

  const dangLoc = !!loai || q !== "";

  return (
    <>
      <PageHeader
        title="IP bị chặn"
        description="Xem các địa chỉ IP đang bị chặn hoặc sắp bị chặn đăng nhập, quên mật khẩu, gỡ chặn hoặc xóa bộ đếm cho mạng chung tin cậy."
        actions={
          <Button
            type="button"
            variant="outline"
            loading={dangTai}
            onClick={() => void queryClient.refetchQueries({ queryKey, type: "active" })}
          >
            <RefreshCw aria-hidden="true" />
            Tải lại
          </Button>
        }
      />
      <div className="flex flex-col gap-4">
        <div
          role="search"
          aria-label="Lọc IP bị chặn"
          className="grid gap-4 rounded-md border bg-card p-4 sm:grid-cols-2 lg:grid-cols-3"
        >
          <div id={idKhungTim}>
            <OTimKiem
              nhan="Tìm theo IP"
              goiY="Dán IP, kể cả IPv6 đầy đủ, hoặc một đoạn của IP"
              giaTri={q}
              onTim={(giaTri) => loc({ q: giaTri.trim() || undefined })}
            />
          </div>
          <ChonLoc
            nhan="Loại chặn"
            giaTri={loai}
            tatCa="Tất cả"
            luaChon={LOAI_CHAN_IP.map((l) => ({ value: l, label: NHAN_LOAI_CHAN_IP[l] }))}
            onChon={(v) => loc({ loai: v })}
          />
          {dangLoc && (
            <div className="flex items-end">
              <Button type="button" variant="outline" onClick={() => loc({ q: undefined, loai: undefined })}>
                Xóa bộ lọc
              </Button>
            </div>
          )}
        </div>
        {/* Kích hoạt thủ công: mũi tên chỉ chuyển focus, để không đẩy thêm lịch sử mỗi lần nhấn */}
        <Tabs value={cheDo} onValueChange={doiTab} activationMode="manual">
          <TabsList aria-label="Chế độ xem">
            <TabsTrigger value="dang-chan">Đang chặn</TabsTrigger>
            <TabsTrigger value="dang-dem">Đang đếm</TabsTrigger>
          </TabsList>
          <TabsContent value="dang-chan">
            <DangChanTab idKhungTim={idKhungTim} />
          </TabsContent>
          <TabsContent value="dang-dem">
            <DangDemTab idKhungTim={idKhungTim} moTabDangChan={moTabDangChan} />
          </TabsContent>
        </Tabs>
      </div>
    </>
  );
}
