# Check needed

Content and decisions Claude made that Manfred has not approved yet. He approves an item, Claude
removes the line (and any marker).

- Examples dialog: set and family descriptions only behind the "i" of the selected leaf, none in
  front (2026-12-07). Why unsure: RotSysView shows informative descriptions in front.
- Examples: Füredi–Palásti no longer bundled, only the generated family (files kept as test data,
  2026-12-07). Why unsure: an earlier spec said duplicates with bundled examples are fine.
- Example labels shortened ("Great, n = 5" -> "n = 5", "..., digon-free (maximum)" -> "... (maximum)"
  next to the digon-free tag) (2026-12-07).
- Examples: new supergroup "In progress" > "Circularizability unknown" with the 79 open intersecting
  n = 6 arrangements, label "n = 6, intersecting (79 remaining)" (2026-12-08). Why unsure: names
  and placement (after Non-circularizable) chosen by Claude.
- Example links (2026-12-08): the texts "Example not found: <name>" (line at the top of the
  Examples dialog), "<name> has no number <k>, showing number 1", "<id>: no n = <v>, showing
  n = <default>" (status line), the same in all four apps, and the Help / user guide sentence on the
  link. Why unsure: wording chosen by Claude.
- Properties widget: the row "symmetries" with its (i) text, the Help and user guide sentence
  (2026-12-08). Why unsure: Claude counts the map automorphisms of the arrangement on the sphere, so a
  symmetry that keeps every circle counts too (Krupp: 48, while only 6 circle relabelings occur);
  the spec spoke of relabelings of the circles. Wording "1 rotation" (singular) chosen by Claude.
- Blanc family (2026-12-13): the doubling as implemented (alternating rows, parity searched), the n
  values 4, 6, 10, 16, 18, 30, 34, the name "Blanc" and its (i) text. Why unsure: the paper shows the
  construction in figures; the year (arXiv 2008, Manfred said 2011).
- Examples (2026-12-13): Koester's arrangement in a group "Colorings" under Combinatorial properties,
  "(maximum)" dropped from the labels in Maximum number of triangles, Simmons' 16 listed both under
  Triangle-saturated and Maximum number of triangles.
- Ringel rename (2026-12-13): label "n = 9, Ringel" and description "from Ringel's simple
  non-stretchable pseudolines". Why unsure: wording; that the file's arrangement is Ringel's and not
  another simple non-Pappus one was not checked against a reference.
- Pseudoline view (2026-12-13): the drawn side (left of the circle), the bar text "Pseudolines:
  circle i at infinity" (tagged), view only (no clicks, no zoom, Export exports the pseudocircles).
- Example texts (2026-12-13, behind the (i)): Triangle-saturated "Every edge lies on exactly one
  triangle; the crossings come 3-colored.", Maximum number of triangles "Arrangements with the most
  triangles, and constructions with many.", Simmons "160 triangles, the maximum, and triangle-saturated",
  Colorings "Koester's arrangement, whose crossings need 4 colors.".
- Sphere view (2026-12-14): entry View > Sphere (3D), the bar "Sphere: drag to rotate" (tagged) with
  its (i) text, Reset view, Back to plane; a view only (no clicks, Export SVG exports the plane);
  uniform weights, centering on the crossings and the rounding pull 0.3 (evenness vs round circles, see
  SPEC); the look (perspective, shading, dashed back side); no crossing colors on the sphere.
