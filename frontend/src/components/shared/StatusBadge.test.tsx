import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import { StatusBadge } from "./StatusBadge";

describe("StatusBadge", () => {
  it("humanises the status label", () => {
    render(<StatusBadge status="PARTIALLY_FULFILLED" />);
    expect(screen.getByText("PARTIALLY FULFILLED")).toBeInTheDocument();
  });

  it("exposes an accessible status label", () => {
    render(<StatusBadge status="AVAILABLE" />);
    expect(screen.getByLabelText(/status: available/i)).toBeInTheDocument();
  });

  it("animates CRITICAL to draw the eye", () => {
    render(<StatusBadge status="CRITICAL" />);
    expect(screen.getByText("CRITICAL").className).toContain("animate-pulse-critical");
  });
});
