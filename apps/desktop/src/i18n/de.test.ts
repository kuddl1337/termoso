import { describe, expect, it } from "vitest";
import { de } from "./de";

const placeholders = (s: string) => [...s.matchAll(/\{(\w+)\}/g)].map((m) => m[1]).sort();

// Missing entries are allowed (they fall back to English), so strings added
// upstream do not break the build.
describe("de table", () => {
  it("keeps every placeholder of the English source", () => {
    for (const [en, value] of Object.entries(de)) {
      const want = placeholders(en);
      for (const form of value.split("|")) {
        expect(placeholders(form), en).toEqual(want);
      }
    }
  });

  it("lists one|other for plural entries and nothing else uses |", () => {
    for (const [en, value] of Object.entries(de)) {
      if (value.includes("|") && !en.includes("|")) {
        expect(en, en).toContain("{count}");
        expect(value.split("|"), en).toHaveLength(2);
      }
    }
  });
});
