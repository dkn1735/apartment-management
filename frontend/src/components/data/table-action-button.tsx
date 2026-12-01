"use client";

import * as React from "react";
import { cn } from "cn";
import type { LucideIcon } from "lucide-react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { Tooltip, TooltipContent, TooltipTrigger } from "@/components/ui/tooltip";

export type TableActionTone = "neutral" | "primary" | "success" | "danger";

const TONE_CLASSES: Record<TableActionTone, string> = {
  neutral: "text-foreground hover:bg-accent hover:text-accent-foreground",
  primary: "text-primary hover:bg-primary-soft hover:text-primary",
  success: "text-success hover:bg-success-soft hover:text-success",
  danger: "text-destructive hover:bg-destructive-soft hover:text-destructive",
};

type CommonProps = {
  icon: LucideIcon;
  tooltip: string;
  ariaLabel?: string;
  tone?: TableActionTone;
};

type ButtonModeProps = CommonProps &
  Omit<React.ComponentProps<"button">, "children" | "aria-label"> & {
    href?: undefined;
  };

type LinkModeProps = CommonProps &
  Omit<React.ComponentProps<typeof Link>, "children" | "aria-label" | "href"> & {
    href: string;
  };

export type TableActionButtonProps = ButtonModeProps | LinkModeProps;

/** Nút icon chuẩn cho cột Thao tác trong bảng, kèm Tooltip và màu ngữ nghĩa. */
export function TableActionButton(props: TableActionButtonProps) {
  const { icon: Icon, tooltip, ariaLabel, tone = "neutral", className, ...rest } = props;
  const label = ariaLabel ?? tooltip;
  const toneClass = TONE_CLASSES[tone];

  if (typeof props.href === "string") {
    const { href, ...linkProps } = rest as Omit<LinkModeProps, keyof CommonProps>;
    return (
      <Tooltip>
        <TooltipTrigger asChild>
          <Button asChild variant="ghost" size="icon-sm" className={cn(toneClass, className)}>
            <Link href={href} aria-label={label} {...linkProps}>
              <Icon aria-hidden="true" />
            </Link>
          </Button>
        </TooltipTrigger>
        <TooltipContent>{tooltip}</TooltipContent>
      </Tooltip>
    );
  }

  const { type = "button", ...buttonProps } = rest as Omit<ButtonModeProps, keyof CommonProps>;

  return (
    <Tooltip>
      <TooltipTrigger asChild>
        <Button
          type={type}
          variant="ghost"
          size="icon-sm"
          aria-label={label}
          className={cn(toneClass, className)}
          {...buttonProps}
        >
          <Icon aria-hidden="true" />
        </Button>
      </TooltipTrigger>
      <TooltipContent>{tooltip}</TooltipContent>
    </Tooltip>
  );
}
