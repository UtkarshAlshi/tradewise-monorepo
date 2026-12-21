import { cn } from "@/lib/utils/cn";

type Props = {
  title: string;
  value: string;
  hint?: string;
  className?: string;
  valueClassName?: string;
};

export function StatCard({ title, value, hint, className, valueClassName }: Props) {
  return (
    <div className={cn("panel p-5", className)}>
      <p className="text-sm text-muted">{title}</p>
      <p className={cn("mt-3 truncate text-3xl font-semibold text-slate-100", valueClassName)}>{value}</p>
      {hint ? <p className="mt-2 text-xs text-muted">{hint}</p> : null}
    </div>
  );
}
