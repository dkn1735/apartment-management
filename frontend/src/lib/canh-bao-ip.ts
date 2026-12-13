import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, client } from "@/lib/api/api";
import type { components } from "@/lib/api/schema";

/** Tùy chọn nhận cảnh báo IP của chính Quản trị viên đang đăng nhập (spec 0036). */
export type TuyChonCanhBaoIp = components["schemas"]["TuyChonCanhBaoIpResponse"];
export type DoiTuyChonCanhBaoIp = components["schemas"]["DoiTuyChonCanhBaoIpRequest"];

export const TUY_CHON_CANH_BAO_IP_QUERY_KEY = ["tuy-chon-canh-bao-ip"] as const;

/** Số người nhận đổi bởi người khác, nên luôn coi dữ liệu là cũ (AC-12). */
export function useTuyChonCanhBaoIp() {
  return useQuery({
    queryKey: TUY_CHON_CANH_BAO_IP_QUERY_KEY,
    queryFn: () => api<TuyChonCanhBaoIp>(client.GET("/api/v1/auth/profile/ip-alerts")),
    staleTime: 0,
  });
}

export function useDoiTuyChonCanhBaoIp() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (body: DoiTuyChonCanhBaoIp) =>
      api<TuyChonCanhBaoIp>(client.PUT("/api/v1/auth/profile/ip-alerts", { body })),
    // Một lần tải lại đang bay không được ghi đè kết quả vừa lưu
    onMutate: () => queryClient.cancelQueries({ queryKey: TUY_CHON_CANH_BAO_IP_QUERY_KEY }),
    onSuccess: (data) => queryClient.setQueryData(TUY_CHON_CANH_BAO_IP_QUERY_KEY, data),
  });
}
