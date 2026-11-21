import { describe, expect, it } from "vitest";
import { escapeHtml, optionsMarkup, requiredElement, setText } from "./dom";

describe("DOM helpers", () => {
  it("escapes text before inserting it into markup", () => {
    expect(escapeHtml(`<tag attr="x">&'`)).toBe(
      "&lt;tag attr=&quot;x&quot;&gt;&amp;&#039;",
    );
    expect(escapeHtml(null)).toBe("");
  });

  it("returns required elements and reports a missing selector", () => {
    const root = document.createElement("div");
    root.innerHTML = "<p class=\"target\">initial</p>";

    expect(requiredElement<HTMLElement>(root, ".target").textContent).toBe(
      "initial",
    );
    expect(() => requiredElement(root, ".missing")).toThrow(
      "Required element not found: .missing",
    );
  });

  it("updates text through a selector", () => {
    const root = document.createElement("div");
    root.innerHTML = "<span class=\"value\"></span>";

    setText(root, ".value", "updated");

    expect(root.querySelector(".value")?.textContent).toBe("updated");
  });

  it("builds escaped options with an optional all-items entry", () => {
    expect(
      optionsMarkup(
        [
          { value: "A&B", label: "<Alpha>" },
          { value: "B", label: "Beta" },
        ],
        "B",
        "すべて",
      ),
    ).toBe(
      '<option value="">すべて</option><option value="A&amp;B">&lt;Alpha&gt;</option><option value="B" selected>Beta</option>',
    );
    expect(optionsMarkup([], "")).toBe("");
  });
});
