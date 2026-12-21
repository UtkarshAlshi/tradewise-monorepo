import { cn } from "@/lib/utils/cn";

type Props = {
  title: string;
  value: string;
  hint?: string;
  tone?: "positive" | "negative" | "neutral";
};

export function MetricCard({ title, value, hint, tone = "neutral" }: Props) {
  return (
    <div className="panel-alt p-4">
      <p className="text-sm text-muted">{title}</p>
      <p
        className={cn(
          "mt-2 break-words text-xl font-semibold tabular-nums 2xl:text-2xl",
          tone === "positive" && "text-emerald-400",
          tone === "negative" && "text-red-400",
          tone === "neutral" && "text-slate-100",
        )}
      >
        {value}
      </p>
      {hint ? <p className="mt-1 text-xs text-muted">{hint}</p> : null}
    </div>
  );
}
