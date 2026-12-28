import { useId, type ComponentProps, type ReactNode } from "react";
import { readError, type ApiError } from "../app/readError";
import type { Page } from "../app/types";

const BUTTON = "rounded-md border px-3 py-1.5 font-medium disabled:cursor-not-allowed disabled:opacity-50";
const BUTTON_COLORS = {
  primary: "border-sky-700 bg-sky-700 text-white hover:bg-sky-800",
  secondary: "border-slate-300 bg-white text-slate-700 hover:bg-slate-50",
};
const INPUT = "w-full rounded-md border border-slate-400 bg-white px-3 py-2 aria-invalid:border-red-600";

interface ButtonProps extends ComponentProps<"button"> {
  variant?: keyof typeof BUTTON_COLORS;
}

export function Button({ variant = "primary", type = "button", className = "", ...props }: ButtonProps) {
  return <button type={type} className={`${BUTTON} ${BUTTON_COLORS[variant]} ${className}`} {...props} />;
}

interface FieldProps {
  label: string;
  error?: string;
}

export function TextField({ label, error, ...props }: FieldProps & ComponentProps<"input">) {
  const id = useId();
  return (
    <div>
      <label htmlFor={id} className="mb-1 block font-medium">{label}</label>
      <input id={id} className={INPUT} aria-invalid={error ? true : undefined}
        aria-describedby={error ? `${id}-error` : undefined} {...props} />
      {error && <p id={`${id}-error`} className="mt-1 text-sm text-red-700">{error}</p>}
    </div>
  );
}

export function SelectField({ label, error, children, ...props }: FieldProps & ComponentProps<"select">) {
  const id = useId();
  return (
    <div>
      <label htmlFor={id} className="mb-1 block font-medium">{label}</label>
      <select id={id} className={INPUT} aria-invalid={error ? true : undefined} {...props}>{children}</select>
      {error && <p className="mt-1 text-sm text-red-700">{error}</p>}
    </div>
  );
}

export function Card({ className = "", ...props }: ComponentProps<"section">) {
  return <section className={`rounded-lg border border-slate-200 bg-white p-5 ${className}`} {...props} />;
}

export function PageTitle({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <header className="mb-5 flex flex-wrap items-end justify-between gap-3">
      <h1>{title}</h1>
      {children}
    </header>
  );
}

export function ErrorMessage({ error }: { error: ApiError }) {
  const problem = readError(error);
  return problem && <p role="alert" className="rounded-md bg-red-50 px-3 py-2 text-red-800">{problem.message}</p>;
}

export function Success({ children }: { children: ReactNode }) {
  return <p role="status" className="rounded-md bg-green-50 px-3 py-2 text-green-800">{children}</p>;
}

export function Loading() {
  return <p className="p-6 text-slate-600">Loading…</p>;
}

/** A centred page for logged-out screens. */
export function SmallPage({ title, intro, children }: { title: string; intro?: ReactNode; children: ReactNode }) {
  return (
    <main className="mx-auto mt-16 w-full max-w-md px-4 pb-8">
      {intro}
      <Card className="space-y-4">
        <h1>{title}</h1>
        {children}
      </Card>
    </main>
  );
}

export function Table({ headings, children }: { headings: string[]; children: ReactNode }) {
  return (
    <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
      <table className="w-full text-left">
        <thead className="bg-slate-50 text-sm text-slate-600">
          <tr>{headings.map((heading) => <th key={heading} className="px-4 py-2 font-medium">{heading}</th>)}</tr>
        </thead>
        <tbody className="divide-y divide-slate-200 [&_td]:px-4 [&_td]:py-3">{children}</tbody>
      </table>
    </div>
  );
}

export function TextArea({ label, error, ...props }: FieldProps & ComponentProps<"textarea">) {
  const id = useId();
  return (
    <div>
      <label htmlFor={id} className="mb-1 block font-medium">{label}</label>
      <textarea id={id} className={INPUT} aria-invalid={error ? true : undefined} {...props} />
      {error && <p className="mt-1 text-sm text-red-700">{error}</p>}
    </div>
  );
}

export function Pager({ result, onChange }: { result: Page<unknown>; onChange: (page: number) => void }) {
  const { page, size, total } = result;
  const pages = Math.ceil(total / size);
  if (pages <= 1) return null;
  return (
    <nav aria-label="Pages" className="flex items-center gap-3">
      <Button variant="secondary" disabled={page === 0} onClick={() => onChange(page - 1)}>Previous</Button>
      Page {page + 1} of {pages}
      <Button variant="secondary" disabled={page >= pages - 1} onClick={() => onChange(page + 1)}>Next</Button>
    </nav>
  );
}
