"use client";

import Link from "next/link";
import { useEffect } from "react";
import { useSearchParams } from "next/navigation";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { useStrategies } from "@/hooks/use-strategies";
import { useRunBacktest } from "@/hooks/use-backtest";
import { BacktestReportCard } from "@/components/backtest/backtest-report-card";
import { LoadingState } from "@/components/common/loading-state";
import { ErrorState } from "@/components/common/error-state";
import { toErrorMessage } from "@/lib/utils/errors";
import { toDateInputValue } from "@/lib/utils/format";

const schema = z
  .object({
    strategyId: z.string().min(1, "Choose a strategy"),
    symbol: z
      .string()
      .trim()
      .min(1, "Symbol is required")
      .max(20, "Symbol is too long")
      .regex(/^[A-Za-z0-9.:_-]+$/, "Use letters, digits, '.', ':', '_' or '-'")
      .transform((value) => value.toUpperCase()),
    startDate: z.string().min(1, "Start date is required"),
    endDate: z.string().min(1, "End date is required"),
    initialCash: z
      .number({ error: "Enter an amount" })
      .min(1, "Initial cash must be at least 1")
      .max(1_000_000_000, "Initial cash must be at most 1,000,000,000"),
  })
  .refine((values) => values.startDate < values.endDate, { message: "End date must be after the start date", path: ["endDate"] })
  .refine((values) => values.endDate <= toDateInputValue(new Date()), { message: "End date cannot be in the future", path: ["endDate"] });

type FormInput = z.input<typeof schema>;
type FormOutput = z.output<typeof schema>;

function defaultRange() {
  const end = new Date();
  const start = new Date();
  // Roughly the last 100 trading days, which the free AlphaVantage tier always serves.
  start.setDate(start.getDate() - 140);
  return { startDate: toDateInputValue(start), endDate: toDateInputValue(end) };
}

export function BacktestForm() {
  const searchParams = useSearchParams();
  const requestedStrategy = searchParams.get("strategyId") ?? "";
  const { data: strategies, isLoading, isError, error } = useStrategies();
  const mutation = useRunBacktest();

  const { register, handleSubmit, setValue, getValues, formState: { errors } } = useForm<FormInput, unknown, FormOutput>({
    resolver: zodResolver(schema),
    defaultValues: { strategyId: "", symbol: "IBM", initialCash: 10000, ...defaultRange() },
  });

  // Pre-select the strategy from ?strategyId=, else the first one, once the list arrives.
  useEffect(() => {
    if (!strategies || strategies.length === 0) return;
    const current = getValues("strategyId");
    if (current && strategies.some((strategy) => strategy.id === current)) return;
    const preferred = strategies.find((strategy) => strategy.id === requestedStrategy) ?? strategies[0];
    setValue("strategyId", preferred.id);
  }, [strategies, requestedStrategy, getValues, setValue]);

  if (isLoading) return <LoadingState label="Loading strategies..." />;
  if (isError) return <ErrorState message={toErrorMessage(error)} />;
  if (strategies && strategies.length === 0) {
    return (
      <div className="panel p-6 text-sm text-muted">
        You have no strategies to test yet. <Link href="/strategies/new" className="text-brand">Create a strategy</Link> first.
      </div>
    );
  }

  return (
    <div className="grid gap-6 xl:grid-cols-[380px_minmax(0,1fr)]">
      <form className="panel h-fit p-5" noValidate onSubmit={handleSubmit((values) => mutation.mutate(values))}>
        <div className="mb-6">
          <p className="text-xl font-semibold text-slate-100">Run backtest</p>
          <p className="text-sm text-muted">Test a saved strategy against historical market data.</p>
        </div>
        <div className="space-y-4">
          <div>
            <label className="field-label" htmlFor="bt-strategy">Strategy</label>
            <select id="bt-strategy" className="field-input" {...register("strategyId")}>
              {strategies?.map((strategy) => (
                <option key={strategy.id} value={strategy.id}>{strategy.name}</option>
              ))}
            </select>
            {errors.strategyId ? <p className="mt-1 text-xs text-red-300">{errors.strategyId.message}</p> : null}
          </div>
          <div>
            <label className="field-label" htmlFor="bt-symbol">Symbol</label>
            <input id="bt-symbol" className="field-input uppercase placeholder:normal-case" {...register("symbol")} />
            {errors.symbol ? <p className="mt-1 text-xs text-red-300">{errors.symbol.message}</p> : null}
            <p className="mt-1 text-xs text-muted">With the AlphaVantage demo key only IBM is available; set your own key for other symbols.</p>
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="field-label" htmlFor="bt-start">Start date</label>
              <input id="bt-start" className="field-input" type="date" {...register("startDate")} />
              {errors.startDate ? <p className="mt-1 text-xs text-red-300">{errors.startDate.message}</p> : null}
            </div>
            <div>
              <label className="field-label" htmlFor="bt-end">End date</label>
              <input id="bt-end" className="field-input" type="date" {...register("endDate")} />
              {errors.endDate ? <p className="mt-1 text-xs text-red-300">{errors.endDate.message}</p> : null}
            </div>
          </div>
          <div>
            <label className="field-label" htmlFor="bt-cash">Initial cash (USD)</label>
            <input id="bt-cash" className="field-input" type="number" step="any" min="1" {...register("initialCash", { valueAsNumber: true })} />
            {errors.initialCash ? <p className="mt-1 text-xs text-red-300">{errors.initialCash.message}</p> : null}
          </div>
          {mutation.isError ? <p className="text-sm text-red-300">{toErrorMessage(mutation.error)}</p> : null}
          <button className="primary-btn w-full" type="submit" disabled={mutation.isPending}>
            {mutation.isPending ? "Running backtest..." : "Run backtest"}
          </button>
        </div>
      </form>
      <BacktestReportCard report={mutation.data ?? null} />
    </div>
  );
}
