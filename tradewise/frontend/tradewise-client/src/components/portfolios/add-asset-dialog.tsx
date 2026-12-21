"use client";

import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { useAddAsset } from "@/hooks/use-portfolio-assets";
import { toErrorMessage } from "@/lib/utils/errors";
import { toDateTimeInputValue } from "@/lib/utils/format";

const schema = z.object({
  symbol: z
    .string()
    .trim()
    .min(1, "Symbol is required")
    .max(20, "Symbol is too long")
    .regex(/^[A-Za-z0-9.:_-]+$/, "Use letters, digits, '.', ':', '_' or '-'")
    .transform((value) => value.toUpperCase()),
  quantity: z.number({ error: "Enter a quantity" }).positive("Quantity must be positive"),
  purchasePrice: z.number({ error: "Enter a price" }).positive("Price must be positive"),
  purchaseDate: z
    .string()
    .min(1, "Purchase date is required")
    .refine((value) => new Date(value).getTime() <= Date.now() + 60_000, "Purchase date cannot be in the future"),
});

type FormInput = z.input<typeof schema>;
type FormOutput = z.output<typeof schema>;

function defaults(): FormInput {
  return { symbol: "", quantity: 1, purchasePrice: 0, purchaseDate: toDateTimeInputValue(new Date()) };
}

export function AddAssetDialog({ portfolioId }: { portfolioId: string }) {
  const [open, setOpen] = useState(false);
  const mutation = useAddAsset(portfolioId);
  const { register, handleSubmit, reset, formState: { errors } } = useForm<FormInput, unknown, FormOutput>({
    resolver: zodResolver(schema),
    defaultValues: defaults(),
  });

  if (!open) {
    return <button className="primary-btn" type="button" onClick={() => { reset(defaults()); setOpen(true); }}>Add asset</button>;
  }

  return (
    <div className="panel w-full p-5">
      <div className="mb-4 flex items-center justify-between">
        <div>
          <p className="text-lg font-semibold text-slate-100">Add asset</p>
          <p className="text-sm text-muted">Record a purchase in this portfolio.</p>
        </div>
        <button className="secondary-btn" type="button" onClick={() => { mutation.reset(); setOpen(false); }}>Close</button>
      </div>
      <form
        noValidate
        onSubmit={handleSubmit((values) =>
          mutation.mutate(values, {
            onSuccess: () => {
              reset(defaults());
              setOpen(false);
            },
          }),
        )}
        className="grid gap-4 md:grid-cols-2 xl:grid-cols-4"
      >
        <div>
          <label className="field-label" htmlFor="asset-symbol">Symbol</label>
          <input id="asset-symbol" className="field-input uppercase placeholder:normal-case" placeholder="e.g. IBM" {...register("symbol")} />
          {errors.symbol ? <p className="mt-1 text-xs text-red-300">{errors.symbol.message}</p> : null}
        </div>
        <div>
          <label className="field-label" htmlFor="asset-quantity">Quantity</label>
          <input id="asset-quantity" className="field-input" type="number" step="any" min="0" {...register("quantity", { valueAsNumber: true })} />
          {errors.quantity ? <p className="mt-1 text-xs text-red-300">{errors.quantity.message}</p> : null}
        </div>
        <div>
          <label className="field-label" htmlFor="asset-price">Purchase price (USD)</label>
          <input id="asset-price" className="field-input" type="number" step="any" min="0" {...register("purchasePrice", { valueAsNumber: true })} />
          {errors.purchasePrice ? <p className="mt-1 text-xs text-red-300">{errors.purchasePrice.message}</p> : null}
        </div>
        <div>
          <label className="field-label" htmlFor="asset-date">Purchase date</label>
          <input id="asset-date" className="field-input" type="datetime-local" {...register("purchaseDate")} />
          {errors.purchaseDate ? <p className="mt-1 text-xs text-red-300">{errors.purchaseDate.message}</p> : null}
        </div>
        <div className="flex items-center gap-3 xl:col-span-4">
          <button className="primary-btn" type="submit" disabled={mutation.isPending}>{mutation.isPending ? "Saving..." : "Save asset"}</button>
          {mutation.isError ? <p className="text-sm text-red-300">{toErrorMessage(mutation.error)}</p> : null}
        </div>
      </form>
    </div>
  );
}
