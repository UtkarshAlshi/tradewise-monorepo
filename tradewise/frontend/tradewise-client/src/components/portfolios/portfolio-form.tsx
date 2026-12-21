"use client";

import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { toErrorMessage } from "@/lib/utils/errors";

const schema = z.object({
  name: z.string().trim().min(2, "Name must be at least 2 characters").max(100, "Name must be less than 100 characters"),
  description: z.string().trim().max(500, "Description must be less than 500 characters"),
});

export type PortfolioFormValues = z.infer<typeof schema>;

type Props = {
  initialValues?: PortfolioFormValues;
  submitLabel: string;
  pendingLabel: string;
  pending: boolean;
  error: unknown;
  onSubmit: (values: { name: string; description?: string }) => void;
};

export function PortfolioForm({ initialValues, submitLabel, pendingLabel, pending, error, onSubmit }: Props) {
  const { register, handleSubmit, formState: { errors } } = useForm<PortfolioFormValues>({
    resolver: zodResolver(schema),
    defaultValues: initialValues ?? { name: "", description: "" },
  });

  return (
    <form
      noValidate
      onSubmit={handleSubmit((values) => onSubmit({ name: values.name, description: values.description || undefined }))}
      className="grid gap-4 md:grid-cols-2"
    >
      <div>
        <label className="field-label" htmlFor="portfolio-name">Name</label>
        <input id="portfolio-name" className="field-input" {...register("name")} />
        {errors.name ? <p className="mt-1 text-xs text-red-300">{errors.name.message}</p> : null}
      </div>
      <div>
        <label className="field-label" htmlFor="portfolio-description">Description</label>
        <input id="portfolio-description" className="field-input" {...register("description")} />
        {errors.description ? <p className="mt-1 text-xs text-red-300">{errors.description.message}</p> : null}
      </div>
      <div className="flex items-center gap-3 md:col-span-2">
        <button className="primary-btn" type="submit" disabled={pending}>{pending ? pendingLabel : submitLabel}</button>
        {error ? <p className="text-sm text-red-300">{toErrorMessage(error)}</p> : null}
      </div>
    </form>
  );
}
