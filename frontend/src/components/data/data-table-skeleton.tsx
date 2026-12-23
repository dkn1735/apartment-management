import { Skeleton } from "@/components/ui/skeleton";
import { TableCell, TableRow } from "@/components/ui/table";

const SKELETON_ROWS = 5;

/** Khung chờ lần tải đầu của DataTable. */
export function SkeletonRows({ columnCount }: { columnCount: number }) {
  return Array.from({ length: SKELETON_ROWS }, (_, index) => (
    <TableRow key={index}>
      {Array.from({ length: columnCount }, (_, cell) => (
        <TableCell key={cell}>
          {index === 0 && cell === 0 && <span className="sr-only">Đang tải</span>}
          <Skeleton className="h-4 w-3/4" />
        </TableCell>
      ))}
    </TableRow>
  ));
}
