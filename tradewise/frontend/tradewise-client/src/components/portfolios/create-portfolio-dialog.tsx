"use client";

import { useState } from "react";
import { useCreatePortfolio } from "@/hooks/use-portfolios";
import { PortfolioForm } from "@/components/portfolios/portfolio-form";

export function CreatePortfolioDialog() {
  const [open, setOpen] = useState(false);
  const mutation = useCreatePortfolio();

  if (!open) {
    return <button className="primary-btn" type="button" onClick={() => setOpen(true)}>Create portfolio</button>;
  }

  return (
    <div className="panel w-full p-5 md:max-w-2xl">
      <div className="mb-4 flex items-center justify-between">
        <div>
          <p className="text-lg font-semibold text-slate-100">Create portfolio</p>
          <p className="text-sm text-muted">Start tracking a basket of assets.</p>
        </div>
        <button className="secondary-btn" type="button" onClick={() => { mutation.reset(); setOpen(false); }}>Close</button>
      </div>
      <PortfolioForm
        submitLabel="Create portfolio"
        pendingLabel="Creating..."
        pending={mutation.isPending}
        error={mutation.error}
        onSubmit={(values) => mutation.mutate(values, { onSuccess: () => setOpen(false) })}
      />
    </div>
  );
}
