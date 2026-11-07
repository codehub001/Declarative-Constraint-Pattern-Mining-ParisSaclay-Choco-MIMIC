#!/usr/bin/env python3
"""Milestone 9 figures: one figure per dataset, one panel per alpha, time against scenario.

Usage: python plot_m9.py results/m9_timings.csv results/figures

Reads the CSV written by MainMilestone9Experiments. Median total time (ms) on a log y-axis,
the three approaches on the same axes. A run over the 10-minute limit is drawn as a cross at
the limit and labelled "> 10 min". The three approaches differ by marker and line style as
well as by color, and the CSV is the table view of every plotted value.
"""
import csv
import os
import sys
from collections import defaultdict

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt

TIMEOUT_MS = 10 * 60 * 1000
SCENARIOS = ["S0", "S1", "S2", "S3", "S4"]
# Categorical slots 1-3 of the reference palette (validated all-pairs, light mode).
STYLE = {
    "classical": dict(color="#2a78d6", marker="o", linestyle="-", label="Classical (generate-then-test)"),
    "handbuilt": dict(color="#eb6834", marker="s", linestyle="--", label="Hand-built Choco Solver"),
    "chocominer": dict(color="#1baf7a", marker="^", linestyle=":", label="chocominer"),
}
INK = "#0b0b0b"
INK_SECONDARY = "#52514e"
SURFACE = "#fcfcfb"
GRID = "#e4e3df"


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    csv_path, out_dir = sys.argv[1], sys.argv[2]
    os.makedirs(out_dir, exist_ok=True)

    cells = defaultdict(dict)  # (dataset, alpha) -> {(approach, scenario): row}
    with open(csv_path, newline="") as f:
        for row in csv.DictReader(f):
            cells[(row["dataset"], int(row["alpha"]))][(row["approach"], row["scenario"])] = row
    if not cells:
        sys.exit("No rows in " + csv_path)

    datasets = sorted({d for d, _ in cells})
    for dataset in datasets:
        alphas = sorted({a for d, a in cells if d == dataset}, reverse=True)
        fig, axes = plt.subplots(1, len(alphas), figsize=(max(9.0, 4.8 * len(alphas)), 4.6),
                                 sharey=True, squeeze=False, facecolor=SURFACE)
        for ax, alpha in zip(axes[0], alphas):
            draw_panel(ax, dataset, alpha, cells[(dataset, alpha)])
        axes[0][0].set_ylabel("median total time (ms, log scale)", color=INK_SECONDARY)
        handles, labels = axes[0][0].get_legend_handles_labels()
        fig.legend(handles, labels, loc="lower center", ncol=3, frameon=False, labelcolor=INK)
        fig.suptitle(f"Milestone 9 - {dataset}: time against number of combined constraints (S0 to S4)",
                     color=INK, fontsize=11)
        fig.tight_layout(rect=(0, 0.08, 1, 0.95))
        path = os.path.join(out_dir, f"m9_{dataset}.png")
        fig.savefig(path, dpi=160, facecolor=SURFACE)
        plt.close(fig)
        print("wrote", path)


def draw_panel(ax, dataset, alpha, cell):
    ax.set_facecolor(SURFACE)
    ax.set_yscale("log")
    ax.set_title(f"alpha = {alpha}", color=INK, fontsize=10)
    ax.set_xticks(range(len(SCENARIOS)))
    ax.set_xticklabels(SCENARIOS, color=INK_SECONDARY)
    ax.set_xlabel("scenario (each adds one constraint)", color=INK_SECONDARY)
    ax.tick_params(colors=INK_SECONDARY)
    ax.grid(axis="y", color=GRID, linewidth=0.8)
    for side in ("top", "right"):
        ax.spines[side].set_visible(False)
    for side in ("left", "bottom"):
        ax.spines[side].set_color(GRID)

    for approach, style in STYLE.items():
        xs, ys = [], []
        for i, s in enumerate(SCENARIOS):
            row = cell.get((approach, s))
            if row is None:
                continue
            if row["status"] == "ok":
                xs.append(i)
                ys.append(float(row["median_total_ms"]))
            elif row["status"] == "timeout":
                ax.plot([i], [TIMEOUT_MS], marker="x", markersize=9, markeredgewidth=2,
                        color=style["color"], linestyle="none")
                ax.annotate("> 10 min", (i, TIMEOUT_MS), textcoords="offset points", xytext=(0, 7),
                            ha="center", fontsize=7, color=INK_SECONDARY)
        ax.plot(xs, ys, color=style["color"], marker=style["marker"], linestyle=style["linestyle"],
                linewidth=2, markersize=7, markeredgecolor=SURFACE, markeredgewidth=1.2,
                label=style["label"])


if __name__ == "__main__":
    main()
