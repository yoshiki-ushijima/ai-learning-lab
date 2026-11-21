export function escapeHtml(value: unknown): string {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}

export function requiredElement<T extends Element>(
  root: ParentNode,
  selector: string,
): T {
  const element = root.querySelector<T>(selector);
  if (!element) {
    throw new Error(`Required element not found: ${selector}`);
  }
  return element;
}

export function setText(
  root: ParentNode,
  selector: string,
  value: string,
): void {
  requiredElement(root, selector).textContent = value;
}

export function optionsMarkup(
  options: Array<{ value: string; label: string }>,
  selected: string,
  allLabel?: string,
): string {
  const values = allLabel ? [{ value: "", label: allLabel }, ...options] : options;
  return values
    .map(
      ({ value, label }) =>
        `<option value="${escapeHtml(value)}"${value === selected ? " selected" : ""}>${escapeHtml(label)}</option>`,
    )
    .join("");
}
