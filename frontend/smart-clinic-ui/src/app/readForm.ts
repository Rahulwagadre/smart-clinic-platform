/** Reads the text fields of a submitted form. Nothing is trimmed, because spaces can be part of a password. */
export function readForm(form: HTMLFormElement): Record<string, string> {
  return Object.fromEntries([...new FormData(form)].map(([name, value]) => [name, String(value)]));
}
