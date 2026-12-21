"use client";

import Link from "next/link";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { zodResolver } from "@hookform/resolvers/zod";
import { useAuthActions } from "@/hooks/use-auth";
import { toErrorMessage } from "@/lib/utils/errors";

const schema = z
  .object({
    email: z.string().trim().email("Enter a valid email address"),
    password: z.string().min(8, "Password must be at least 8 characters long").max(100, "Password is too long"),
    confirmPassword: z.string(),
  })
  .refine((values) => values.password === values.confirmPassword, {
    message: "Passwords do not match",
    path: ["confirmPassword"],
  });

type FormValues = z.infer<typeof schema>;

export function RegisterForm() {
  const { registerMutation } = useAuthActions();
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { email: "", password: "", confirmPassword: "" },
  });

  return (
    <form
      className="panel w-full max-w-md p-8"
      noValidate
      onSubmit={handleSubmit(({ email, password }) => registerMutation.mutate({ email, password }))}
    >
      <div className="mb-6">
        <p className="text-2xl font-semibold text-slate-100">Create your account</p>
        <p className="mt-2 text-sm text-muted">Start building strategies and testing ideas.</p>
      </div>

      <div className="mb-4">
        <label className="field-label" htmlFor="register-email">Email</label>
        <input id="register-email" className="field-input" type="email" autoComplete="email" {...register("email")} />
        {errors.email ? <p className="mt-2 text-xs text-red-300">{errors.email.message}</p> : null}
      </div>

      <div className="mb-4">
        <label className="field-label" htmlFor="register-password">Password</label>
        <input id="register-password" className="field-input" type="password" autoComplete="new-password" {...register("password")} />
        {errors.password ? <p className="mt-2 text-xs text-red-300">{errors.password.message}</p> : null}
      </div>

      <div className="mb-6">
        <label className="field-label" htmlFor="register-confirm">Confirm password</label>
        <input id="register-confirm" className="field-input" type="password" autoComplete="new-password" {...register("confirmPassword")} />
        {errors.confirmPassword ? <p className="mt-2 text-xs text-red-300">{errors.confirmPassword.message}</p> : null}
      </div>

      {registerMutation.isError ? <p className="mb-4 text-sm text-red-300">{toErrorMessage(registerMutation.error)}</p> : null}

      <button className="primary-btn w-full" type="submit" disabled={registerMutation.isPending}>
        {registerMutation.isPending ? "Creating account..." : "Create account"}
      </button>

      <p className="mt-4 text-center text-sm text-muted">
        Already have an account? <Link className="text-brand" href="/login">Login</Link>
      </p>
    </form>
  );
}
