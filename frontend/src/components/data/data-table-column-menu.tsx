"use client";

import { Columns3 } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuCheckboxItem,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";

export type CotChon = { id: string; nhan: string; hien: boolean };

type Props = {
  cot: CotChon[];
  onDoi(id: string, hien: boolean): void;
  onHienTatCa(): void;
};

/** Nút "Cột" và danh sách ô đánh dấu để ẩn, hiện cột (spec 0046). */
export function DataTableColumnMenu({ cot, onDoi, onHienTatCa }: Props) {
  const soAn = cot.filter((c) => !c.hien).length;
  return (
    <div className="flex justify-end">
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <Button type="button" variant="outline" size="sm">
            <Columns3 aria-hidden="true" />
            {soAn > 0 ? `Cột (ẩn ${soAn})` : "Cột"}
          </Button>
        </DropdownMenuTrigger>
        {/* Mặc định rộng bằng nút, nên đặt rộng theo nội dung */}
        <DropdownMenuContent align="end" className="w-auto min-w-48">
          {cot.map((c) => (
            <DropdownMenuCheckboxItem
              key={c.id}
              checked={c.hien}
              onCheckedChange={(hien) => onDoi(c.id, hien === true)}
              // Giữ danh sách mở để chọn nhiều cột
              onSelect={(event) => event.preventDefault()}
            >
              {c.nhan}
            </DropdownMenuCheckboxItem>
          ))}
          <DropdownMenuSeparator />
          <DropdownMenuItem
            disabled={soAn === 0}
            onSelect={(event) => {
              event.preventDefault();
              onHienTatCa();
            }}
          >
            Hiện tất cả cột
          </DropdownMenuItem>
        </DropdownMenuContent>
      </DropdownMenu>
    </div>
  );
}
