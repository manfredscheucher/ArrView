# Check needed

Content and decisions Claude made that Manfred has not approved yet. He approves an item, Claude
removes the line (and any marker).

- Examples: Füredi–Palásti no longer bundled, only the generated family (files kept as test data,
  2026-12-07). Why unsure: an earlier spec said duplicates with bundled examples are fine.
- Examples: new supergroup "In progress" > "Circularizability unknown" with the 79 open intersecting
  n = 6 arrangements (2026-12-08), since 2026-12-16 shown as the node "Circularizability unknown" with
  the leaf "n = 6, intersecting (79)". Why unsure: names and placement (after Non-circularizable)
  chosen by Claude.
- Example links (2026-12-08): the texts "Example not found: <name>" (line at the top of the
  Examples dialog), "<name> has no number <k>, showing number 1", "<id>: no n = <v>, showing
  n = <default>" (status line), the same in all four apps, and the Help / user guide sentence on the
  link. Why unsure: wording chosen by Claude.
- Properties widget: the row "symmetries" with its (i) text, the Help and user guide sentence
  (2026-12-08). Why unsure: Claude counts the map automorphisms of the arrangement on the sphere, so a
  symmetry that keeps every circle counts too (Krupp: 48, while only 6 circle relabelings occur);
  the spec spoke of relabelings of the circles. Wording "1 rotation" (singular) chosen by Claude.
- Blanc family (2026-12-13, redone 2026-12-16): the seeds read from the vector drawing of Figure 7
  (3, 15, 21, 23, 27 pseudolines; each checked perfect), the doubling as implemented (alternating
  rows, wire 0, the parity that reaches the bound), the cap n <= 42 (n = 4, 6, 10, 16, 18, 22, 24,
  28, 30, 34, 42), the name "Blanc" and its (i) text. Why unsure: the paper gives the seeds only as
  pictures and fixes the parity by geometry.
- Examples (2026-12-13): Simmons' 16 listed both under Triangle-saturated and Maximum number of
  triangles.
- Ringel rename (2026-12-13): label "n = 9, Ringel" and description "from Ringel's simple
  non-stretchable pseudolines". Why unsure: wording; that the file's arrangement is Ringel's and not
  another simple non-Pappus one was not checked against a reference.
- Pseudoline view (2026-12-13): the drawn side (left of the circle), the bar text "Pseudolines:
  circle i at infinity" (tagged), view only (no clicks, no zoom, Export exports the pseudocircles).
- Example texts (2026-12-13, behind the (i)): Triangle-saturated "Every edge lies on exactly one
  triangle; the crossings come 3-colored.", Maximum number of triangles "Arrangements with the most
  triangles, and constructions with many.", Simmons "160 triangles, the maximum, and triangle-saturated",
  the Colorings text is gone with the group (2026-12-16).
- Sphere view (2026-12-14): entry View > Sphere (3D), the bar "Sphere: drag to rotate" (tagged) with
  its (i) text, Reset view, Back to plane; a view only (no clicks, Export SVG exports the plane);
  uniform weights, centering on the crossings and the rounding pull 0.3 (evenness vs round circles, see
  SPEC); the look (perspective, shading, dashed back side); no crossing colors on the sphere.
- Example names (2026-12-16, see SPEC): the rendering `N_{6}^{c8:1}` as smaller lowered / raised
  text (tagged nowhere: labels have no tag); the labels without a paper name "n = 6, symmetry 2"
  (the second every-triangle-Krupp arrangement), "n = 7" / "n = 7, triangle-free" in Digongraphs,
  "with digons" dropped in Maximum number of triangles, "n = 6, no. 1" / "no. 2" kept in
  Triangle-saturated; the n = 6 minimum of triangles shown as N₆^tri (loses "8 triangles"); the n = 3
  database sets that are just the Krupp stay "n = 3"; "symmetry group has order k" added to the
  descriptions of N₆^c.. and N₆^i6:k. Why unsure: chosen by Claude; the paper has no name for the first.
- Example links (2026-12-16): links still use the internal names (`?example=n6-digonfree-nonr-8-triangles`),
  not the paper names. Why unsure: the request named "link resolution" among the places for the names.
- Status line names (2026-12-16): the paper's name, else "<group title>, <rest of the label>" (e.g.
  "Minimum number of triangles, 10 triangles", "Intersecting · set 3/8"), a family's name. Why
  unsure: wording and pattern chosen by Claude.
- Literature lines (2026-12-16): "First et al." for more than three authors, arXiv abs page before DOI,
  the sources chosen per set (Edelsbrunner–Ramos for N₆^ER, Ringel 1956 for Ringel's; Linhart–Ortner
  not listed for N₅²), the heading "Literature:". Why unsure: chosen by Claude.
- Name N₆^tri (2026-12-16, written `N_{6}^{tri}`, plain text "N6tri"): the paper's N₆^Δ without the
  Greek letter (no Greek letters in the UI). Why unsure: "tri" chosen by Claude; "triangle" would be
  the other reading.
- Literature years without an arXiv version (2026-12-16, rule: the year of the first arXiv version,
  else the publication year): Ringel 1956, Koester 1985, Edelsbrunner, Ramos 1997, Füredi, Palásti
  1984 (publication years; no arXiv version found by an arXiv title / author search). Why unsure: an
  arXiv or preprint version could have been missed.
- Ackerman et al. (2026-12-16): now cited by its arXiv version (2412.10023, 2024) with the arXiv title
  "The maximum number of digons formed by pairwise crossing pseudocircles" (the SoCG 2025 version says
  "intersecting"), also in Help > Further reading. Why unsure: the arXiv title and link follow the
  arXiv-first rule; the SoCG title was shown before.
- Misc and Circularizability unknown shown as nodes with one entry (`"showHeader"`, 2026-12-16); no
  property tags in the Examples tree at all (also not at the families). Why unsure: other apps show a
  group of one entry as that entry, and RotSysView shows tags.
- Family n in the toolbar (2026-12-16): "n:" with − / + and the field after the < > of a set, each
  valid value loads after standing 400 ms; the planned "Parameters" button
  for several parameters is not built (no such family). Why unsure: layout and wording chosen by Claude.
- About > Literature (`ui/Dialogs.kt` PAPERS) and the Layout (i) text (`ui/Widgets.kt` LAYOUT_INFO),
  2026-12-16: keep full references with journal years (Triangles and drawings DCG 2021, On
  circularizability DCG 2020), while the Examples' "Literature:"
  lines use the arXiv year (2017). Why unsure: Claude read the arXiv-year rule as covering the
  examples' lines, not full references with the journal; the rule says "always".
