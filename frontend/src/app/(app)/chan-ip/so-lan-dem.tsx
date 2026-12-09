import { TriangleAlert } from "lucide-react";
import { cn } from "cn";
import { Badge } from "@/components/ui/badge";

type SoLanDemProps = { soLan: number; nguong: number; sapBiChan: boolean };

/**
 * Ô "Số lần" của tab Đang đếm (spec 0033, AC-9, AC-10, AC-12). Thanh mức là trang trí; trình đọc màn hình nghe câu
 * chữ riêng. Cờ `sapBiChan` do backend tính.
 */
export function SoLanDem({ soLan, nguong, sapBiChan }: SoLanDemProps) {
  const phanTram = Math.min(soLan / nguong, 1) * 100;
  return (
    <div className="flex w-32 flex-col items-start gap-1">
      <span aria-hidden="true" className="whitespace-nowrap">
        {soLan} / {nguong}
      </span>
      <span className="sr-only">
        {soLan} trên {nguong} lần{sapBiChan && ", sắp bị chặn"}
      </span>
      <span aria-hidden="true" className="block h-1.5 w-full overflow-hidden rounded-full bg-border">
        <span
          data-testid="thanh-muc"
          className={cn("block h-full rounded-full", sapBiChan ? "bg-warning" : "bg-muted-foreground")}
          style={{ width: `${phanTram}%` }}
        />
      </span>
      {sapBiChan && (
        <Badge tone="warning" aria-hidden="true">
          <TriangleAlert aria-hidden="true" />
          Sắp bị chặn
        </Badge>
      )}
    </div>
  );
}
