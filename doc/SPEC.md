# ArrView spec log

Requests and decisions. Newest first.

## 2026-12-16: No Greek letters, arXiv years, (i) only on the selected leaf (Manfred's decisions)

### Request (Manfred, via the coordinator, translated)

Three decisions for ArrView, PoCoView and RotSysView: (1) no Greek letters in the UI, the rule of
2026-11-30 stands, so N_6^Δ gets a non-Greek rendering close to the paper (RotSysView's
Pi_{5,1}^{oc} stays); (2) literature years are always the year of the first arXiv version, in every
"Literature:" line and every `year` field; a paper without an arXiv version gets its publication year
(listed in CHECK_NEEDED); every year checked on the arXiv abs page; (3) the (i) appears only on the
selected leaf of the examples tree (as ArrView already does).

### Done

- The paper's N_6^Δ (Felsner, Scheucher, on circularizability) is written `N_{6}^{tri}` (shown as N
  with a lowered 6 and a raised "tri", plain text "N6tri"), in the two files (named n = 6 and the n = 6
  minimum of triangles), the status line, the user guide, tests and comments (check needed). The
  other names had no Greek letters.
- Years (rule in `doc/DEVELOPMENT.md`): Triangles and drawings 2021 -> 2017, On circularizability
  2020 -> 2017, Chiu et al. 2024 -> 2022, Blanc 2011 -> 2008 (family, Help, user guide), Ackerman et al.
  2025 -> 2024 (now its arXiv page and title, see CHECK_NEEDED); On digons and triangles 2022 unchanged.
- Not changed: the About dialog's "Literature" list and the Layout (i) text keep full journal
  references with the journal year (DCG 2021, DCG 2020); they are not "Literature:" lines of the
  examples (check needed).
- (i): already only on the selected leaf; Help now says "The (i) of the selected entry".
- KDoc of `ExampleLink` (core/Examples.kt) no longer says PoCoView's links lack authors and year.

### Checked (paper, year), arXiv abs page "Submitted on" of v1, 2026-12-16

| Paper | arXiv | Year |
|---|---|---|
| Felsner, Scheucher, Arrangements of pseudocircles: triangles and drawings | 1708.06449 (21 Aug 2017) | 2017 |
| Felsner, Scheucher, Arrangements of pseudocircles: on circularizability | 1712.02149 (6 Dec 2017) | 2017 |
| Felsner, Roch, Scheucher, Arrangements of pseudocircles: on digons and triangles | 2208.12110 (25 Aug 2022) | 2022 |
| Chiu et al., Coloring circle arrangements: new 4-chromatic planar graphs | 2205.08181 (17 May 2022) | 2022 |
| Ackerman et al., The maximum number of digons formed by pairwise crossing pseudocircles | 2412.10023 (13 Dec 2024) | 2024 |
| Blanc, The best polynomial bounds for the number of triangles in a simple arrangement of n pseudo-lines | 0801.2845 (18 Jan 2008) | 2008 |
| Ringel, Teilungen der Ebene durch Geraden oder topologische Geraden | none (publication) | 1956 |
| Koester, Note to a problem of T. Gallai and G. A. Dirac | none (publication) | 1985 |
| Edelsbrunner, Ramos, Inclusion-exclusion complexes for pseudodisk collections | none (publication) | 1997 |
| Füredi, Palásti, Arrangements of lines with a large number of triangles | none (publication) | 1984 |

"none": no arXiv version found by an arXiv title and author search (check needed).

## 2026-12-16: Blanc family, the paper's general construction

### Request (Manfred, via the coordinator, translated)

"Blanc you have hardcoded, there are only a few sizes; implement them properly." Offer every n that
Blanc's construction covers (Blanc, "The best polynomial bounds for the number of triangles in a
simple arrangement of n pseudo-lines", Geombinatorics 21 (2011), https://arxiv.org/abs/0801.2845),
exactly the paper's seeds and operations, as great pseudocircles with 2n(n - 1)/3 triangles; every
member verified in code (simple, great, triangle count), a failing member not offered; keep the
skipping stepper; n = 16 isomorphic to Simmons'; generating n <= 40 under a second; cap documented.

### What the paper covers (read in the local PDF of the paper)

- Theorem 2: a projective arrangement has at most n(n - 1)/3 triangles for n ≡ 0, 4 (mod 6) (other
  bounds for the other residues). On the sphere that is 2n(n - 1)/3, what the family offers.
- Lemma 4.1 (the doubling): a projective arrangement of n pseudolines, n even, with a pseudoline
  touching n - 1 triangles gives one of 2n - 2 with (n - 1)(n - 2) more triangles; Corollary 4.2: a
  perfect n gives a perfect 2n - 2 (in a perfect arrangement every segment is on a triangle, so every
  pseudoline touches n - 1 triangles).
- Proposition 5.1 and Figure 7: affine arrangements of 3, 15, 21, 23, 27 pseudolines that give, with a
  line far away, perfect projective ones of n = 4, 16, 22, 24, 28 (Figure 7 also has 7 and 19, which
  give n = 8, 20, not perfect projectively). Corollary 5.3 / the table in the proof of Theorem 3:
  n = m 2^t + 2 for m = 4, 14, 20, 22, 26 (and m = 24, which gives n ≡ 2 mod 6 from Figure 4's 26
  pseudolines with (n(n - 1) - 5)/3 triangles, not perfect).
- So the paper's construction covers n = 4 and 6, 10, 18, 34, 66, ... (from 4), 16, 30, 58, 114, ...
  (from 16), 22, 42, 82, ... (22), 24, 46, 90, ... (24), 28, 54, 106, ... (28).
- Known perfect only by other means, not included: the paper says [BRS] (Bokowski, Roudneff,
  Strempel 1997) has examples for every n <= 40 where the bound is reached, which adds n = 36, 40
  below the cap; there are no data for them in the paper. n = 12 is not perfect (p3(12) = 40 < 44,
  Theorem 3).

### Done

- `BlancFamily` (Families.kt): seeds = Figure 7's 3, 15, 21, 23, 27 pseudolines as wiring diagrams
  (`SEEDS`, base-36 tracks), read from the paper's vector drawing by
  `scripts/probe/blanc_figure7_seeds.py` (centre lines of the drawn curves, every pair crossing once,
  the ends in the projective order a_1..a_m, b_1..b_m, then a sweep). The Bartholdi–Blanc–Loisel
  straight lines (arXiv 0706.0723, Figure 6) are no longer the n = 16 seed: Figure 7's 15 is Simmons'
  (the existing test `blancSixteenIsSimmons` holds for the new seed), so BBL left the references and
  Help > Further reading. Remark 5.2: the Figure 7 drawings come from Simmons, Harborth, Bokowski et
  al. and BBL; the family cites Blanc's paper, where they are drawn.
- Each seed doubled by Lemma 4.1 (`WiringDiagram.doubled`) while 2n - 2 <= maxN. Every member is
  checked when the family is built (great: every triple a Krupp, intersecting; simple: n(n - 1) + 2
  faces; 2n(n - 1)/3 triangles); a failing or throwing one ends its chain and is not offered, and
  `PseudolinesTest.blancFamilyIsPerfect` compares the values with the list below, so it fails too.
- Cap maxN = 42, as the other families ("the app still draws it"). Offered: n = 4, 6, 10, 16, 18, 22,
  24, 28, 30, 34, 42, "up to the cap 42" said with it (family description, Help > General, user guide; `HelpClaimsTest` ties all three
  to `BlancFamily.values`). Next ones above the cap: 46, 54, 58, 66.
- Timing (JVM, probe `scripts/probe/ProbeBlancTimingTest.kt.txt`): building and checking all eleven
  members 125 ms in all; generating n = 42 4 ms (layout of the drawing 1.35 s, as Füredi–Palásti's).
- Tests (`PseudolinesTest`): the values, the seeds perfect, Lemma 4.1 on every wire of every seed with
  exactly one of the two row parities perfect, n = 16 isomorphic to Simmons'.

### Decisions (Claude's, check needed)

- The doubling's row parity: the paper fixes it by where s_1 and s_2 meet; the code tries both and
  takes the one that reaches the bound (the test shows exactly one does, on every wire). The doubled
  pseudoline is wire 0 (Lemma 4.1 allows any pseudoline touching n - 1 triangles, here all).
- The seeds are transcribed by machine from the PDF's drawing (the paper has no coordinates); the
  checks (every pair crossing once, perfect triangle count, 16 = Simmons') are the evidence.
- Cap 42 (n = 46 and up would come from the same code).

## 2026-12-16: Example names from the papers, Misc, Literature, family n in the toolbar

### Request (Manfred, via the coordinator, translated)

1. "Currently the names of the arrangements are things like 'every triangle a Krupp', what the f***?
   They all had sensible names in the paper. Koester is filed as misc or whatever. Everything is
   lumpy." Every bundled example gets the paper's name as its label (one rendering of sub- and
   superscripts, used everywhere: labels, status line, links); the description goes behind the (i).
   Without a paper name: a short property label ("n = 6, 8 triangles"), never a sentence.
2. "Put the remaining ones into misc, and Koester, and whatever else you have": under Combinatorial
   properties a group "Misc" instead of "Colorings"; no filler descriptions.
3. The "great" next to n = 3 in Intersecting, digon-free: "is that uniform? ... It is irrelevant
   anyway, isn't it?" Drop property words that are not the group's own criterion (the Properties
   widget shows them); uniform labels "n = k" / "n = k, <distinguishing property>".
4. Remove the member chooser from the Examples dialog (the toolbar switches members); Load opens a
   list at its first member; links with `number` keep working.
5. Info behind (i): no "Found in:", no "Data:", no "Typed in as". One block "Literature:" with one
   line per source, "Authors year, Title", linked (arXiv abs page or DOI). Same for families. No
   branding or database names.
6. Keep the tree and PoCoView's index.json schema; new fields compatible and documented here.
7. Added later: a loaded family gets its parameter in the toolbar (the bar of < >), a compact stepper
   "n: − 7 +" in ktoy's style; for several parameters a "Parameters" button with a popover.

### Done

- Labels (`composeApp/examples/*/*.json`, `ExamplesTest.labelsAreAPapersNameOrNAndWhatTellsItApart`):
  the names of Felsner, Scheucher, "Arrangements of pseudocircles: on circularizability"
  (https://arxiv.org/abs/1712.02149, read in the local source of the paper): N_5^1 .. N_5^4,
  N_6^Δ (also the n = 6 entry of Minimum number of triangles, the same arrangement), N_6^2, N_6^3,
  N_6^ER, N_6^{i6:2}, N_6^{i6:3}, N_6^{c24}, N_6^{c8:1} (file `..._sym8_2`, see 2026-11-24),
  N_6^{c8:2}, N_6^{c4:1}, N_6^{c4:2}. Written `N_{6}^{c8:1}` in the files; `nameText` (ui/NameText.kt)
  sets the braced parts as smaller lowered / raised text (AnnotatedString, no special glyphs, so the
  web font needs nothing new); the plain text is "N6c8:1". Without a paper name: "n = 6, symmetry 2"
  (the second arrangement where every triangle is a Krupp; the paper names it only by its figure, its
  symmetry group has order 2, checked), "n = 9, Ringel" and "n = 16, Simmons", "n = 7, Koester" (names
  from the literature), else "n = k" or "n = k, <what tells it apart>": "(maximum)", "all types",
  "with digons", "no. 1" where n is unique, "(79 remaining)" dropped. The descriptions of
  N_6^{c...} and N_6^{i6:k} say the order of their symmetry group (what the name encodes; tested).
- No property tags in the tree any more (`exampleTags`, `sharedProperties`, `NameAndTags` removed).
- Status line: `Examples.displayName`: the paper's name, else the group's title and what the label
  says besides n ("Minimum number of triangles, 10 triangles", "Intersecting · set 3/8", "Non-
  circularizable, Ringel" where the group title is itself "n = ..."), a family's name ("Blanc · n =
  16"); files keep their name. The status line text goes through `nameText` too. Links keep the
  internal names (`?example=n6-digonfree-nonr-8-triangles`); internal ids and file names unchanged.
- Misc (`"id": "misc"`, check needed) holds Koester's arrangement; no other bundled example fits no
  property group. New group field `"showHeader": true`: shown as a node even with one set (Misc, and
  Circularizability unknown, whose lone leaf "n = 6, intersecting (79)" lost its context otherwise).
- Dialog: no member chooser; Load opens a list at member 1 (`loadExample(set, 0)`); a link with
  `number` still opens that member. Info: the description, then "Literature:" and one linked line per
  paper (`ExampleLink.citation`). The website links, the "Data:" line and "Found in:" are gone;
  `"source"` stays in the files for provenance.
- Links: new optional fields `"authors"` and `"year"` next to PoCoView's `"title"` and `"url"`
  (`{"title", "authors", "year", "url"}`, written by `import_examples.py`); `title` is the bare paper
  title. PoCoView / RotSysView can follow: a reader without them shows the title. Sources: On
  circularizability (database, non-circularizable, Circularizability unknown), plus Edelsbrunner,
  Ramos 1997 for N_6^ER and Ringel 1956 for Ringel's; Triangles and drawings (Felsner, Scheucher 2021,
  min / max triangles); On digons and triangles (Felsner, Roch, Scheucher 2022, digongraphs); Chiu et
  al. 2024 (triangle-saturated, Koester's) and Koester 1985; Ackerman et al. 2025 (maximum digons);
  families: Füredi, Palásti 1984 and Triangles and drawings; Blanc 2011 and Bartholdi, Blanc, Loisel
  2008; On digons and triangles. Help > Further reading got Edelsbrunner–Ramos and Ringel.
- Family n in the toolbar (`FamilyStepper` in Panels.kt, `AppState.loadedFamily` / `changeFamilyN`):
  after the < > of a set, the shared `NumberField` ("n:", −, a low bordered field, +; ktoy's), its
  range the family's, jumping over the n a family skips (Blanc). A valid value that stands for 400 ms
  (so typing "35" does not load n = 3 first, and the field keeps its focus) loads the family at that n
  as the dialog's Load does: undoable, "Save changes?" first if edited, status line and link
  updated. It stays while the loaded family is edited (a new n replaces the edit after asking). The
  toolbar is a FlowRow, so on phones it wraps.
- Tests: ExamplesTest (labels, literature, display names, Misc), ExampleCatalogTest (symmetry orders
  2, 24, 8, 4, 6 of the named n = 6 ones), ExamplesDialogUiTest (info and literature of every set, no
  chooser, toolbar steps a list, the family stepper), and the status-line expectations in SetsTest,
  EditingSessionTest, CanvasUiTest, HelpClaimsTest.

### Decisions (Claude's, check needed)

- Rendering `N_{6}^{c8:1}` as styled text (not Unicode ₆ and superscript letters: there is no
  superscript Δ, ":" or capital letters for all names, and the web font's coverage is unknown).
- "n = 6, symmetry 2" for the arrangement without a paper name; the n = 6 minimum of triangles
  labelled N_6^Δ (it loses "8 triangles" in its label, the (i) says it); "with digons" dropped
  from the maxima of triangles (the counts tell them apart, the (i) says it); "n = 7" next to
  "n = 7, triangle-free" in Digongraphs; "n = 6, no. 1" / "no. 2" kept in Triangle-saturated (the
  website's numbering; the other choice would be the property "great"); family names unchanged.
- The database sets for n = 3 that hold only the Krupp (Great pseudocircles, Intersecting,
  digon-free, Connected, digon-free) stay "n = 3": the label names the set (all arrangements of that
  class), not its member.
- The status line names (group title + rest of the label).
- Literature: "First et al." for more than three authors; the years of Manfred's bibliography
  (`notes/bibliography.bib` of the research repo: Triangles and drawings 2021, On digons and
  triangles 2022, Blanc 2011), Chiu et al. 2024 (European J. Combin.); arXiv abs page where there is
  one, else the DOI; Linhart, Ortner 2005 (N_5^2, Beiträge Algebra Geom.) not listed: no arXiv or DOI.
  Titles and authors of Bartholdi, Blanc, Loisel and Ackerman et al. checked on arXiv / DROPS.
- The c4:k mapping: the paper's figures (a) / (b) of N_6^{c4:1} / N_6^{c4:2} are the files
  `misc_con6_sym4_1` / `_2`, the website's names (for c8 the data was checked too, 2026-11-24).
- Several parameters: no family has more than n. When one does, the toolbar shows a text button
  "Parameters" that opens a small popover with one such field per parameter, applied when each value
  changes if the family computes in under ~100 ms, else by an Apply button. Not built (no dead code).
- "Link resolution": links keep resolving the internal names (and aliases) only, and their notices
  echo the link as typed; no paper names in URLs (`N_{6}^{Δ}` would need escaping). Open question for
  Manfred.

## 2026-12-14: Sphere view (3D)

### Request (Manfred, via the coordinator, translated)

"Build a mode in ArrView that shows the arrangement in 3D, as a mode for all kinds of arrangements:
instead of Tutte in the plane, try to distribute things evenly on the sphere. On the sphere everything
is simpler anyway; it would be cool to have a 3D viewer where you can rotate the sphere."

The coordinator's reading: a sphere layout for every arrangement (not only great ones), a spherical
analogue of the iterated Tutte embedding started from the plane drawing, with centering against
collapse; edges as curves on the sphere; a checked embedding (no crossing edges, rotation system kept);
a 3D view (orthographic, front solid, back faint, the app's face colors, drag / touch to rotate, wheel
zoom, reset), entered like the other view modes; tests on Simmons' 16, Ringel's 9, a non-great, a digon
example; web build clean.

### Done

- `core/Sphere.kt`, `SphereLayout`: the graph is model 2's vertex-edge-face graph with a vertex for
  every face (the outer one too). (1) Start: the plane model 2 drawing (`ArrangementLayout` +
  `IteratedTutte`, the Layout widget's settings, default outer face), inverse stereographic projection
  scaled so the mean height is 0, the outer face's vertex at the north pole; mirrored if needed so the
  rotation system is counterclockwise seen from outside. (2) Spread: spherical Tutte sweeps, every
  vertex moves halfway to the normalized sum of its neighbors (uniform weights), then the crossings'
  centroid is subtracted and all are normalized; a sweep is kept only if the drawing is still a
  certified embedding, else the step is halved (doubled again after a kept sweep); at most 400 sweeps,
  until it does not move, or until ten sweeps in a row were refused. (2b) Rounding (after Manfred's
  feedback below): the same sweeps once more, each vertex on a circle also pulled (weight 0.3) to the
  projection onto its circle's least-squares plane, so the circles come out closer to real circles;
  again only certified sweeps are kept. (3) Curves: each arc is a smooth curve through its two crossings
  (Hermite pieces, tangents along the circle, projected to the sphere, halved until every piece is at
  most 0.04 rad on the sphere); if it
  leaves the fans of its two faces, through its arc vertex too; else two great-circle pieces through
  the arc vertex.
- Certificate (`SphereLayout.certify`, `certifyDrawing`): per face, the triangles from its vertex to
  every piece of its boundary must all be counterclockwise (seen from outside) and together have area
  4π. Then the drawing is a degree-1 branched covering, i.e. an embedding, with the arrangement's
  rotation system. Independent test checks (`SphereCheck`): brute-force no two pieces meet except at
  common ends, the four arcs leave every crossing in `sigma`'s counterclockwise order, all points on the
  unit sphere (in `commonTest`, with tests that they do find crossings, overlaps and broken drawings).
  If the certificate ever fails, the bar says "not verified: curves may cross".
- View (`ui/SphereCanvas.kt`): View > Sphere (3D) (a check item, grayed out "not while inserting"; in
  the sphere view the View menu's Reset view / Zoom act on the sphere). The canvas is replaced, as by
  the pseudoline view, with a bar "Sphere: drag to rotate" (i) (check needed), Reset view, Back to
  plane (also Esc). Slight perspective (eye at 5 radii). Depth cues: a lit, translucent sphere body
  (radial gradient from the upper left, darker rim), a highlight, a soft shadow below; front triangles
  and digons shaded by the light (alpha 0.78, so the back shows through a little), front curves
  thinner towards the rim (8 width bands); the back side between the body and a translucent veil:
  faces tinted, curves dashed (dashes scaled with the line width) and thinner, its crossings as dots.
  Faces cut by the outline follow the outline (one piece; several pieces: clipped fan triangles).
  The arcball lifts the pointer through the same perspective, so the point under it stays under it.
  The bar wraps on narrow screens. A curve has the same tangent at a crossing on both sides (no
  kinks, `SphereCheck.largestKink` below 0.05 rad for every example with n <= 16); in the dense
  families (n = 34, 42) a few short arcs keep their own tangents to stay inside their faces (a kink of
  up to 0.3 rad on an arc of about 0.06 rad). The
  circle numbers at each circle's point nearest to the viewer where the text does not overlap the
  numbers placed before (3 px margin); a circle without such a point gets no number. More than 300
  crossings: smaller back dots. Mouse and touch drag rotate by an
  arcball (the point under the pointer stays under it), wheel and pinch zoom (0.5 to 6), arrow keys
  turn by 10 degrees, + / - zoom, 0 / Home reset; a press takes the keyboard focus. The view stays on
  through loads, set steps, undo / redo (computed in the background, "Computing…" over the previous
  drawing, 8 cached); entering the pseudoline view leaves it.
- Results (SphereLayoutTest): every bundled set (a few members each) and every family at its smallest
  and largest n are certified, all arcs smooth. Arc length ratio (longest / shortest) and planarity
  (largest RMS distance of a circle's crossings from its best-fit plane), without -> with rounding:
  Krupp 1.0 / 0 (an octahedron) both; start example 1.18 / 0.135 -> 1.57 / 0.109; Simmons 1.19 / 0.074
  -> 2.45 / 0.034; Ringel 1.38 / 0.107 -> 2.23 / 0.073; Koester 1.31 / 0.068 -> 1.62 / 0.041
  (planarity of the drawn curve points);
  min-triangles n = 42 ratio 7.2. So the rounding trades evenness for rounder circles. They are not
  real circles: non-great arrangements with many digons (n7-intersecting-12-digons) keep ovals and
  S-shapes, and in the large families (Füredi–Palásti n = 42) the rounding phase stops early, so
  some circles still wobble. JVM times:
  n <= 16 under 60 ms, n = 42 0.8 to 1.1 s (each step does about 20 000 vertex updates, then yields).

### Feedback (Manfred, 2026-12-14, via the coordinator, on the first renders)

It must look really 3D and natural: shading of the sphere body, front and back clearly distinguished,
maybe slight perspective, smooth curves. Pseudocircles should curve like real circles where possible
(e.g. an energy term pulling each circle towards its best-fit plane), finely subdivided. Back faces and
crossings readable (tinted, dashed or lighter curves, crossings marked), not a ghost image. Rotate by
arcball drag, touch drag, smooth. Done as described above (rounding phase, perspective, shading, back
side, arcball).

### Decisions (Claude's, check needed)

- Sphere view is a view only: no clicks on faces, no Export of the 3D picture (Export SVG still exports
  the plane drawing).
- Uniform weights in the spherical iteration (not the area weights of the plane iteration), then the
  rounding phase with pull 0.3: a trade-off between evenness and round circles (numbers above).
- Centering by the crossings' centroid (with all vertices, n = 2 stayed lopsided).
- Entry in the View menu (not the toolbar), the bar wording "Sphere: drag to rotate", its (i) text,
  "Back to plane", "not verified: curves may cross", the start tilt, the look (light from the upper
  left, perspective 5 radii, alphas, dashes, width bands, shadow).
- No crossing colors (the colored crossing discs of the canvas) on the sphere.

## 2026-12-13: Triangle extremes, Blanc family, Ringel's arrangement, pseudoline view

### Requests (Manfred, via the coordinator, translated)

1. "I thought the Blanc family was in there, but I no longer see it under families." Make sure the
   triangle-maximal families are in the examples: Blanc, Füredi–Palásti, Simmons' 16 lines.
2. "These families belong under combinatorial properties too, for min resp. max triangles; and the
   triangle-saturated arrangements belong there as well, between min and max. You make everything a
   bit complicated." Group by property, compact labels, no filler.
3. "Did you finish the feature for threading in new pseudocircles? It is not deployed yet."
4. "Pseudolines can also be their own mode. In a great-(pseudo)circle arrangement, right-click on a
   circle and choose 'view arrangement of pseudolines', so that this circle becomes the line at
   infinity. Only the vertices inside that circle are shown. The 2n - 2 vertices along that great
   circle form the outer face as a regular (2n - 2)-gon, as needed for a Tutte embedding." (Felsner,
   Scheucher, Triangles and Drawings; his dissertation.) Example and test case: the non-Pappus
   arrangement, which is Ringel's (next point).
5. Correction: "non-Pappus" in the strict sense is degenerate (8 triple points); the simple
   non-stretchable arrangement of 9 pseudolines is Ringel's. Rename where the arrangement is simple,
   keep the old id as an alias.

### Findings

- 1: Blanc was never in ArrView: `git log -S Blanc` over main finds nothing (only bytes of a
  deployed wasm file on gh-pages match). Füredi–Palásti existed as a family (and until 2026-12-07 as
  bundled files), Simmons' 16 as the triangle-saturated example `n16-great-triangle-saturated-simmons`.
- 3: The insert feature was finished on 2026-12-04/05 (core, GUI, review fixes) and is in the
  gh-pages deploy of 2026-12-08 (`12774f5`, built from `ffcea9b`; `composeApp.js` contains "Insert
  pseudocircle"). Nothing was missing; its tests are green (CircleInsertionTest, CircleEditSessionTest,
  CircleEditUiTest). It is reached by right-clicking an arc (long press on touch).

### Done

- `BlancFamily` (Families.kt): great pseudocircles with 2n(n - 1)/3 triangles (Roudneff's projective
  bound n(n - 1)/3, doubled), n = 4, 6, 10, 16, 18, 30, 34. `WiringDiagram.doubled` is Blanc's
  Lemma 4.0.1 (arXiv 0801.2845): the wire is replaced by a bundle of m wires, each other wire crosses
  the bundle where it crossed the wire, and in each of the m gaps the bundle does one row of adjacent
  crossings leaving one wire out, rows alternating in parity. Chains: 3 lines (n = 4 -> 6 -> 10 -> 18
  -> 34) and the 15 straight lines of Bartholdi, Blanc, Loisel (arXiv 0706.0723, Figure 6; n = 16 ->
  30). Each doubling tries the replaced wire and the first row's parity until the result is perfect
  (checked). n = 16 is isomorphic to Simmons' bundled arrangement (test).
- Families may skip n (`ArrangementFamily.accepts`, `values`); the n field's − / + jump to the next
  value, the list "n = 4, 6, ..." is shown under the field, a link with another n falls back to the
  default (10).
- Examples > Combinatorial properties: Minimum number of triangles (the ⌈4n/3⌉ family first, then the
  sets), Triangle-saturated (the six from the colorings page), Maximum number of triangles
  (Füredi–Palásti, Blanc, then the sets, Simmons' 16 at the end), Maximum number of digons,
  Digongraphs, Colorings (Koester's, a group of one set, shown as its leaf). The supergroup
  Constructions is gone. Families stay under Families at the top too. Labels in Maximum number of
  triangles lost "(maximum)" (the group says it).
- Ringel: `n9-great-nonr-pappus` is now `n9-great-nonr-ringel`, label "n = 9, Ringel", description
  "... from Ringel's simple non-stretchable pseudolines", group description in the index; old name
  kept as `"aliases"` (links still open it). The file name `named/n9_nonr_pappus.json` and its data
  source `computations/results/n9_nonr_pappus.enc` keep the research file's name. No degenerate
  non-Pappus arrangement is in ArrView (pseudocircle arrangements here are simple).
- Pseudoline view (`PseudolineView`, `PseudolineCanvas`): circle menu entry "View arrangement of
  pseudolines" (Manfred's words; for the circle of the arc, grayed out with "needs great pseudocircles"). The other circles are drawn
  from where they enter the left side of circle i to where they leave it, only the crossings on that
  side; the 2n - 2 crossings of circle i are the outer face, pinned on a regular polygon by the same
  `IteratedTutte` as the drawings (straight edges, triangles filled). Bar "Pseudolines: circle i at
  infinity" with Back to pseudocircles, also Esc; a load, edit (also an applied widget text), undo or
  set step ends it. Export and Save still work on the pseudocircle arrangement, not on the view.
- Review fixes: "check needed" tags on the Blanc leaf, the Colorings leaf, the Ringel leaf and the
  pseudoline bar; the Combinatorial properties (i) (a list of its groups) dropped; the Maximum
  number of triangles (i) says "and constructions with many" (Füredi–Palásti is not maximal).

### Decisions (Claude's, check needed)

- Blanc family: our implementation of the doubling (rows of one parity each, alternating; the
  paper's choice of the special wire is by geometry, we search the parity). Only the perfect chains
  (n ≡ 0, 4 mod 6); Blanc's other residues need bases that the papers give only as figures. Name
  "Blanc" (the paper is arXiv 2008; Manfred said 2011).
- Koester's arrangement in a group "Colorings" under Combinatorial properties (it needs 4 colors).
- Pseudoline view: the side drawn is the left of circle i (its orientation); a view only (no
  clicks, no zoom, straight edges); the polygon is the circle's color, the numbers sit outside both
  ends of each pseudoline.
- "Pseudolines as their own mode" read as this view of a great-pseudocircle arrangement; there is no
  editor or file format for pseudoline arrangements.

## 2026-12-08: Symmetries in the Properties widget

### Request (Manfred, same in ArrView, PoCoView, RotSysView)

"kannst du bitte symmetries auch dazu geben bei properties? das fehlt aktuell sowohl pocoview als auch
arrview bzw auch rotsys". Uniform spec from the coordinator: one row `Symmetries   12 (6 rotations, 6
mirrored)`, only rotations `3 (3 rotations)`, trivial `1`; an (i) with one sentence; split as in
pyotlib's `getLexMinSymmetries` into orientation preserving ("rotations") and reversing ("mirrored");
count automorphisms, not starting flags; must not freeze the UI for the largest examples.

### Done

- `core/Symmetry.kt`: `Symmetries(rotations, mirrored)` and `Arrangement.symmetries` (lazy): the
  automorphisms of the map on the sphere (the existing dart search, now with a start dart of the
  rarest kind, by the sizes of the faces on both sides, which leaves few images to try). Every
  bundled example and both families up to n = 42 take a few ms on the JVM.
- Properties widget: the row after the Krupp triples, with an (i) and the "check needed" tag.
- Tests (`SymmetryTest`): Krupp 48 (24 + 24), two circles 16 (8 + 8), the 6 great circles of the
  icosahedron 120 (60 + 60), the start example 24 (24 rotations), the website's `sym24` / `sym8` /
  `sym6` / `sym4` examples have that many; brute force over all relabelings, reorientations and
  mirror images for all arrangements with n <= 4 and a sample of n = 5. `WidgetButtonsUiTest` checks
  the row and its (i).

### Decisions (Claude)

- What is counted: the automorphisms of the arrangement as a cell complex on the sphere (map
  automorphisms: crossings, edges and faces), rotations keeping the orientation of the sphere,
  mirrored ones reversing it. Not the induced permutations of the circles: a symmetry can keep every
  circle (the antipodal map of a great-circle arrangement, the reflections in the three planes of the
  Krupp), so the Krupp has 48 symmetries (the full octahedral group) but only 6 circle permutations,
  and for circle permutations the split into rotations and mirrored ones would not add up (the same
  permutation comes from a rotation and from a mirror image). On the bundled examples both counts
  agree except for such cases (all great ones: twice the circle count). The website's names
  (`sym24`, ...) agree with this count.
- Sphere, not plane: no outer face is fixed (as the database treats arrangements up to isomorphism
  on the sphere).
- Non-intersecting arrangements: the same definition (ArrView only has connected ones).
- "1 rotation" in the singular (`2 (1 rotation, 1 mirrored)`); the spec only showed plurals.
- Computed synchronously (lazy, cached per arrangement, like the other properties): a few ms.
- Aligned with PoCoView and RotSysView (cross-app review): label case as the neighbouring rows ("symmetries"),
  the (i) as one sentence "The ... that map ... to itself (rotations) or to its mirror image
  (mirrored).", the in-app "check needed" tag in the row, (i) test tag `info-symmetries`.

## 2026-12-08: Example links

### Request (Manfred, same in ArrView, PoCoView, RotSysView, ksat-chess)

"wenn example geöffnet wird ... so nen code oben in der url, bzw auch damit man über nen vorgegebenen
code direkt zum beispiel kommt bzw sonst dialog wenn nicht vorhanden ... für alle einheitlich". Later:
"dass eine example datei mehrere beinhalten kann, bzw dass familien auch konstruiert werden, da machst
dann sowas wie example=family&parameter=value ... bzw bei den dateien mit mehreren examples (fest) sowas
wie &number=xy". Uniform spec from the coordinator:

- Web only. `?example=<name>`: the set's existing `name`; `&number=<k>` (1-based, as the member field)
  for a set of several, missing = 1. A family: `?example=<family id>&n=<n>` (its id and the dialog's n).
  Bundled names and family ids must not collide.
- Opening an example (Examples dialog) or stepping with < > writes the link (`history.replaceState`,
  path, hash and other parameters kept, no reload).
- A page loaded with a link opens that example instead of the start example; `number` / `n` invalid:
  member 1 / the default n and a short notice. Unknown name: notice "Example not found: <name>" and
  the Examples dialog.
- Anything that shows no example (file, import, edits such as flips) removes the link; the plain
  start example leaves the URL clean.

### Done

- `core/ExampleUrl.kt`: parse and write the query (`ExampleUrlTest`); `PageQuery` seam in
  `Platform.kt` (web: `location.search` / `history.replaceState`, desktop: nothing).
- `AppState.exampleUrl` is derived: the loaded example (Examples dialog or link) while the shown member
  equals the loaded one; `App` writes it on every change and opens a link at start
  (`AppState.openExampleUrl`). `ExampleLinkTest` covers the behaviours.

### Decisions (Claude)

- The link follows what is shown: an edit removes it, undoing the edit brings it back (the arrangement
  is the example again); a model switch or another outer face keeps it (same arrangement). Stepping to
  an edited member shows no link.
- A file listed in several groups has one name: the link opens the set (its first listing).
- A set of several always writes `number`, also for member 1; a single one never.
- A family with a missing `n` opens at the dialog's default n (12, clamped) without a notice. A
  family's generated arrangement name (`n12-great-fueredi-palasti`) is no link.
- Opening a link at start is not undoable (it replaces the start example).
- An unknown name removes the link from the address bar (the start example is shown); an invalid
  `number` / `n` is replaced by what is shown (`number=1`, the default n).
- Cross-app alignment (2026-12-08, same in ArrView, PoCoView, RotSysView, ksat-chess): the notices
  are "Example not found: <name>", "<name> has no number <k>, showing number 1" and
  "<id>: no n = <v>, showing n = <default>". The last two go to the status line (a note, stays until
  the next message), as transient results do in all four apps; "Example not found" is a line at the
  top of the Examples dialog (`examples-notice`), since the full-size dialog covers the status line
  and the notice bar; it goes when the dialog closes.
- The Examples dialog selection is not set by a link.
- New texts (notices, Help sentence) only in `CHECK_NEEDED.md`: Help paragraphs and the notice bar
  have no "check needed" tag.

## 2026-12-08: Open intersecting n = 6 examples, toolbar label "Widgets" removed

- Manfred: put the 79 open intersecting n = 6 arrangements into ArrView as a file, in a group like
  "in progress" / "circularizability unknown", labelled "remaining intersecting 6" or similar.
  Done: supergroup "In progress" (check needed) > group "Circularizability unknown" > file
  `examples/unknown/n6_intersecting_unknown.json`, label "n = 6, intersecting (79 remaining)"; the
  same 79 mod1s6 lines as rusty-realize's `open6_79.s6`. Names and placement after
  Non-circularizable chosen by Claude (CHECK_NEEDED.md).
- Manfred: "lösch das 'widgets' oben aus der leiste, das interessiert keinen" (ArrView, PoCoView,
  RotSysView). Done: the label "Widgets" in front of the toolbar's widget chips is gone; the chips
  stay.

## 2026-12-07: Cross-app pass, coordinator decisions

- Database node without the "check needed" tag (it mirrors Manfred's PoCoView spec; groupings are UI
  structure, not content claims); its CHECK_NEEDED.md line removed.
- Number fields: round −/+ buttons as PoCoView's (before: 4 dp corners).
- Help > Further reading: one format in all apps, "name: description" with only the name linked
  (`ReadingLine`); "Füredi, Palásti" with accents (Help tests allow accented letters).
- A wrapped title (phones) keeps its "check needed" tag and (i) right after its text: `TightText` (in `Info.kt`) is only as wide as its longest line; used in the Examples tree headers and leaves of all five apps.
- Review fix: name and tags in `NameAndTags` (Info.kt): both at natural width when they fit, otherwise the tags get at most 40 % and the name the rest; nothing wraps that fits, neither is squeezed into a column.

## 2026-12-07: Final cross-app pass

### Request (coordinator, final cross-app pass over the five apps)

Make PoCoView, ArrView, RotSysView, ksat-chess and ktoy look and behave the same (shared UI conventions).
Decided by the coordinator: "…" on every menu entry that opens a dialog; ArrView's database groups under
a "Database" node (as PoCoView's); one info box look, with enough contrast on the dialog background;
the shared CheckNeeded tag where open items are shown.

### Done

- Menu entries that open a dialog end in "…" (U+2026), not "...": menus, Help, user guide, tests
  (HelpClaimsTest allows "…" and "−" besides ASCII). Supersedes the "written with their dots" rule.
- Examples: Families, then a "Database" node with the five class groups (no longer flat), then the
  other supergroups. The node mirrors Manfred's own PoCoView spec; groupings are UI structure, not
  content claims, so no "check needed" tag (coordinator). `ui/CheckNeeded.kt` (RotSysView's) and the
  `"checkNeeded": true` field of supergroups stay for content that needs one.
- Info box: a 1 dp outlineVariant border around the surfaceVariant box; without it the box (#E6E6E6)
  hardly showed on the dialog background (#EDEDED). Same in all five apps. The apps have no dark theme.

## 2026-12-07: UI harmonization with the other apps (UI conventions)

### Request (Manfred, via the coordinator)

Follow the shared UI conventions of PoCoView, RotSysView, ksat-chess, ktoy: examples grouped by
property, never by paper; property tags per example; no subtitle lines that say nothing (the
"All arrangements of N great pseudocircles." descriptions must not show as subtitles); no pointless
nesting; basic groups first; selecting computes nothing; one inline Info "(i)"; NoticeBar instead of
info dialogs; 40 dp number fields; disabled entries with reason; long-press only for touch/pen;
Help > Further reading; drawn glyphs; U+2212 minus; `data:` favicon; no branding in visible text.
Model 2 stays the default; model 1 only for 3-connected graphs, else notice bar + model 2.

### Done

- Example files get `"properties"` (great, intersecting, digon-free: what all members share;
  `ExamplesTest` recomputes them). Leaves show them as small tags, without what all siblings share and
  without "intersecting" next to "great". Labels lost the repeated class ("Great, n = 5" is "n = 5").
- Families (generated, the most basic) first, then the database groups, the other supergroups; a
  supergroup of a single group (Constructions) is shown as that group.
- Füredi–Palásti is no longer bundled: the family generates the same arrangements; the seven files
  moved to test resources (`DataFilesTest` checks the family against them).
- A set's or family's description is not shown in front any more (most only repeat label + group +
  tags); it is the first line behind the "i" of the selected leaf, followed by the sources ("Found
  in: <paper>", website pages, data file). Decision by Claude (alternative: show only the informative
  descriptions in front, which needs a per-file judgment).
- Info element as RotSysView's (filled while open, text in a surfaceVariant box, 32 dp target).
- NumberField as PoCoView's (inline "label:", square −/+, 40 dp, local buffer, only digits, clamp)
  for the member, family n, Max. widgets and Max. iterations (now at most 999999).
- Widget close buttons use the drawn cross; `index.html` has the `data:` favicon; "pseudocircles
  website" in the Formats text became "the published data (Further reading)".
- Fresh review fixes: square −/+ buttons; group headers keep their "i" when the title wraps; the
  member chooser has no label ("− 3 + of 8") so it fits at 390 px; the model 1 fallback notice goes
  before a queued "N arrangements loaded" notice; Help > Further reading lists every paper given as
  a source (HelpClaimsTest checks it); Help says the examples are listed "by property".
- Open items for Manfred: doc/CHECK_NEEDED.md. Left as is: "..." in menus (RotSysView does the same),
  the Encoding widget's model 1 string only for intersecting arrangements (the mod1s6 format).
- Checked in headless Chrome with mouse and touch at 1280 and 390 px: Examples tree, tags, (i),
  number fields (typing, out of range, −/+), Load, notice queue, Model 1 legacy notice, fallback to
  model 2 on a not 3-connected arrangement, disabled Model 1 entry with its reason, right-click and
  touch long-press menus (mouse hold opens nothing).

## 2026-12-05: Model 1 for 3-connected arrangements, notices instead of dialogs, Examples trimmed

### Request (Manfred, via the coordinator)

Model 1 whenever its graph is 3-connected (not only intersecting); when it is not (or no longer)
given, switch to model 2 and say so ("Model 1 needs a 3-connected graph (always the case for
intersecting arrangements, only for some connected ones); switched to model 2") with "Don't show
again"; as a safety net, a model 1 drawing that fails the curve check is never shown. Fewer dialogs:
a slim non-modal notice bar above the canvas (close, "Don't show again") for everything that is only
information; dialogs only for data loss or real decisions. Examples: no pointless levels, groups by
name without description lines, external links out (Help "Further reading"), expert info behind a
small "i" that expands inline. Short Help texts. Selecting an example computes nothing.

### Done

- Papers (Triangles and drawings, arXiv 1708.06449, Sec. 4; On circularizability, arXiv 1712.02149,
  Sec. 8): the dual graph of an intersecting arrangement with every digon vertex replaced by an edge
  is 3-connected. Model 1 embeds the dual of that graph: the primal graph with the two arcs of a
  digon as one edge. `Arrangement.primalIsThreeConnected` checks that this graph is simple and
  3-connected (`isThreeConnected` in Graphs.kt, O(V(V+E))); `hasModel1` = a face with 3 or more sides
  and (intersecting or that). Intersecting arrangements skip the check (the paper's guarantee).
- Measured on all connected, not intersecting bundled arrangements up to n = 6 (745 with a face of
  3+ sides): 26 draw wrong in model 1 (CurveCheck); the primal check, the digon-merged primal check
  and the paper's reduced dual check all accept the same 573 and exclude 25 of the 26. The one left,
  n5-connected-all #564, is 3-connected, but the B-splines miss each other where a crossing sits at a
  corner of a circle with 4 crossings (curves 1-5, 2-5 have no contact). It draws cleanly with 4 of
  its other outer faces. Not a routing bug in the port (the curve construction is draw7.sage's), so
  the safety net handles it: AppState runs `CurveCheck` (moved from the tests to commonMain) on every
  model 1 drawing (`CurveCheck.model1Defects`: without a digon's curves crossing near their shared
  piece, which draw7.sage draws so too); a failing one is not shown, the arrangement is remembered as
  without model 1 for this session (with any outer face, though #564 draws cleanly with 4 others:
  kept simple) and the view switches to model 2 with the notice (Manfred's wording, also here, where
  the graph is 3-connected). An intersecting arrangement is checked only up to n = 12: the check
  takes 1.6 s for n = 24 and 23 s for n = 42, and none of 802 bundled intersecting ones up to n = 6
  fails.
- `NoticeBar` (short text, wrapped, never cut; "Don't show again"; a drawn x, no glyph; the buttons
  take no focus, so the keys keep working) above the canvas, above the insert bar. It replaces
  the model 1 dialogs (Confirm with Cancel, NotIntersecting, Fallback) and the "N arrangements loaded"
  dialog. Choosing model 1 switches at once ("Model 1 is the legacy view." notice); a change to an
  arrangement without model 1 happens at once (no waiting for OK). Prefs unchanged
  (`model1Confirm`, `model1Fallback`, `setsNotice`); Reset to defaults turns all three back on.
  Notices queue (one shown at a time); a newer state drops stale ones (the legacy notice when model 2
  is drawn, the sets notice after a load of one arrangement).
- Settings > Visualization: Model 1 is a disabled entry "(needs a 3-connected graph)" when it cannot
  show the arrangement; its (i) and the Layout (i) expand inline (`InfoLabel`), no Help dialog.
- Dialog audit: kept Save changes? (data loss), Import / Export / Save file / Examples / Help /
  About (opened by the user), the error dialog (a failed action) and the Welcome dialog (first start,
  can be turned off). Removed: the three model dialogs and the sets dialog.
- Examples: the Database groups are on top (no "Database" level); groups by name, their description
  behind an "i" (inline); a group of one set is that set; a set's links and data source, a family's
  references behind an "i" next to its count / description; the feedback box last; the website line
  moved to Help > Further reading (website and the two papers, one line each). Selecting computes
  nothing (no decoding or generating before Load; checked by reading the code).
- Number inputs: ArrView already uses the ktoy compact field (`CompactNumberField`), no change.
- Tests: `Model1ConnectivityTest` (3-connectivity of small graphs and 400 random ones against
  removing every one or two vertices; all intersecting n = 3..5 pass; the
  chain fails; 6 of the 13 non-intersecting n4-connected-all; #564 passes), `Model1ConnectedSweepTest`
  (573 drawn, only #564 fails the curve check), AppStateTest (notices, Don't show again remembered,
  connected 3-connected arrangement in model 1, #564 falls back), the UI tests for the notice bar and
  the Examples tree.

### Open

- #564's root cause (B-spline corners) is not fixed; the safety net hides it.
- The Welcome dialog stays modal (first start, can be turned off): to confirm with Manfred.
- Examples order unchanged (Great pseudocircles first): which group is "most basic" is Manfred's call.
- Model 1 for intersecting n > 12 is not checked (cost).

## 2026-12-05: Insert mode chords avoid the circle numbers, fewer kinks

### Request (via the coordinator; Manfred delegated these usability decisions)

(1) The drawn insertion curve can run over the circle numbers: treat the labels as obstacles when
routing the chords. (2) Rare kinks remain (about 1 in 800 chords with a 45 to 65 degree corner):
investigate and reduce if feasible, with a test. (3) Set members keep their own color slots: no
change, but state the decision here.

### Done

- (1) `InsertionPicture` takes `labels`, one disc per circle number in world coordinates
  (`InsertionPicture.labelDiscs`: the canvas's label point, 14 px outward, radius half the diagonal
  of the measured number). The canvas computes them at the view's scale rounded down to a power of
  1.25 (so a bit larger than drawn), so only a zoom across such a step renews them and the chords;
  a picture lends its chords only to a picture with the same labels. In the outer face the first route runs outside the labels and the box the
  chords stay in grows to 0.8 radii beyond every label (one digit numbers at density 1: about 33 px
  from the curve, inside the 36 px fit margin; two digits or a denser screen reach a few px beyond
  it, so a chord there can touch the canvas edge). The relaxation pushes a chord out of a label and 0.3 radii beyond it, and
  no step (also not the needle cut, the final averaging, corner cutting, respacing) lets more of a
  chord run through a label. A chord with an end within 1.8 radii of a label's center ignores that label: the number
  sits right on the curve there (the start point at the default fraction 0.5 is exactly a label's
  point), and avoiding it made a loop around the number. Test
  `InsertionPictureTest.chordsKeepOutOfTheCircleNumbers` (random sessions, labels as on a 700 px
  canvas: chord segments through a label away from the chord's ends 19 without, 0 with obstacles,
  the test allows a tenth; no chord crosses another or an arc; reuse only with equal labels),
  `labelDiscsSitWhereTheCanvasDrawsTheNumbers`.
- (2) Cause: the relaxation moves points along a chord too, so they bunched up; the needle cut then
  removed one point after the other of a bunch, leaving long straight pieces and a corner, and the
  final averaging was often refused. Now every 10 sweeps the points of a chord are spread evenly
  along it again (kept only if that crosses nothing). Measured with
  `InsertionPictureTest.sharpCornersAreRare` (corners seen at 2 px on a 700 px canvas, not within 7 px
  of a chord's end, model 2, labels as obstacles, random walks on the small examples and every 82nd
  n5-connected-all): 14 of 506 chords had a corner over 45 degrees before, 2 after; the test allows
  1 in 150. With every 41st: 21 of 768 before, 3 after. A wider probe (all bundled sets up to n = 6,
  2590 chords, other measure): corners over 40 degrees 24 before, 3 after.
- (3) Unchanged and confirmed: members of a set keep their own color slots (Incremental scheme,
  `CircleSlots.kt`) while another member is shown; a fresh load or set load resets them to 0..n-1.

### Open (Claude's judgement: not cheap)

- The 3 corners left are (a) tight U-turns of a few pixels where a chord's two ends are close on
  neighboring arcs (a real 180 degree turn, not a kink) and (b) a needle when both ends lie next to a
  crossing on very short arcs: the first route itself is then invalid, so the relaxation (which never
  makes anything worse) cannot repair it. Fixing (b) needs a different first route for ends a
  fraction of a pixel apart.
- A label is a disc around its number at the scale rounded down to a power of 1.25, up to 25% larger
  than drawn. A zoom across a step recomputes all chords on the UI thread (0.1 to 0.2 s for a closed
  curve on n = 5), a short hitch. Zoomed far out a label can cover whole faces; it then only keeps
  the chords from running through it more.
- `sharpCornersAreRare` takes about 25 s on JVM (statistics need many chords; the older picture tests
  take 12 to 23 s), `chordsKeepOutOfTheCircleNumbers` about 5 s.

## 2026-12-04: Insert mode fixes after a browser test

### Request (via the coordinator)

Bugs from a browser tester of the insert / remove feature: (1) after closing an insertion (also
Redo) the drawing was about 1.4x zoomed and clipped, and in insert mode it got bigger although the
canvas got smaller; (2) an open canvas menu and a window resize across the landscape / portrait
switch threw "RootNodeOwner is already disposed"; (3) the curve so far had Z / zigzag chords,
spikes and kinks in thin faces, and in the outer face it ran off the canvas (under the bar); points
should avoid circle labels if cheap; (4) the start point and new points should sit where the user
clicked, not at even fractions that jump; (5) a left click on no candidate in insert mode should say
what to click.

### Done

- (1) Cause: an add or remove changes the drawing's size, but nothing refitted (edits do not), and
  the resize by the insert bar fitted whatever drawing was there, later the n+1 drawing came. Now
  `ViewTransform.fittedCircles` remembers the number of circles of the drawing last fitted; until
  the user zooms or pans, a drawing with another number (remove, insert, their undo and redo) is
  fitted. Flips, collapses and creates still do not refit. Test:
  `CircleEditUiTest.removeAndInsertKeepTheViewFittedUnlessTheUserZoomed`.
- (2) Cause: the layout switch happened in the measure pass (BoxWithConstraints), which disposed the
  canvas with the menu's popup while the scene measured it. App now applies a switch of
  `PanelArrangement` (scrolled columns, columns, stacked) one recomposition later; the menu then
  closes cleanly with the old canvas. `MenuLayoutSwitchUiTest` (face menu landscape / portrait,
  circle menu columns / scrolled columns, by resizing the app). PoCoView's PointCanvas menu has the
  same crash (reported, not fixed there).
- (3) `InsertionPicture`: a bounded face's chords are first routed through a Delaunay triangulation
  of the face (each chord in its own slot of every diagonal, in the order of the ends, so they do
  not cross), then relaxed: least bending, clearance from the boundary and the other chords
  (0.4 inradius, at most 0.3 of the distance between the ends), ends square to the arcs, then
  averaged and corners cut; no step may cross anything. The outer face keeps the route around the
  center, now between the outer boundary and a box 4% around the drawing; nested outer chords
  that would cross get one level each. The fit leaves room for that box also on a large canvas
  (beyond the 36 px label margin). A straight route along the boundary gets a bump into the face,
  no chord may touch the boundary away from its ends, and the points next to the ends must lie in
  the face. Pictures reuse the chords of unchanged faces; a face the geometry cannot handle gets
  straight chords instead of hiding the whole picture. Tests:
  `InsertionPictureTest.chordsAreSmoothKeepAwayFromTheBoundaryAndStayOnTheCanvas` (no turn over 60
  degrees away from the ends, the old chords had 120 and more; at least 0.1 inradius off the
  boundary; inside the box), the crossing test now also on n4-intersecting-digongraphs.
- (4) `AppState.insertionAt`: the fraction along its arc of every point. The start point goes where
  the arc was right-clicked, a new point where its piece was clicked, kept inside the piece, 0.08
  of the arc (at most a quarter of the piece) off its neighbors; points never move afterwards.
  Tests: `CircleEditUiTest.pointsGoWhereClickedAndStayThere`, `CircleEditSessionTest`.
- (5) A click that is no move shows the info "Click a highlighted edge" (`AppState.missInsertion`).

### Decisions and open points (Claude's)

- Labels: the points follow the user's clicks, so they are not moved off the labels; a chord can
  still pass over a label. Left open.
- A thin face still gives an S-shaped chord when its ends are offset (both ends leave square).
- Rare leftovers (a fresh reviewer's random sessions over all bundled sets): in model 2 about 1 in
  800 chords has a corner of 45 to 65 degrees, and a chord between two points a fraction of a pixel
  apart may cut the boundary; model 1 (a sketch) has some needles next to touchings.

## 2026-12-04: Remove and insert a circle (GUI)

### Request (Manfred, via the coordinator, translated)

"Right-click on a circle -> remove; and a mode 'add pseudocircle' where you thread in a new
pseudocircle: start with right-click on an edge and choose 'Insert pseudocircle', then (at the start
of the circle you can continue in either of the two cells next to the edge, afterwards the direction
is determined) you choose an edge in the cell to continue; highlight them, maybe even breathing; only
show valid candidates; undo or so; lookahead whether threading is still possible at all."
Coordinator's breakdown: arc hit test for right-click and long press; arc menu "Circle i" with
"Insert pseudocircle here" and "Remove circle i" (disabled with a short reason); insert mode with the
partial curve in the new circle's color, the start point, breathing candidates, a bar with Undo step
(Backspace, Ctrl+Z) and Cancel (Esc); closing applies one undoable change; other edits disabled in
the mode, a load cancels it; the partial curve must not cross itself.

### Done

- `canvasTarget` (ArrangementCanvas.kt): right-click or long press hits, in this order, a model 1
  digon's touching point (10 px), an arc within 8 px but at most a third of the inradius of its
  thinner side (`Drawing.inradius`), else the face. So the inside of a thin face (e.g. a model 2
  digon) still opens the face menu. Left clicks are unchanged outside insert mode.
- Arc menu "Circle i": "Insert pseudocircle here" (highlights the arc), "Remove circle i"
  (highlights the circle; disabled with a second line "needs at least 2 circles" for n = 2, "would
  disconnect the arrangement" when `removeCircle` is null). `MenuNode` got `enabled` and `detail`.
- AppState: `removeCircle(c)` -> `changeRemovingCircle`; `insertion` (the `CircleInsertion`),
  `startInsertion(dart)`, `stepInsertion(move)` (a closing move applies `changeAddingCircle`, status
  "Inserted circle n+1"), `undoInsertionStep()`, `cancelInsertion()`. While inserting, `undo()` takes
  back a step, redo, flips, collapses, creates, Make outer face and Apply in the Encoding widget are
  refused with the note "Finish or cancel the new pseudocircle first"; a load
  and a set step end the mode (`restore`, `switchToSet`). Edit menu: Undo enabled by the insertion,
  Redo disabled.
- Insert mode on the canvas: a bar above the canvas (not over it, it would hide candidates; the canvas
  shrinks and refits unless zoomed): "Inserting a pseudocircle: click a highlighted edge [or the
  start point to close]", Undo step, Cancel. Keys: Esc cancels, Backspace and Ctrl+Z undo a step.
  Candidate arc pieces breathe in orange (alpha and width, 700 ms), the one under the mouse is
  stronger; the curve so far is drawn in the color of slot `slotsAfterAdd` (index n of n+1 in the
  other schemes), with a dot at its start and its end; when Close is offered, a breathing ring
  around the start point. A click within 12 px of the start point closes (it wins over the arc
  pieces next to it), else the nearest candidate piece within 12 px; a piece offered in both
  directions (at the start) is crossed from the side of the click. Right-click and long press open
  no menu in the mode.
- `InsertionPicture` (core): the points on an arc sit at `i/(m+1)` of its length; a chord in a
  bounded face is the straight chord of a disc mapped radially into the face around its center (the
  model 2 face vertex, the model 1 mean of its crossings; else `interiorPoint`), kept 15% off the
  boundary; in the outer face it goes around the drawing's center the shorter way, higher the more
  angle it spans. Chords whose ends do not interleave do not cross; adaptive steps where the boundary
  seen from the center jumps, then corner rounding. No sub-face accessor in `CircleInsertion` was
  needed. Tests: no two chords cross and no chord crosses an arc (model 2, random sessions on 2..6
  circles and samples of 4 and 5), every piece and the start point pick their move.
- Tests: CircleEditUiTest (real right-clicks and long press, remove + undo + colors, disabled
  reasons, a full session by clicks with one undo, Undo step / Backspace / Ctrl+Z / Esc / Cancel,
  blocked edits, load ends the mode), CircleEditSessionTest (random sessions with undo steps on 7
  examples up to n = 12, removes), RenderTest.insertModeInBothModels, InsertionPictureTest,
  HelpClaimsTest.circleMenuAndInsertMode.

### Decisions (Claude's, to be confirmed by Manfred)

- Hit priority and radii as above (8 px arc, 12 px pick in insert mode).
- The bar sits above the canvas, not over it.
- Changing the model or the layout settings keeps insert mode (the picture follows the new drawing).
- Model 1: the two arcs of a digon are drawn on top of each other, so a click there picks one of
  them; a chord through a model 1 digon is a straight line.
- A long press in insert mode opens no menu; its release counts as a click.
- Welcome and About are unchanged (they name the flips only).

## 2026-12-04: Remove and insert a circle (core)

### Request (Manfred, via the coordinator)

Core only, no UI yet.
- Remove circle c: the rest, other circles in their order (index > c moves down by one), null if not
  connected or fewer than 2 circles (the model needs at least 2).
- Insert a new circle by threading it: start on an edge (arc between two consecutive crossings), go
  into either face of it, then pick in the current face the next edge to cross, until the curve comes
  back to the start point from the other side. The curve is simple, never passes through a crossing
  and crosses every circle 0 or 2 times. The new circle gets index n. Undo, and a lookahead: only
  moves after which the curve can still be closed are offered.

### Done

- `Arrangement.removeCircle(c)` (`CircleEdit.kt`).
- `CircleInsertion` (`CircleInsertion.kt`), immutable states: `CircleInsertion.start(arr, dart)`,
  `candidates`, `step(move)`, `undo()` / `previous`, `isClosed`, `result()`, `points`, `pointsOn(dart)`,
  `crossings(c)`, `currentFaces`, `CircleInsertion.isPossibleFrom(arr, dart)`.
- Moves: `InsertionMove.Cross(dart, part, circle)` crosses part `part` of the edge of `dart` (a dart of
  the original arrangement) from the face right of `dart` to its left; parts are the pieces of the edge
  between points of the new curve, counted along `dart` (`pointsOn(dart)`). `InsertionMove.Close`
  closes at the start point P.
- The curve so far lives in a planar map: the arrangement's darts plus, per crossing, a split of the
  crossed edge part and a chord through the face. So a re-entered face is already split, and the moves
  are exactly the circle parts on the boundary of the current part of the face (chords are never
  offered, nor circles crossed twice). P's free corner (the side the curve did not start into) is
  tracked; Close is offered when it is on the current part.
- Result: the new circle's list is the curve's points in travel order; each crossed circle gets the
  new entry on the crossed edge, in order along the edge. Orientation is the direction of travel.

### Lookahead (exact)

A completion is a walk through the faces of the map from the current face T to the face Z of P's free
corner. A walk visiting a face twice can be shortcut: the loop is closed, so it crosses every circle an
even number of times, and dropping it keeps parities and lowers counts. So the curve can be closed iff
some walk T -> Z crosses every circle c at most `2 - crossings(c)` times; a walk through distinct faces
is a simple curve. The search runs over states (face, S), S the circles crossed twice by the walk;
every other circle's count is its side parity against T. A state with a subset S at the same face
dominates; states go by increasing |S|, dominated ones are dropped. Bound: above 200000 stored states
(`SEARCH_LIMIT`) the search answers "possible", the move is offered and might strand the curve. In all
tests and measurements the bound was never hit; the largest search stored about one state per face
(1764 states, 1724 faces for n = 42).

### Decisions and findings (Claude's)

- An insertion is possible from every edge: crossing the start edge again next to P and closing gives
  a lens (the new circle crosses only that circle). So `isPossibleFrom` is always true; it exists for
  the menu anyway.
- At the start both faces of the edge are offered; the first move fixes the side.
- Tests: inserting into all arrangements of 2, 3, 4 circles gives exactly the 3, 21, 984 connected
  arrangements of 3, 4, 5 circles (bundled lists), up to isomorphism (56, 2828 threadings for 2, 3).
  The lookahead equals a brute-force search on all states for 3 circles and samples of 4.
- Timing (JVM, random walks on the bundled n = 16..42 arrangements, also greedy long walks): a
  candidates query takes 0 to 1 ms typically, at most 12 ms.

## 2026-12-04: Color scheme Incremental, the new default

Manfred's decisions (via the coordinator):
- New scheme "Incremental" (`ColorScheme.INCREMENTAL`), the default when no pref is stored; Standard,
  rainbow and rainbow2 stay. Stored pref values (`STANDARD`, `RAINBOW`, `RAINBOW2`) are unchanged.
- Every circle has a color slot s; its hue is `25 + 360 * vdc(s)` degrees, vdc the van der Corput
  (bit-reversed) sequence 0, 1/2, 1/4, 3/4, 1/8, ...; OKLCH lightness 0.60 and chroma 0.16 as rainbow.
  Independent of n (`vanDerCorput`, `incrementalColor` in `ColorPalettes.kt`).
- Slots are stable per circle (`AppState.circleSlots`, part of the undo history). A load gives 0..n-1.
  Removing circle i frees its slot, the others keep theirs; an added circle (new last index) takes the
  smallest free slot (`slotsAfterRemove`, `slotsAfterAdd` in `CircleSlots.kt`; AppState hooks
  `changeRemovingCircle`, `changeAddingCircle` for the coming add/remove action).
- Canvas curves and numbers, the graph views' vertices and Export SVG use the slot; the other schemes
  are unchanged.

Decisions (Claude's, to be confirmed by Manfred):
- Flip, digon collapse and digon create keep the slots. An applied text (Encoding widget) keeps them
  if n stays, else 0..n-1.
- Members of a set keep their slots while another member is shown, as their edits; a fresh load or
  set load resets to 0..n-1. No UI action relabels, reorders or mirrors circles, so no slot permutation.
- Incremental is the first entry of the Color scheme dropdown.

## 2026-11-30: American spelling

Manfred: "amerikanisch passt". American spelling everywhere (color, center, gray, neighbor, labeled,
canceled, catalog, -ize) in UI strings, help, errors, comments, tests, identifiers and docs; the
bundled group title is now "Triangle-saturated arrangements and colorings". Kept: JSON keys
(`"crossingColors"` was already American), link titles of the website and papers, file names in
`scripts/probe/`, and the historical `.colours` files of the import pipeline.

## 2026-11-30: Help structure and text sweep, same as PoCoView

Request (Manfred, via the coordinator): one common help pattern for ArrView and PoCoView: General, the
domain page(s), Widgets, Formats, Keyboard shortcuts. ArrView keeps its pages (General, Visualization,
Widgets, Formats, Keyboard shortcuts). Fix clear errors; prefer clauses where they explain better than
parentheses, keep the justified ones (Manfred's clarification: parentheses are not banned); correct the
Welcome text, since a digon click is not a flip and creating a digon was missing.

Decisions:
- Welcome: "Change an arrangement by clicking faces: flip a triangle, collapse or create a digon, and
  explore and visualize its combinatorial properties." About: "... by triangle flips, digon collapses
  and digon creates."
- "An open supergroup or group says what it is" was false for Combinatorial properties, Constructions and
  the Non-circularizable groups: they got one-line descriptions in `composeApp/examples/index.json`
  (hand-written, not generated by import_examples.py). HelpClaimsTest checks every node has one.
- Example entries are "entries", not "sets" (in PoCoView "set" means a point set).
- References to other pages are always "Help > X" (also "Help > About ArrView").
- PageUp and PageDown are two shortcut lines, as in PoCoView.
- Widgets page explains the View menu's Layout (auto, portrait, landscape) and says the Settings
  widget's Layout group is about the drawing only.
- Formats page lists the extensions Open file accepts (from `LOAD_EXTENSIONS`); "plain sparse6 lines,
  model 1 or model 2".
- Parenthesized asides in the Help pages and figure captions rewritten as clauses. Kept: the
  citation years, the quoted list format of the graph views ("possible digon creates (3): 1 3 (x2)")
  and "(modified)" in the version line. The About source line reads "The code is open source, MIT license: github.com/...", as in
  PoCoView.
- As PoCoView: menu items are written with their dots ("Save file..."), "-ize" spelling (visualize;
  color/center follow in a separate sweep over all apps), and HelpClaimsTest.plainText checks every
  Help page, Welcome and About: ASCII only, no "....".
- From the fresh review: default outer face is "of those the one with the most sides" (Symmetry.kt),
  not the largest; triangle clicks open a menu also when the triple has several triangle faces; the
  intersection graph's menu lists the ways by face; model 2 works for every connected arrangement;
  pseudocircles are simple closed curves; the model 1 dialogs say "at least 3 circles" (n = 2 is
  intersecting but has no model 1). index.json: Database is all arrangements of each class,
  min-triangles is digon-free intersecting, the colorings group names Koester's arrangement, which is
  not triangle-saturated, "n = 5, connected" instead of "n = 5 (connected, intersecting)", "face" not
  "cell".

## 2026-11-30: About layout, same in all apps

Request (Manfred): a more general description that says it is written in Kotlin; "the code is
open source" with the GitHub link; "Related links"; the feedback box at the very bottom of every
About. Confirmed order: description, "The code is open source (MIT): github.com/...", Related
links (and Literature in ArrView), Terms & privacy (web), Version information, License texts,
feedback box.

## 2026-11-30: Version information collapsed

Request (Manfred, about ktoy, applied to all apps alike): the commit/build line between Terms &
privacy and the license texts looked odd. It is now a TextButton "Version information" / "Hide version
information" in the About dialog, collapsed by default, showing "Commit:", "Committed:" and "Built:"
lines.

## 2026-11-28: Families (generated constructions)

### Request (Manfred, via the coordinator)

Add the construction of digon-free intersecting arrangements of n pseudocircles with exactly
⌈4n/3⌉ triangles (Felsner, Roch, Scheucher, https://arxiv.org/abs/2208.12110, Theorem 4, n ≥ 6),
ported from the Lean proof in lean-proofs (`CombinatorialGeometry/Pca/TriMin/`, theorem
`Pca.Arrangement.trimin`), not a different construction. No static files: in-app generators for any
n, for this construction AND Füredi–Palásti. The Examples dialog gets an n input for families,
uniform with PoCoView (Examples → Families, `core/Families.kt`); port that pattern. The largest n is
what the app draws without problems, stated here. All n, duplicates with bundled examples are fine.
Füredi–Palásti must reproduce the bundled files n = 6, 12, ..., 42 up to isomorphism. Keep the
bundled examples unless removing them is clearly part of the replacement. List the other bundled
families that are parametric constructions (to convert later, after Manfred's answer).

### Done

- `core/Families.kt`: `ArrangementFamily` (PoCoView's `PointSetFamily` with `minN`, `maxN`, an
  arrangement name instead of a point count), `FAMILIES = [FurediPalastiFamily, MinTrianglesFamily]`.
- `MinTrianglesFamily` (n = 6..42, "Digon-free, ⌈4n/3⌉ triangles"): the dart model of the Lean proof
  1:1: `two` (Base.lean), Krupp = `Dbl.walk` at dart 0, `InsWalk.ins` (`s4 = [3, 2, 0, 1]`), one
  round = the walks `t2N`, `t3N`, `t4N` with twists (s3, s4, s1) = (0, 1, 2) and then
  (2, s1 + 3 - s4, K0 + 4 + s3 - s4); n = 6 + 3k + r is the state after k + 1 rounds (the first gives
  N_6^Δ), plus the first r curves of the next round (`realizable_ceil`). Converted to sequences by
  walking each curve straight; sign + where the rotation turns from the curve forward to the other
  curve forward (the mirror would be the same arrangement).
- `FurediPalastiFamily` (n = 3..42): Example 1 of Füredi–Palásti (1984), the lines
  L((2i + 1)π/n), L(α) through P(α) and P(π - 2α) on the unit circle (the tangent when they
  coincide); simple for every n by their Lemma. Each line is a great circle on the sphere
  (crossings ±(N_i × N_j), ordered by angle), so p3 is twice their Table 1: 2n(n - 3)/3 for
  n ≡ 0 (mod 6). n = 3, 4: 8 triangles (Krupp; outside the table).
- Upper limit 42 for both: the largest bundled example (Füredi–Palásti n = 42) draws in about 2 s
  on the JVM; n = 60 takes 4 to 6 s (model 1 and 2) and the center of the drawing is a tangle.
- Examples dialog: a top-level node "Families" after the supergroups, as in PoCoView, with the
  intro "Constructions, generated for the n you choose."; a family is a radio leaf, selected it shows
  its description, "n =" with the compact number field and − / + (like the member chooser), then its
  references. A number out of range shows "minN to maxN" and disables Load (as the member chooser).
  Default n = 12. Load gives the name `n<N>-<class>-<family id>` (e.g. `n13-digonfree-min-triangles`).
  The selection is now `ExampleChoice` (`Single(set)` or `Family(family)`, as PoCoView);
  collapsing Families clears a family selection. Help (General) mentions Families.
- Tests: `FamiliesTest` (every n of both: n curves, intersecting, no digon, p3 = ⌈4n/3⌉ resp. Table 1, Füredi–Palásti great;
  Füredi–Palásti isomorphic to all seven bundled files; n = 6 is the start example N_6^Δ;
  n out of range refused), `ExamplesDialogUiTest` (both families load by clicks at minN and maxN,
  bad n disables Load, − / +, n kept, collapsing clears), `RenderTest.familiesAtTheirSmallestAndLargestN`
  (screenshots at minN and maxN, both models, and the dialog with Families open).
- Kept: the bundled Füredi–Palásti group (n = 6, 12, ..., 42) under Constructions; the family
  reproduces it, so removing it is Manfred's call.

### Other bundled groups (for Manfred)

No other bundled group holds instances of a parametric construction: Database, Minimum and Maximum
number of triangles, Maximum number of digons and Digongraphs are complete lists or computer searches,
Non-circularizable and the triangle-saturated colorings are single named arrangements. Related
constructions from the literature that could become families: Grünbaum's 2n - 2 digons (the bound
of Maximum number of digons) and Grünbaum's 2n - 4 triangles.

## 2026-11-26: Links belong to the example sets

### Request (Manfred, via the coordinator)

Keep the grouping of the Examples dialog. Sources (links) belong to the individual sets, not to groups
or supergroups: e.g. the maxima of triangles for n = 8, 9, 10 are new data and not on the
pseudocircles website, so they must not carry the website link. Several links per set are fine. In an
opened set: description and parameters first (n, count, member chooser), the links last ("wenn ich
zuerst lese wer es gemacht hat und dann sehe dass mich die eigenschaft nicht interessiert ist
gatsch"). As in RotSysView: supergroups and groups keep only their descriptions, every set file has
its own links; details order description, n and count, chooser, links, then the "Data:" line.

### Done

- `index.json`: no `links` on supergroups and groups any more; the loader refuses them
  (`Examples.checkNoLinks`), `ExampleSupergroup` and `ExampleGroup` have no links.
- The set files already had their own links, chosen by provenance (DEVELOPMENT.md). Of the group
  links only two were missing in their sets and were moved down: the Füredi–Palásti paper into the
  seven Füredi–Palásti sets, On Digons and Triangles (cited by the website's digongraphs page, which
  holds the data) into the six digongraph sets. All other group and supergroup links were already on
  exactly the sets they apply to; the n = 8 (with digons), 9, 10 maxima, Koester's arrangement, the
  every-triangle-Krupp one and the non-Pappus one have no website link (not on the website).
- The dialog shows every link of the selected set (no more leaving out what a group shows), after the
  member chooser and before "Data:". `ExamplesDialogUiTest.setDetailsShowWhatItIsBeforeItsLinks`
  checks the order on screen; `ExamplesTest` checks that every set has a link and none twice.
- Kept: the top line "Most of the data is from the pseudocircles website" of the dialog.
- `import_examples.py` keeps a file's metadata (links included), so a rerun gives the same files; the
  one-off move is `scripts/probe/move_group_links.py` (writes with the importer's `example_json`).

### Open question

- The n = 8, 9, 10 maxima of triangles keep the paper Triangles and Drawings (decided 2026-11-24). They
  are new data from a computer search; is that paper the right source for them, or is there a newer
  one?

## 2026-11-24: Terms & privacy note (web)

Request (Manfred, relayed by turingmachine-ef): every GitHub Pages site gets the approved "Terms &
privacy" text, word for word the "Draft" section of misc/turingmachine/doc/privacy-github-pages.md,
with the "(Compose sites only)" paragraph but without that label. It goes in the About dialog, web
build only, as in ktoy. "Please let me know" points to the feedback e-mail.

Decisions:
- `ui/TermsPrivacy.kt`, the same in ArrView, PoCoView and RotSysView: heading "Terms & privacy",
  then "Privacy" (4 paragraphs) and "Terms" (1 paragraph, the draft's two lines joined, because
  "please let me know" is a link in it). Shown after the project links, before the build line.
- "privacy statement" links to GitHub's privacy statement, as in the draft; "please let me know"
  opens the same mailto as the feedback box.
- The CSP line in index.html stays (see DEVELOPMENT.md, "No third-party requests").
- Later the same day (Manfred): collapsed by default like the license texts, a TextButton
  "Terms & privacy" / "Hide terms & privacy" in place of the heading.

## 2026-11-24: Maximum number of digons

### Request (Manfred, via the coordinator)

New group "Maximum number of digons" in Combinatorial properties, after Maximum number of triangles
and before Digongraphs: all simple intersecting arrangements of n = 4..7 pseudocircles with the
maximum p_2 = 2n - 2 of digons (Grünbaum's conjecture, proved by Ackerman, Damásdi, Keszegh,
Pinchasi, Raffay, SoCG 2025, https://doi.org/10.4230/LIPIcs.SoCG.2025.2). Data:
`pca/data/maxdigons/n{n}_p2eq{2n-2}.txt`. n = 7 only if it adds at most about 1 MB.

### Done

- Group `max-digons` with the paper as its link; files `maxdigons/all{n}_{2n-2}_digons.json`
  (`n<N>-intersecting-<2n-2>-digons`, "n = 7, 12 digons (maximum)", "All intersecting arrangements of
  7 pseudocircles with the maximum of 12 digons."), written by `scripts/import_examples.py`
  (`PCA_SEQUENCES`, one arrangement per line; all other files unchanged). Sizes 1, 1, 13, 1743.
- n = 7 added: its file is 574 KB (34 KB gzipped); the bundled examples grow from about 0.73 MB to 1.31 MB.
- Tests: sizes, digon count 2n - 2 and intersecting for every member, and for n = 4, 5 the sets are
  exactly the members of `n<N>-intersecting-all` with the most digons (which is 2n - 2).
- Interpretation: the n = 4, 5 sets (one arrangement each) also say "All ...", as the max-triangles
  n = 5 one with 13 triangles.

## 2026-11-24: Examples in supergroups

### Request (Manfred, via the coordinator; the same in PoCoView and RotSysView)

Restructure the examples into a two-level tree of supergroups and groups, uniform with PoCoView
(bab3601) and RotSysView (9d12683). The database after Table 1 of Felsner, Scheucher, "Arrangements
of Pseudocircles: On Circularizability" (https://arxiv.org/abs/1712.02149), with the connected
digon-free arrangements n = 3..5 as a new group (Table 1: 1, 3, 30). Examples may appear in several
groups.

### Tree

- Database (links: the website's database page, On Circularizability): Great pseudocircles
  (n = 3..8), Intersecting, digon-free (3..6), Intersecting (2..5), Connected, digon-free (3..5, new),
  Connected (3..5).
- Combinatorial properties: Minimum number of triangles, Maximum number of triangles, Digongraphs
  (Maximum number of digons follows later: one more group in `index.json`).
- Non-circularizable (links: No more circle representations, On Circularizability): n = 5 (connected,
  intersecting) with the four N_5; n = 6, digon-free intersecting (no. 1 = N_6^Delta, 2, 3); n = 6,
  intersecting with digons (every-triangle-Krupp, Edelsbrunner–Ramos, symmetry 6 no. 2, 3); n = 6,
  connected digon-free (symmetry 24, 8 no. 1, 8 no. 2, 4 no. 1, 4 no. 2; the file `..._sym8_2` is
  no. 1); n = 9, great (non-Pappus).
- Constructions: Füredi–Palásti, Triangle-saturated arrangements and colorings.

### Schema

PoCoView's `index.json`: `{"supergroups": [{id, title, description?, links?, groups: [{id, title,
description?, links?, files}]}], "links"?}`. Supergroup ids unique, group ids unique among all
groups, not only within their supergroup (`Examples.group(id)` looks a group up by its id alone); the
loader rejects duplicates and files that are not bundled. Kept group ids: min-triangles, max-triangles, digon-graphs,
furedi-palasti, colorings; new: great, intersecting-digonfree, intersecting, connected-digonfree,
connected, nonr-5, nonr-6-digonfree, nonr-6-intersecting, nonr-6-connected, nonr-9-great; supergroups
database, combinatorial, non-circularizable, constructions. Details in DEVELOPMENT.md.

### UI decisions (uniform for the three apps)

- Two-level tree: supergroup headers at depth 0, groups at depth 1, sets at depth 2, 16 dp per level.
- Supergroup header: drawn arrow, SemiBold, titleLarge, title only; when open its description
  (bodySmall) and links, then its groups.
- Group header: bodyLarge SemiBold, title only, no count (795b004); when open its description and its
  links, unless their URLs are exactly the supergroup's (compared as sets of URLs), then its sets. A
  set shows only the links whose URL its group and supergroup do not show already.
- Leaves unchanged: label, plus " (size)" for more than one member.
- Everything collapsed at first; open nodes, selection and scroll position kept while the app runs.
  Collapsing the supergroup or group that holds the selection clears it (Load disabled); collapsing
  others keeps it.

### Decisions and interpretations

- Links: on the supergroup when all its groups share them (Database, Non-circularizable); Combinatorial
  properties and Constructions have none, their groups keep their own. A group's links never repeat
  its supergroup's (`ExamplesTest`); a set shows only links its group and supergroup do not show.
- Descriptions are optional. Database groups got one short definition each; the Non-circularizable
  groups none (the title says it); Combinatorial properties and Constructions none.
- Group titles are the tree's names: "Füredi–Palásti" (was "Füredi–Palásti construction"). The
  supergroup is "Non-circularizable" (was the group "Non-circularizable arrangements"). The ranges
  n = 3-8 etc. are not in the titles (the leaves say n).
- A file's `"group"` key now names a group or supergroup that lists it: database files keep
  "Database", the non-circularizable ones say "Non-circularizable", Füredi–Palásti "Füredi–Palásti".
- A file in several groups is one leaf per group (its own selection); `Examples.sets` has each file once.
- Connected, digon-free: `connected/all{3,4,5}_digonfree.json` (`n<N>-connected-digonfree-all`),
  the digon-free lines of the connected files, written by `scripts/import_examples.py`
  (`DIGON_FREE_MEMBERS`). Sizes 1, 3, 30 as in Table 1; `subclassesAgree` checks they are exactly the
  digon-free connected ones.
- `doc/img/examples.png` is RenderTest's `dialog-examples-tree.png` (every supergroup open).

## 2026-11-24: Examples cleanup

### Request (Manfred, via the coordinator)

Fixes to the example catalog from a critical review (texts, labels, links, Koester's file name).

### Done

- Triangle-saturated means every edge lies on exactly one triangle (Chiu et al.), not every crossing
  on a triangle: group description fixed; `triangleSaturatedColoringsAreProper` checks the edge
  property, `koesterHasSevenCirclesAndOneNonCrossingPair` that Koester's has 5 edges on no triangle.
- Labels "n = N, <class>, <what>" in Non-circularizable and the colorings ("n = 5, connected,
  no. 2", "n = 9, great, non-Pappus", "n = 16, great, Simmons"). The website's "additional" files
  are named by symmetry as in the circularizability paper (N_6^{i6:k}, N_6^{c4:k}, N_6^{c8:k},
  N_6^{c24}): "n = 6, intersecting, symmetry 6, no. 2", "n = 6, connected digon-free, sym. 8,
  no. 1" (45-character limit). The paper's figure files carry the website's names, and the paper
  shows N_6^{c8:1} in `misc_con6_sym8_2` and N_6^{c8:2} in `misc_con6_sym8_1` (checked by the
  non-crossing pairs in the figures and the data: 1 and 2), so `n6_connected_digonfree_sym8_2` is
  "sym. 8, no. 1" and `..._sym8_1` is "no. 2". Order unchanged.
- Descriptions: maxima for n = 5, 6, 7 ("with the maximum of ..."; n = 7: all three digon-free);
  n = 8 minimum (the first below Grünbaum's 2n - 4, Triangles and Drawings Sec. 2); N_5^2 (Linhart
  and Ortner 2005); non-Pappus (the only non-circularizable one up to 9 great pseudocircles);
  every-triangle-Krupp (the other one besides N_6^2, which now says so too); the 6-circle minimum
  and N_6^Delta point to each other; n = 6 great no. 1 has the maximum 20 triangles.
- Füredi–Palásti group: 2n(n-3)/3 triangles, great pseudocircles doubled from the line
  arrangements; link to the Füredi–Palásti paper. Digongraphs: link to On Digons and Triangles.
  Koester: link to Koester's paper.
- Links: great/* carry the database page like the other database sets; the n = 8, 9, 10 maxima
  from the computer search carry the Triangles and Drawings paper (no website page).
- Spelling: the app says "colour", so the group title is now "Triangle-saturated arrangements
  and colourings" (link titles keep the website's and paper's spelling).
- `colorings/n8_koester.json` is now `n7_koester.json` (explicit stem in `import_examples.py`).

## 2026-11-21: Fixes from the manual walkthrough

### Request (Manfred)

"ja bitte" to the list of issues found while writing the manual; item 9 for consistency with PoCoView;
items 10 and 11 ("jo"), also in PoCoView and RotSysView.

### Done

1. Example groups are ordered by n: "Maximum number of triangles" had n = 8, 38 after n = 9, 48;
   "Triangle-saturated ..." had Koester (n = 7) last. The database stays ordered by class, then n.
   `ExampleCatalogTest.groupsAreOrderedByN`.
2. "n = 5, 13 triangles, with digons", triple 2 4 5: not a bug. It is drawn, but each of its sides is
   also a side of another triple (2-4 of 1 2 4, 4-5 of 1 4 5, 2-5 of 2 3 5), so it only shows as a
   darker fill; pointing at the list entry outlines it.
3. Opening or closing any dialog (also the model 1 / model 2 notices, "Save changes?", the sets
   notice and the error dialog) clears the canvas hover (and the outer face's "!"). Not reproduced in
   headless Chrome or the JVM (a dialog opening already sent the canvas an Exit there); the clear on
   close covers a hover left over while a dialog is open. `CanvasInteractionUiTest.aDialogClearsTheHover`.
4. The model 1 editor of the Encoding widget is hidden while the arrangement is not intersecting (the
   note stays), as model 1 elsewhere (drawing falls back to model 2, Export disables the chip).
5. "Don't show again" in every dialog (was "Do not show again" in the model dialogs).
6. Links: https://scheucher.dev/ArrView/ (README, user guide, DEVELOPMENT.md, deploy script).
7. Help General: "The Edit menu has Undo and Redo; Make outer face can be undone like a flip."
8. Help Visualization: the dual and primal-dual figures draw the outer cell's vertex outside the
   drawing, with its edges routed around it without crossings (each on its own circle, the farther
   from the vertex the larger), instead of stubs. Captions say so. `HelpFiguresTest`.
9. Examples dialog: collapsing the group that holds the selection clears it, so Load is off;
   collapsing another group keeps it (PoCoView's `ExamplesState.toggle` / `treeKeys`).
   `ExamplesDialogUiTest.collapsingTheSelectionsGroupDisablesLoad`.
10. Desktop save (Save file and Export SVG): an existing file is replaced only after "<name> already
    exists. Replace it?" (Yes / No); No shows the file chooser again (`chooseSaveFile`, `SaveFileTest`).
11. Menu items that open a dialog end in "...": Export SVG..., the Help pages (General..., ...) and
    About ArrView... (as in RotSysView); Help, user guide and tests follow.

### Claude's choices

- 4: a model 1 edit made while intersecting is kept but hidden, does not count as unsaved while hidden,
  and comes back when the arrangement is intersecting again (undo, but also any other change to an
  intersecting arrangement, e.g. an applied sequences edit). Load and set switches drop it without
  "Save changes?". Dropping it as soon as it is hidden would lose the typed text. Confirm?
- 8: the outer vertex sits in the widest angular gap between the outer arcs; edges have rounded corners.

## 2026-11-21: Keyboard shortcuts, line width 5 px

### Request (Manfred)

"shortcuts vlt bei allen? ctrl+z undo und so standard zeugs? ctrl s speichern" (all apps, done
first in RotSysView) and "denk bei arrview sind auch 5 px default, oder sollten zumindest sein".

### Decisions

- Ctrl+O = Arrangement > Open file... (with the unsaved-changes question, as the menu), Ctrl+S =
  Save file...; Cmd works like Ctrl. Both also work while a text field has focus, so the browser
  does not open its own Open or Save page. Ctrl+Z, Ctrl+Shift+Z, Ctrl+Y existed.
- Menu entries show their key on the right (Ctrl+O, Ctrl+S, Ctrl+Z, Ctrl+Shift+Z, 0, +, −).
- Ported literally from RotSysView (FileKeys / handleFileKey in App.kt, MenuItem(shortcut)).
- Line width default 5 px (was 4).

## 2026-11-20: SVG export

### Request (Manfred)

After "Export SVG does not draw the crossing colors": "jo mach bitte svg export sinnvoll".
Read as: the SVG shows the drawing as the canvas shows it, without UI marks (hover, highlights, "!").

### Decisions

- Export SVG draws the colored crossings as the canvas does (disc radius 5 on a black rim of
  radius 6.5, same positions via `coloredCrossings`), while they are shown (unedited member).
- Compared canvas and SVG: faces, curves (scheme, line width), model, outer face, touching points
  and labels already matched; the crossing colors were the only drawing difference. There is no
  other picture export (no Ipe); the Export dialog's text formats (sequences, sparse6) carry no
  colors, Save file does (`"crossingColors"`).
- `ExportTest.svgShowsTheCrossingColors`: the 6 colored examples, one disc per crossing in its color.

## 2026-11-20: Refit on resize, sequences (i), examples as JSON, colored crossings

### Request (Manfred)

Refit on resize "sounds reasonable"; the sequences (i) text: yes (sign from the circles'
orientation, +j: circle j crosses circle i from the right of i to its left); colors only for the 6
colored examples, compare PoCoView's colored point sets; "json should become standard ... every
arrangement a json string, analogous to PoCoView with metadata, the json string is just one
attribute, maybe there are more".

### Decisions

1. Refit on resize, PoCoView's semantics (its commit 08889e1): every canvas size change (window,
   widget opened or closed, divider, portrait) refits the drawing, unless the user zoomed or panned
   since the last fit (wheel, pinch, two-finger pan, dragging, +/- keys, View zoom; all through
   `ViewTransform.zoomAt` / `pan`); then the view keeps its center. Every fit turns it back on: Fit
   (menu, Home, 0), loading (example, file, Import), switching set members, and Apply in the
   Encoding widget, which now fits like PoCoView's Apply. Flips, collapses, creates, undo and redo
   never count and never refit. `RefitOnResizeUiTest`.
2. Sequences (i): "List i gives the crossings along circle i in its orientation. +j: circle j
   crosses circle i from the right of i to its left; -j: the other way." (Confirms the open point of
   2026-11-19.)
3. Examples as JSON (PoCoView's example format): `composeApp/examples/index.json` lists the groups
   (id, title, description, links, files); one JSON file per set, metadata first (name, n, group,
   label, description, links, source), then the data. The encoding is one attribute: `"mod1s6"`,
   `"mod2s6"` (sparse6 strings as on the website) or `"sequences"`; a set with several arrangements
   has `"arrangements": [{"mod1s6": ...}, ...]`, one object per line. The catalog moved from
   `Examples.kt` into these files. Folders and file stems stay (`connected/all5.json`,
   `colorings/n6_triangle_sat_no2.json`, ...).
   `scripts/import_examples.py` rewrites the data and keeps the metadata of each file; it
   reproduces the converted files byte for byte.
4. App files: Save writes `{"name", "n", "sequences"}` (plus `"crossingColors"`), a set as the
   example files do. Open file and Import read that, `"mod1s6"` / `"mod2s6"` instead of
   `"sequences"`, one JSON object per line (PoCoView's set format), the older JSON list, and all
   plain formats as before. Other keys are ignored; a wrong `"n"` is an error.
5. Colored crossings: `"crossingColors"`, one color word per entry of the sequences, PoCoView's
   tokens R, G, B with PoCoView's colors (`tokenColor`; other words draw nothing). Only the 6
   triangle-saturated examples have them. They are drawn while the shown member is as loaded (an
   edit removes them, undo brings them back), also for files and imports that carry them. No
   toggle, as PoCoView has none for colored point sets.

### Claude's choices

- Singletons are flat objects (as PoCoView's examples), sets wrap the members in `"arrangements"`
  instead of PoCoView's one object per line, so the set's metadata is not repeated per member.
- Link titles carry the kind ("Website: ...", "Paper: ..."); a set shows only links its group
  does not show.
- `"crossingColors"` (not `"colors"`, which is PoCoView's number of colors).

### Decided later

- Set-level metadata (members of large sets carry only their encoding) is fine. Manfred: "so wie
  dus für sinnvoll empfindest passt scho".
- RotSysView gets the whole outer-face handling too (Manfred: "glaub rotsysview braucht auch das
  ganze outer face zeugs jo"); handed to the RotSysView session.

### Open questions

- File names keep the old stems (`colorings/n8_koester.json` holds `n7-connected-koester`); PoCoView
  names files after the example. Rename? Done 2026-11-24: `colorings/n7_koester.json`.
- PoCoView's `"reference"` and `"colors"` (count) keys are not used. Add `"colors": 3` to the
  colored files?
- Export SVG does not draw the crossing colors (it did not before either). Done, see "SVG export".

## 2026-11-20: Maximum triangles for n = 8 and 9

### Request (Manfred)

"gib das 9er bitte bei arrview in die examples dazu, das 8er müsst eh scho drin sein" (add the n = 9
maximum to the examples; the n = 8 one was thought to be in already, but it was not, so both were added).

### Done

- Group "Maximum number of triangles", after the website's sets: `n8-intersecting-38-triangles`
  ("n = 8, 38 triangles, with digons", the unique intersecting arrangement of 8 pseudocircles with
  the maximum number 38 of triangles) and `n9-digonfree-50-triangles` ("n = 9, 50 triangles", the
  unique one of 9 with 50, digon-free), both by computer search. Data: `pca/data/maxtri/n8_p3eq38.txt`
  and `n9_p3eq50.txt`, copied as `maxtriangles/max8_digon_38_triangles.seq` and
  `max9_df_50_triangles.seq` (also by `scripts/import_examples.py`). Not on the website: no page,
  no paper of their own.
- `n10-digonfree-61-triangles` ("n = 10, 61 triangles"): an arrangement of 10 pseudocircles with the
  maximum 61 (complete search for p_3 >= 62 found none, 2026-11-21); not known whether it is unique,
  hence `some10_`. Data: `pca/data/maxtri/n10_p3ge61_partial.txt`, copied as
  `maxtriangles/some10_df_61_triangles.json` by `scripts/import_examples.py`.
- The group description now says the website's examples for n = 8, 9 are digon-free and not the
  maximum; the website's sets `some8_df_37` and `some9_df_48` no longer say "(maybe the maximum)".
- `ExampleCatalogTest` checks 38 triangles with a digon, 50 and 61 triangles digon-free, and that the
  website's n = 8, 9 sets stay below.

## 2026-11-19: UI overhaul

### Request (Manfred)

UI as slim as possible but understandable. Model 2 is the default and is chosen only in Settings;
model 1 is legacy and asks first; widgets renamed and merged; explanations into (i) popovers; a Help
page on the three graphs; a limit of open widgets; PoCoView's notice for files with several
arrangements; a note instead of a crash when the browser has no WebGL.

### Decisions (as implemented)

1. Model 2 is the default (`AppState.preferredModel`, Reset). The toolbar's "Drawing: Model 1 /
   Model 2" chips and the View menu's model items are gone. Settings, Layout: dropdown
   "Visualization" with "Model 2: primal-dual graph" and "Model 1: primal graph (legacy)"
   (`DrawModel.option`); the (i) next to it opens Help > Visualization. The toolbar label "Widgets"
   stays (removed 2026-12-08, see that entry).
2. Choosing model 1 (`AppState.chooseModel`): dialog "Model 1", "Model 1 is the legacy view. It can
   only show intersecting arrangements.", "Do not show again", OK / Cancel; OK switches. Not
   intersecting (`hasModel1` false: some pair does not cross, or n = 2): the dialog always shows,
   "Model 1 can only show intersecting arrangements. This arrangement is not intersecting.", only OK,
   model 2 stays. Arrangements with digons are intersecting and allowed.
3. Whenever model 1 is chosen and the next arrangement has no model 1 (digon collapse, load, import,
   open file, example, set step, undo, redo, applied text): dialog "The arrangement is no longer
   intersecting. Switching to model 2." with "Do not show again" and OK; the change waits for OK,
   then model 2 is chosen (stays chosen, also after undo) and the change is done; suppressed:
   silently. Both flags are stored with the other settings (`model1Confirm`, `model1Fallback`, "off"
   once ticked; localStorage on the web, Java preferences on the desktop).
4. Widgets "Triangle hypergraph" -> "Triangles", "Intersection graph" -> "Intersections" (chips,
   titles, View menu, Help, user guide, tests; `Widget.TRIANGLES`, `Widget.INTERSECTIONS`). Stored ids
   of the old names still open the new widgets.
5. "Sequences" merged into "Encoding": sequences, then model 1 sparse6, then model 2 sparse6, each
   heading with an (i) (`SEQUENCES_INFO`, `MODEL1_INFO`, `MODEL2_INFO`), checked against the code and
   the website's information page (see "Decisions to confirm").
6. Help page "Visualization" (Help menu after General, and the (i) of Visualization): the primal,
   dual and primal-dual graph, each a figure drawn in the app (`HelpFigures.kt`: the start example
   n6-digonfree-nonr-8-triangles in model 2 with faint curves and the graph on top: primal = crossings
   and arcs; dual = a dot per cell, an edge through every arc between its two cells; primal-dual =
   crossing (black), arc (green) and cell (blue) vertices with their incidence edges), then one
   paragraph each on model 1, model 2 and the iteration, then the two Felsner-Scheucher papers and the
   website's information page.
7. Settings: the Layout note is an (i) after the heading (`LAYOUT_INFO`: two sentences and the
   papers). eps is no longer in the GUI and no longer stored (stays in `LayoutSettings` with its
   default). Max. iterations stays. No "Implementation" dropdown.
8. At most 2 widgets are open by default; opening one more closes the least recently clicked one
   (a press anywhere in a widget column or opening it counts), ported from PoCoView
   (`AppState.maxColumns`, `touchWidget`). Settings, group "Widgets": "Max. widgets: 2" with - / +
   (1 .. number of widgets), PoCoView's wording; lowering it closes the least recently clicked; stored as
   `maxWidgets`; Reset sets 2.
9. GUI texts: the Layout note and the Encoding explanations went into (i) popovers (`InfoButton`);
   Help General's model paragraph became two sentences pointing to Help > Visualization; Help >
   Widgets lost the model description and eps in its Settings paragraph; "Save changes?" names the
   Encoding widget; Help General's examples sentence describes the examples by purpose. Toolbar,
   status line and the other dialogs had no explanation longer than one short sentence (the Welcome
   text is Manfred's wording, unchanged).
10. Sets notice (PoCoView's `SetsLoadedDialog`, ported): after loading a file or example set with
   several arrangements: "k arrangements loaded", "Showing the first of k. Switch between them with
   the arrows < > at the top (or PageUp / PageDown)." ("arrangement i" when another member is shown),
   "Don't show again" (stored `setsNotice`), OK.
11. Web (Chrome crash "reading 'getParameter'": Skiko gets no WebGL context, e.g. hardware
   acceleration off; reproduced with `--disable-webgl`): `index.html` tests
   `getContext('webgl2') || getContext('webgl')` before it loads the app; without WebGL it shows
   "ArrView needs WebGL. Turn on hardware acceleration in the browser settings (Chrome: Settings ->
   System -> Use graphics acceleration) and reload." The error handler maps the getParameter crash to
   the same note. Same change in PoCoView, ktoy, ksat-chess and the ksat-extra playground.

### Decisions to confirm

- The sequences (i): the draft said "the outer face fixes the orientation; + entered, - left". In
  the code the sign belongs to the circles' own orientation (from the input), not to the outer face:
  +j means circle j crosses from the right of circle i to its left. The (i) says that.
- The model 2 (i) says what the code writes: arc-crossing and arc-cell edges (no crossing-cell
  edges) and a leaf at every cell vertex. The model 1 (i) points to the website's information page.
- The switch-to-model-2 notice is titled "Model 2"; a click outside it counts as OK (it has no
  Cancel); a click outside the model 1 dialog counts as Cancel.
- The WebGL probe accepts webgl as well as webgl2 (as asked); Skiko asks for webgl2 only, so a
  browser with WebGL 1 only still crashes, then the error handler shows the note.
- Checkbox labels: "Do not show again" in the model dialogs (Manfred's wording), "Don't show again" in
  the Welcome dialog and the sets notice (as before / as in PoCoView). Unify? Done 2026-11-21: "Don't
  show again" everywhere.
- Not done (reviewer suggestions, not asked for): clickable links for the papers and the information
  page on Help > Visualization; merging the duplicate digon-create paragraphs of Help General.
- The figures leave out the outer cell's vertex (dual and primal-dual: stubs), as the model 2
  drawing does. Changed 2026-11-21: the vertex is drawn outside, its edges go around.

## 2026-11-19: Examples by purpose

### Request (Manfred, via the coordinator)

Reorganize the Examples by purpose, following the menu of the pseudocircles website: database,
minimum / maximum number of triangles, Füredi–Palásti, non-circularizable (`?show=nomorecircles`),
triangle-saturated arrangements and colorings (`?show=colorings`), Koester's arrangement
(`computations/biconnected_results/n8_koester.enc`, paper arXiv:2205.08181 Fig. 8b) and any other
group with data. Every group gets one or two sentences and links (website page, paper); every
example a short label understandable before expanding and a description after. Show the vertex
coloring of the triangle-saturated arrangements if the data exists, do not invent colorings.

### Decisions

- One level of groups, each with its sets as leaves (the old "Sets" / "Singletons" nodes are gone).
  An open group starts with its description and links; the selected set keeps its info area
  (description, n, count, member chooser, links, data path) as before.
- Groups, in the order of the website's menu: Database (17: connected n = 3..5, intersecting
  2..5, digon-free 3..6, great 3..8), Minimum number of triangles (12), Maximum number of triangles
  (7), Füredi–Palásti construction (7), Non-circularizable arrangements (17), Triangle-saturated
  arrangements and colorings (7), Digongraphs (6), and last "Krupp, NonKrupp, 3-Chain" (3, typed
  in; linked to the website's information page, which uses the Krupp as its example).
- New data: the website's additional non-circularizable n = 6 arrangements (`n6_sym6_2`, `n6_sym6_3`
  and the five `n6_connected_digonfree_sym*`; `n6_edelsbrunner_nonr` stays out, it is isomorphic to
  the bundled Edelsbrunner–Ramos file), the six digongraph files, the six triangle-saturated
  arrangements and Koester's. All-triangles-Krupp and Pappus (from the computations, not on the
  website) moved into Non-circularizable, without a website link.
- Colorings: the website's drawings (`*.enc_1_1tutte7.ipe`, draw7 with colored crossing marks,
  classes red / green / blue) are the only coloring data. `scripts/import_examples.py` reads the
  curves and marks and writes the sequences (`.seq`) and the class of every crossing entry
  (`.colours`); a test checks each against the website's `.enc` (isomorphic), that the coloring
  is proper, the same at both entries of a crossing, and that every crossing is on a triangle.
  The canvas draws a filled disc at every crossing in its color when the shown arrangement is
  exactly a stored colored example (after an edit, no discs). No toggle.
- Koester's arrangement: no coloring data on disk (`n8_koester.enc.chi4+.txt` is empty; it needs 4
  colors anyway). The file is the sparse6 of the crossing graph (40 vertices, 4-regular), neither
  model 1 nor model 2; `scripts/crossing_graph_sequences.sage` converts it. It has 7 circles (one
  pair does not cross), as the paper says; the file name says n8. It goes into the colorings group.
- Paper of the colorings group: arXiv:2205.08181, title as on arXiv ("Coloring circle
  arrangements: New 4-chromatic planar graphs"). The website names it "New 4-Vertex-Critical Planar
  Graphs" and links arXiv:1712.02149 (the circularizability paper) by mistake.
- Digongraphs: the page's paper link is "arxiv.org/abs/todo", so the group links only the page. The
  files are model 1 (dual graphs) although the page says primal-dual graphs.
- Not bundled: connected n = 6 and intersecting n = 6 (too large), biconnected n = 5 and the circle /
  ellipse representations (coordinates, which ArrView does not use).

### Interpretations (to confirm)

- "Names as on the website": group titles and terms as on the website (e.g. "colorings",
  "Digongraphs"); labels readable instead of file names, the file is under "Data:".
- Labels, after a fresh reviewer compared with ksat-chess and ktoy ("too little vs too much"):
  group headers without counts (they counted sets, the leaves count arrangements); leaves
  "n = N, ..." with commas ("n = 7, 10 triangles", "n = 5, no. 2", "n = 7, Koester"), the class
  first in the database ("Intersecting, n = 5 (278)"), the count of a list in parentheses. The
  website's `sym*` files are "additional no. k" as in the page's section titles (Claude does not
  know what "sym6" means exactly). Paper links short: "Triangles and Drawings (Felsner, Scheucher)".
- The selected set shows its website / paper links only where they differ from its group's (the
  group intro shows them once, right above); no extra "crossings colored" line (the group says it).

## 2026-11-19: Layout implementation: classic / optimized

### Request (Manfred)

Find the right weights faster than the classic weight update: an extrapolation / acceleration
scheme on the weight history, so fewer iterations are needed; "classic" and "optimized" as a
dropdown. Condition (coordinator): the optimized picture must agree with classic (100 iterations,
eps 1e-10) within 1e-3 of the drawing radius on the bundled examples and a sample of n = 3..5.

### Result: not shipped, classic stays

Tried Anderson acceleration (memory 3, 5, 8; on the weights and on their logarithms) with the
face factor `j` as in sage, frozen at 50 or 100, and the "limit" map (area term only). Probe:
`scripts/probe/layout_accel/` (`tutte_anderson.patch` on `core/Tutte.kt`, then `run.sh`;
`run.sh limit` for the long runs). 210 cases (all bundled sets first/last member, every 6th
member of the n = 3..5 sweep sets, both models). Largest deviation from classic 100 / 1e-10:

| run | mean iterations | worst deviation (of the radius) |
|---|---|---|
| classic, 50 it, eps 1e-8 (the default) | 35.9 | 1.6e-1 |
| Anderson, true `j` | 40.4 | 1.05 |
| Anderson, `j` = 100 | 24.8 | 2.2e-1 |
| Anderson, `j` = 50 | 24.1 | 2.6e-1 |
| Anderson, `j` = 100, memory 3 | 21.8 | 2.3e-1 |
| Anderson, `j` = 100, not in logs | 24.4 | 4.3e-1 |
| Anderson, area term only (the limit) | 22.6 | 6.8e-1 |

No scheme meets 1e-3; neither does the classic default itself. Reason: with the face term
`(j A)^4` the classic iteration is not a fixed-point iteration whose result is reached early. It
drifts towards a limit `L` (`j -> infinity`: the weights point along the area term) and the error
shrinks only like `1/j^4`. Classic with eps 0, deviation from 1000 iterations:

| case | 50 it | 100 it | 200 it | 400 it | classic 100 / 1e-10 stops at |
|---|---|---|---|---|---|
| start example, model 1 | 1.2e-5 | 6.8e-7 | 3.9e-8 | 2.3e-9 | 80 |
| start example, model 2 | 1.2e-2 | 8.1e-4 | 4.4e-5 | 2.5e-6 | 100 |
| Pappus, model 2 | 4.9e-2 | 7.1e-3 | 4.4e-4 | 2.5e-5 | 100 |
| n5-intersecting-all #1, model 2 | 4.2e-3 | 2.5e-4 | 1.4e-5 | 8.4e-7 | 94 |
| n5-connected-all #1, model 1 | 6.8e-7 | 3.6e-8 | 2.0e-9 | 1.2e-10 | 51 |

So the classic picture is "the trajectory where it stopped", and that point depends on the
iteration count and eps. An accelerated scheme can land on `L` (Anderson on the limit map reaches
`L` to 1e-8 in 39 to 88 embeddings in 4 of the 5 cases above, vs. hundreds for classic), but not
on an arbitrary point of the slow trajectory; on Pappus it went to a different picture (1.3).

**Question for Manfred:** which picture is "right": the classic one at 50 / 100 iterations
(then there is nothing to accelerate without changing the picture), or the limit `L` (then
"optimized" = a fast solver for `L`, with its own checks, giving pictures that differ visibly from
the current 50-iteration default in model 2)? Nothing changed in the app; no dropdown added.

## 2026-11-19: Curves and layout ported literally, 50 iterations, sets

### Request (Manfred)

The curves were buggy and self-intersecting (the Krupp, n3-intersecting-all #1 with a triangle
flipped: in model 1 the blue curve was a figure 8), and the curve construction was not his
original code. Port the original B-splines and the layout literally from
`program_py3/draw7.sage` (model 1) and `model2_program/draw3.sage` (model 2), no own schemes, no own
safeguards that change the result; in model 2 the start example's outer cell was "a 4-gon and
weirdly rotated". Max. iterations default 50. Color schemes only Standard, rainbow and rainbow2.
Undo covers "Make outer face". Navigation through files and example sets with several
arrangements as in PoCoView. A big test: every intersecting and connected arrangement with
n = 3, 4, 5 and every single flip the app offers, valid by Linhart-Ortner and drawn cleanly.

### What deviated before, what is ported now

- Curves: before, one cubic Bezier piece per arc through the crossings with ArrView's own tangent
  rule. Now the B-spline of `graph_2_ipe` (draw7.sage 54-81, draw3.sage 71-100): per circle a closed
  uniform cubic B-spline (Ipe's `u`), control points `xl, v1, xr` per vertex `v1` of the circle,
  `xl = v1 + l0 (v0 - v1)`, `l0 = sqrt(min(distances[v1]) / |v0 - v1|^2) / 3` (`xr` with `v2`),
  `distances[v]` the squared lengths of all circle edges at `v`. Vertex sequences as
  `compute_pseudocircles`: model 1 the crossings of the circle, model 2 crossings and arc vertices
  alternately. Converted exactly to Bezier pieces (`(P0 + 4P1 + P2) / 6, (2P1 + P2) / 3, (P1 + 2P2) / 3,
  (P1 + 4P2 + P3) / 6`), so canvas, SVG, hit tests, labels and face fills use the same curve.
  Faces are bounded by the curve pieces between the geometric crossings (found near each crossing
  vertex); labels sit on the middle of a longer such piece.
- Weights: before `0.1 (|uv|^2 - w)` and the polygon area of the bounded faces only, plus guards
  for tiny weights. Now as sage: `w + 0.1 (dist2^2 - w)` (`mypoly(dist2)`, `mypoly(x) = x^2`), plus
  `(it * A(f))^4` (model 2: times 0.001) for both faces of the edge, `A` the convex hull area
  (scipy's `ConvexHull(...).volume`), the outer face included. The stop vector runs over the edges
  of `G` (model 1: a digon's double edge counts twice). Guards removed.
- Outer face: before "a largest face, symmetry breaks ties". Now draw7.sage 304-327 / draw3.sage
  172-191: the face with the most automorphisms (model 1: of `G2` with pendant edges at the face,
  model 2: of the vertex-edge-face graph without the face vertex). Counted as map automorphisms;
  `SymmetryTest` checks them against a plain graph automorphism count (all n <= 4, every 25th of
  n = 5, the start example, n = 2).
  Changed 2026-11-20 (Manfred: "2 kriterien in serie: zuerst kandidaten für outer cells die maximale
  symmetrie, und dann davon den größten", since a larger outer cell gives a rounder drawing that uses
  more of the area): among the most symmetric faces the one with the most sides, the first of those.
  sage takes the first most symmetric face in its own face order; the draw7 comparison
  (`Draw7ComparisonDump`) passes each most symmetric face explicitly, so it is unaffected.
- The start example in model 2: its triangles have 3 symmetries, its quadrangles 1, so draw3.sage
  draws a triangle outside. Before, ArrView drew a quadrangle outside: in model 2 its polygon has 8
  corners (crossings and arc vertices alternate), `a0 = pi/8 + pi/2`, so the four crossings sit
  22.5 degrees off the axes, the tilted square Manfred saw. draw3.sage would draw a 4-gon outer face
  the same way.
- Unchanged, as in the sage code: outer polygon `a0 = pi/l + pi/2`, `ai = a0 + 2 pi i / l` on the
  unit circle; first iteration with weights `1e-6`; the stop test before the embedding.
- Solver: the warm-started conjugate gradients stay (sage: `M.pseudoinverse() * b`).
  `TutteSolveTest` compares them with Gaussian elimination on sage's matrix after every iteration
  (up to Pappus, model 2, 290 vertices): equal to 1e-9 of the drawing size. For that the CG
  tolerance went from 1e-10 to 1e-13.

### Remaining deviations (with reason)

- Model 1 with digons, as draw7.sage draws them (Manfred: "touchings sind dort"; the py2 original
  `program/draw7.sage` has no `assert(2 not in deg)`, only the py3 copy has it): `G` is the
  multigraph with the digon's two edges, `G2` the simple graph (a digon is one edge), and both
  circles' B-splines run through the digon's two crossings, so they share a straight piece (the
  span `v1, xr, xl, v2` is the same for both). Checked against the original, see below.
- eps: one setting, default 1e-8 (draw3.sage). draw7.sage stops at 1e-10. **Question for Manfred:**
  per-model defaults (1e-10 model 1, 1e-8 model 2)?
- Max. iterations 50 (Manfred; sage: 100).
- Ties of the symmetry: sage takes the first face in its own face order (draw3: vertex names
  sorted as strings), which cannot be reproduced; ArrView takes the first in its face order.
  Likewise the corner where the outer polygon starts and its direction (sage's face lists) only
  rotate the drawing by a multiple of `2 pi / l` or mirror it; ArrView keeps the arrangement's
  orientation.
- Graph automorphisms are counted as map automorphisms, equal for 3-connected graphs (Whitney);
  checked against a plain count on the cases above, not proven for all.
- A solve with a non-finite result stops the iteration (keeps the last positions); sage has no
  such check (it would draw NaN). Only a crash guard.
- Face fills: draw7.sage fills triangles as straight triangles of the crossings; ArrView fills
  triangles and digons along the curves (Manfred: the same curve everywhere).

### The sweep (`DrawingSweepTest`, `DrawingFullSweepTest`)

Every intersecting and connected arrangement with n = 3, 4, 5 and every triangle flip, digon
collapse and digon create the app offers; each result valid by Linhart-Ortner, and every drawing
(model 1 where it exists, model 2) checked by `CurveCheck`: finite, no curve crosses itself, two
curves cross twice if the circles cross, else not at all; a model 1 digon pair touches. The checker
flattens the Bezier pieces (64 points each), counts proper segment crossings (rounding noise of
collinear segments ignored) and treats places closer than 1e-5 of the drawing as contact zones
(crossing if the curve changes sides of the other one there, else touching); `CurveCheckTest`
tests it on constructed curves. Result of the full sweep (4.5 min): 17772
arrangements, 23858 drawings, no defect except model 1 digons: of 17529 model 1 digons, 320 cross
visibly (one pair each in 320 drawings) and 1976 below a pixel; all others touch. All results valid.

- Model 2: no defects. Model 1 without digons: no defects. Krupp and its flips, the start example
  and the bundled n = 6 examples: clean (no visible defect).
- Model 1 digons: most touch cleanly. Some cross twice so close to the shared piece that it is
  below a pixel (contact zones of 1e-3 of the drawing see a touching). Some cross visibly: the
  curve that comes in at the sharper angle cuts the corner less and crosses the other one before
  joining the shared piece (e.g. n5-intersecting-all #181, circles 1 and 3 at the corners of the
  outer square; screenshots in `composeApp/build/sweep/screenshots/` from `SweepScreenshotTest`).
  The original draws exactly the same (next section); the sweep lists these and fails only on
  other defects.
- jvmTest runs a representative part (all n = 3, 4, every 20th of n = 5, with all flips; about
  25 s). The full sweep is excluded from `jvmTest`: `./gradlew :composeApp:jvmTest -PfullSweep
  --tests '*DrawingFullSweepTest'`, report in `composeApp/build/sweep/full.txt`.

### Model 1 digons checked against the original draw7.sage

`scripts/probe/draw7_orig/` holds `program_py3/draw7.sage`, `basics.py` and `ipestyle.txt` with two
changes: the `assert(2 not in deg)` commented out (not in the py2 original), and
`Graph(dual_edges, multiedges=True)` in `compute_planar_dual_graph` (Sage 10.9 silently drops a
repeated edge, so the digon's second edge got lost and `compute_pseudocircles` failed; the Sage of
these scripts kept it, otherwise they could not have drawn digons). Run with Sage 10.9 on five
n5-intersecting-all members (#181, #6 and #48 with a visible crossing near a touching, #2 below a
pixel, #1 clean):

```
cd scripts/probe/draw7_orig
sage draw7.sage cases/n5_181.enc          # writes cases/n5_181.enc_1_1tutte7.ipe
./gradlew :composeApp:jvmTest -Pdraw7Dump --tests '*Draw7ComparisonDump'   # ArrView: cases/*.arrview.txt
python3 compare.py cases/n5_181 cases/n5_6 cases/n5_48 cases/n5_2 cases/n5_1
python3 render.py cases/n5_181 [-1.2 -1.07 0.12]   # side-by-side SVG (optional zoom)
```

ArrView with sage's settings (100 iterations, eps 1e-10) and the same outer face writes the same
control points: largest deviation 1e-10 to 9e-10 of the drawing's radius, after aligning by a
rotation / reflection of the outer polygon (sage's face lists start elsewhere; for #2 sage took
another of the equally symmetric faces). So the crossings near the touchings, e.g. #181's circles
at the corners of the outer square, are in the original output too; the side-by-side renderings
show both identical. Nothing in ArrView changed (only `ArrangementLayout.controlPoints`, which
`curves` uses, is public now for the dump).

### Settings, undo, sets

- `LayoutSettings.maxIterations` 50; Help and the user guide take it from the code / say 50.
- Color schemes Standard, rainbow, rainbow2 (rainbow3-2, rainbow3-k removed); a stored removed
  scheme falls back to the default (unknown enum name).
- "Make outer face" is an undo step (not if the face already is outside).
- Sets (PoCoView's `sets`, `setIndex`, `showSet`): opening or importing text with several
  arrangements (sparse6 lines, several sequences one after the other, a JSON list of the objects)
  keeps all of them; loading an example member opens the whole set at that member. Toolbar
  `< i / n >`, PageUp / PageDown and `,` / `.`; title `name · set i/n`. As in PoCoView: a member's
  edits stay while another is shown, switching clears the undo history (it belongs to one member),
  an unapplied widget edit asks "Save changes?" before a switch, unsaved means some member differs
  from its loaded or saved version, and Save writes every member.
- Claude's choices (to confirm): the file formats for several arrangements (JSON: a list of the
  one-arrangement objects named `<name> #i`; text: the sequences separated by an empty line); a
  load stays undoable (ArrView's) and restores the previous set; members are decoded only when
  shown (n6-digonfree-all has 2131); after a load or a set step the canvas takes the keyboard focus
  again (the web check showed PageUp doing nothing after a click on `>`).

## 2026-11-18: Long press opens the face menu

Manfred: "On the phone a long press is like a right-click, so make the browser do that too." A touch
screen has no right-click, so a long press opens the same face menu as a right-click.

- Ported from ktoy (`EditGestures`): `MenuGestures(rightClick, longPress)` per platform with
  `LocalMenuGestures` for tests. Web: right-click and long press. JVM desktop: right-click only
  (like ktoy).
- A one-finger press held still for the long-press timeout (Compose's `longPressTimeoutMillis`) on
  any face, the outer face included, opens its menu at the press position. Moving more than the
  touch slop before that pans as before; after the menu opened, moving and releasing do nothing (no
  flip, collapse or create). A short tap keeps its action.
- Help (General and Shortcuts) and the user guide say "long press on touch screens".

## 2026-11-18: Welcome text says what pseudocircles are

Manfred: the Welcome dialog and the first Help paragraph briefly explain arrangements of
pseudocircles (same style as PoCoView's welcome). Final wording (Manfred's last version):
"ArrView is a viewer for arrangements of pseudocircles: closed curves where every two curves meet at
most twice and cross at each meeting point. The curves need not be circles (hence "pseudo"); only the
combinatorics counts. Change an arrangement by flips (click a triangle or a digon) and explore and
visualize its combinatorial properties." Feedback box and buttons stay.

Implementation: `WELCOME_TEXT` is the Welcome text. Help General starts with its first two sentences
(`PSEUDOCIRCLES_INTRO`), then "ArrView shows connected arrangements (together the curves are
connected)." and the colors; the click sentences follow in the next Help paragraph as before
(Claude's choice).

## 2026-11-18: Examples dialog: info area, singletons, website structure

### Request (Manfred)

The Examples dialog shows an info area for the selected entry, as PoCoView's; the description texts
are "not good". A set with one arrangement gets no number selection. Two levels: Sets and Singletons.
"Look at how the examples are best structured and labeled; also link the website and the
circularizability paper: https://www3.math.tu-berlin.de/diskremath/pseudocircles/".

### Decisions

- Info area as in PoCoView's Examples dialog: description, n, number of arrangements, source.
  Descriptions rewritten short and clear (simple stays simple, no padding); a fresh reviewer checks
  that they are uniform and not wordy.
- One arrangement: no − [#] +, only the note "1 arrangement".
- Two levels: "Sets" with the groups (a group may have a single member for some n, e.g. great
  n = 3; it stays in Sets), then "Singletons" with the named single arrangements.
- The website (local mirror first) is the reference for grouping and labels, as far as ArrView has
  the data; where the bundled data or computations/results differ from the website, the data wins
  and the differences are reported. Link the set's page on the website (LinkText) and the paper
  "On Circularizability" where the set comes from it; only verified links. If the website cannot be
  read: stop that part and report.

### Implementation (2026-11-18)

- Reference read: the website mirror `~/Documents/2024/TUB/pseudocircles/website/arrangements`
  (same as `~/github/research/pca/pseudocircles/website`): main page, pseudocircles (database) page
  with the table, triangles page, nomorecircles page. The DOIs of both papers are taken from the
  main page (Triangles and Drawings: 10.1007/s00454-020-00173-4; On Circularizability:
  10.1007/s00454-019-00077-y). Page links `?show=pseudocircles|triangles|nomorecircles` follow the
  site's index.php.
- Groups in the website's order: Connected, Intersecting, Digon-free intersecting, Great
  pseudocircles (the database page and its table), then Minimum number of triangles, Maximum number
  of triangles, Füredi–Palásti construction (the triangles page). Singletons: Krupp, NonKrupp,
  3-Chain, the non-circularizable ones (nomorecircles page), all-triangles-Krupp, Edelsbrunner-Ramos,
  Pappus.
- Info area (below the selected leaf, as PoCoView's): description; "n = 5, 278 arrangements" or
  "n = 5, 1 arrangement"; the member chooser for lists; "Website: <page title>" and "Paper: <title>"
  links where they apply; without a website page "Data: <path>" or "Typed in as intersection
  sequences". A link "Most of the data is from the pseudocircles website" at the top of the dialog.
- Tests: `ExamplesDialogUiTest.twoLevelsAndTheInfoArea` and the existing ones (every set loaded by
  clicks through the two levels), `ExamplesTest.websitePagesAndPapers`.

### Claude's choices (to confirm)

- Website page links: database (connected, intersecting, digon-free), triangles (min, max,
  Füredi–Palásti), nomorecircles (the n = 5 and n = 6 non-circularizable singletons and
  Edelsbrunner-Ramos, which the page lists as n6_edelsbrunner_nonr, isomorphic). Paper links: On
  Circularizability for the database sets, the great pseudocircles (counts in the paper's table) and
  the nomorecircles ones; Triangles and Drawings for the triangle sets.
- No links for the great pseudocircle files (on the server as great.zip, but no page links them;
  the database page has only their counts), the all-triangles-Krupp and Pappus arrangements (not on
  the website; not verified in the paper), and the typed-in Krupp, NonKrupp, 3-Chain.
- Every set shows "Data: <path>" (also those with a website page: intersecting and digon-free come
  from computations/results, not the website's files).
- The non-circularizable n = 5 and n = 6 arrangements are Singletons as the request says, although
  the website presents them as two sets ("the four ... n = 5", "the three ... n = 6").
- Triangle group titles shortened from the website headings ("Digonfree arrangement
  minimizing/maximizing the number of triangles", "Fueredi Palasti Construction"); the maximum group
  is not called digon-free since it contains all5_digon_13.
- In a menu of several triples, a triple with one triangle is one entry labeled with the
  (ascending) triple; its click flips that triangle.
- The −/+ buttons have 8 dp horizontal padding (ktoy's compact buttons) instead of Material's 24 dp
  and a minimum width of 40 dp (square) instead of 58 dp.
- Descriptions: "The Krupp: 3 great circles.", "The NonKrupp: ...", "The 3-Chain: ..." (name first);
  "all triangles Krupp, number 2" (from the file name) and "p3/n^2 tends to 2/3" dropped.
- Group titles: "Great pseudocircles" as on the website (the Properties widget still says "pseudo
  great circles"). Leaf names unchanged (`n5-intersecting-all`, ...).
- Maximum triangles: n = 8, 9 described as "maybe the maximum" (website: "might be optimal"); the
  "all" files only say how many triangles (the website does not say which of the two n = 7 files,
  28 and 29 triangles, is the maximum).

### Differences between the website and the bundled data

- Great pseudocircles: the database page shows only the counts n = 3..7 (1, 1, 1, 4, 11); the
  files are on the server (great.zip, n = 3..10) but not linked. ArrView has n = 3..8 from
  computations/results (n = 8: 135, as in great.zip).
- Intersecting n = 2 (1 arrangement): bundled; the website table starts at n = 3 (its file list has
  all2).
- The website has more than ArrView bundles (by choice of size): connected n = 6, intersecting
  n = 6, digon-free n = 7, the additional non-circularizable n = 6 arrangements (of the intersecting
  ones only Edelsbrunner-Ramos is bundled; none of the digon-free connected ones).

### Open questions

- What does "all triangles Krupp" (file n6_nonr_all_triangles_krupp_number2) mean? Its description
  says only "non-circularizable intersecting, n = 6" now.
- Maximum number of triangles, n = 7: two "all" files with 28 and 29 triangles, both digon-free; which
  one is the maximum? The descriptions only give the numbers. Bundled counts agree with the website table where both exist.

## 2026-11-18: Compact number fields

### Request (Manfred)

The member selection in the Examples dialog ("< [#] > of M") is not nice, and the integer fields are
far too big (Material's OutlinedTextField: 280 dp minimum width, 56 dp high). Number inputs compact
everywhere, as in ktoy; space wasted nowhere.

### Decisions

- Model: ktoy's StepsPerSecInput (`SimulatorScreen.kt`): a BasicTextField with a 1 dp gray rounded
  border, as high as the buttons next to it (ButtonDefaults.MinHeight), mono style, text vertically
  centered, "−" / "+" buttons on either side. Copy that approach.
- One shared composable (CompactNumberField): width fits the longest allowed value (digits of the
  maximum plus padding), no 280 dp minimum; invalid input gets a red border, the hint ("at least 1",
  "1 to M") as small text below or beside, without making the field big.
- Examples: "− [ 17 ] +  of 2131"; buttons step, disabled at the ends; typing jumps; out of range
  shows "1 to M" and disables Load.
- Every other number field uses it (Settings: Max. iterations, eps). eps without −/+.

### Implementation (2026-11-18)

- `ui/NumberField.kt`: `CompactNumberField(state, value, parse, error, maxChars, tag, steppers)`,
  width measured from `maxChars` zeros in the mono style plus 2 x 6 dp padding; the hint in small red
  text below. `ParsedField` (the Material field) is gone.
- Settings: "Max. iterations" and "eps" as rows (label left, field right, like the color scheme
  row); Max. iterations with −/+ (− off at 1). Tags unchanged (`max-iterations`, `eps`,
  `example-index`).
- Tests: `SettingsUiTest.compactNumberFields` (height = button height, width < 140 dp, −/+, typing,
  limits, hints), the Examples tests click "−" / "+".

### Claude's choices (to confirm)

- Max. iterations has no maximum: the field is wide enough for 6 digits (longer input scrolls in the
  field); eps for 12 characters (the input limit).
- The buttons are Material OutlinedButtons with "−" (U+2212) and "+", as ktoy's (not compact) ones.

## 2026-11-18: Triples ascending, faces oriented

### Request (Manfred; decided with a reviewer, confirmed by Manfred)

"1 5 3" meant a triple in the list and in the group headings, but an oriented face in the menu
entries; a menu with a single triple never named it. Make it uniform.

### Decisions

- Triples are always written ascending: in the list ("possible triangle flips (3): 1 2 3, 1 2 4,
  3 5 6 (x2)"), in group headings and in menu titles. (xm) counts the triangle faces of the triple.
- The menu title names the triple: "Flip a triangle of 3 5 6", wherever such a menu opens with a
  single triple (list click, hypergraph click, canvas if applicable). Several triples under the
  pointer keep their submenus, headed by the ascending triple.
- The menu entries are the triangle faces in their oriented description ("3 5 6", "3 6 5"); equal
  descriptions numbered as now. The Krupp: "possible triangle flips (1): 1 2 3 (x8)", eight entries
  under "Flip a triangle of 1 2 3". A single face still flips directly.
- Check the digon side for the same issue and fix it if inconsistent.

### Implementation (2026-11-18)

- `triangleHeading(triples)`: "Flip a triangle of a b c" (sorted) for one triple, else "Flip a
  triangle"; used by the hypergraph click and the list click. The list, the group entries and their
  submenu headings were already ascending (sorted triples); the entries are the oriented cell
  descriptions (`cellDescription`), the outer face marked " (outer face)" as everywhere.
- Digon side checked, already uniform: pairs ascending in the lists, in the canvas pair entries
  ("1 3", "Create digon 1 3"), in the headings ("Create a digon of 1 3", "Collapse a digon of 1 3")
  and as submenu headings; the entries are the oriented cell descriptions (with stars for creates).
  No change needed.
- The canvas has no triple menus (a triangle face flips on click; its right-click item is "Flip
  triangle").

## 2026-11-18: Clickable action lists

### Request (Manfred)

The entries of "possible digon creates / collapses / triangle flips" below the graphs become
clickable.

### Decisions

- A click on an entry does exactly what a click on that pair's stripe or that triple does: a unique
  entry acts directly, an ambiguous one opens the same menu / submenu.
- Hovering an entry highlights it in the graph and its cell(s) on the canvas, like hovering the graph.
- The link style of the app (LinkText) or an equivalent clearly clickable style; "(xm)" and the
  counts stay.

### Implementation (2026-11-18)

- Each entry ("1 3 (x2)") is a link (LinkText's color, underlined, hand cursor); the prefix, the
  commas and "none" stay plain text, the line wraps (FlowRow). The click goes through the same code
  as the graph (`actOnPair`, `actOnTriples`); a menu opens below the entry.
- Tests (`ActionsUiTest`): unique create, collapse, ambiguous create with its menu, triple with one
  triangle, triple with two (menu), hover highlights, Ctrl+Z right after an entry click.

### Claude's choices (to confirm)

- Hovering the graph itself highlights nothing (it never did); "like hovering the graph" is read
  as: the entry's pair (an orange line over its stripe) or triple (an orange outline) in the graph,
  and all cells of its actions (every create cell of the pair, its digon, or every triangle of the
  triple) in yellow on the canvas, as hovering a menu entry does.
- A comma stays on the line of its entry when the list wraps.
- The entries react to a tap but do not take the keyboard focus (an entry may disappear with its
  click, and Ctrl+Z must still work); they have a button role for accessibility.

## 2026-11-18: Rainbow schemes in OKLCH

### Request (Manfred)

All rainbow variants contain a yellow that is bad on white; compute them in OKLCH (he chose it from
rendered previews, rows B, C, D of `scripts/probe/colour_schemes_preview.py`).

### Decisions

- rainbow, rainbow2, rainbow3-2, rainbow3-k keep their structure (hue sweep, falling lightness for
  rainbow2, k bands for rainbow3), computed in OKLCH instead of HSL: chroma C = 0.16, hue =
  i/n*360 + 25 degrees, lightness L between Lmin = 0.42 and Lmax = 0.72; rainbow fixed L = 0.60;
  rainbow2 from Lmax down to Lmin; rainbow3 the same band formula with Lmin/Lmax. sRGB clamped to
  [0, 1] after the conversion.
- Exact reference: `scripts/probe/colour_schemes_preview.py` (`oklch`, `rainbow_ok`, `rainbow2_ok`,
  `rainbow3k_ok`; rainbow3-2 = the rainbow3 band formula with k = 2).
- ArrView deviates from blurred-memory's formulas on purpose (Manfred, 2026-11-18); blurred-memory
  is unchanged.

### Implementation (2026-11-18)

- `core/ColorPalettes.kt` replaced: `ColorPalette.lightness(n, i)` (band formula of blurred-memory
  kept) and `oklchToArgb` (the script's matrices; gamma, then clamp; channels `round(x * 255)` with
  round half to even like Python's `round`). `ColorPaletteTest`: colors of all four schemes at six
  (n, i) equal the script's output, plus opacity, never black, neighbors differ, lightness
  structure (rainbow fixed, rainbow2 falling, rainbow3-2 bands alternating).

## 2026-11-18: Note on the Layout settings

Manfred: say explicitly that the Layout group holds the parameters of the iterated Tutte drawing, i.e.
visualization only, and refer to the papers (triangles and drawings; circularizability for model 2 with
the primal-dual graphs). Done as a small note under the Layout heading of the Settings widget and in
Help and USER_GUIDE.

## 2026-11-18: Lists of possible actions below the graphs

### Request (Manfred)

Below the intersection graph and the triangle hypergraph, show all pairs and triples where an action
is possible, e.g. "possible triangle flips (13): ..." followed by the 13 entries. Format clarified
with a reviewer and confirmed by Manfred.

### Decisions

- Intersection graph, two lines below the graph:
  - "possible digon creates (k): 1 3 (x2), 2 4, 2 5"
  - "possible digon collapses (k): 1 2, 3 4"
- Triangle hypergraph, one line below the graph:
  - "possible triangle flips (k): 1 2 3 (x2), 1 2 4, 3 4 6"
- k is the number of listed pairs or triples (entries, not options).
- Each pair or triple is written as space-separated circle numbers, ascending inside. Entries are
  separated by ", " and sorted numerically (lexicographic on the numbers).
- "(xm)" marks a pair or triple with m >= 2 options, i.e. the ones that open a menu or are drawn
  double strength. It is the same set and the same count as the menus. Collapses can never be
  ambiguous, so they never get one.
- Empty list: "possible digon creates (0): none". Lines are always shown.
- Small text in the same style as the count line above the graph. Plain text, not clickable (the
  entries became links: "Clickable action lists"),
  wrapping; the widget scrolls if needed, no truncation.
- The lists must be exactly the pairs/triples that get stripes/triangles and are clickable (same
  source: CellActions). Test that on several examples, including a big one.

### Implementation (2026-11-18)

- `CellActions.createPairs`, `collapsePairs`, `triangleTriples` (entries with their numbers of
  options, sorted), `actionPairs` (the striped and clickable pairs; the intersection graph now uses
  it for stripes and hits). `possibleList(...)` writes a line. Tests: `DigonCreateTest`
  (lists = stripes / triangles on 300 samples and the n = 24, 42 Fueredi-Palasti examples),
  `ActionsUiTest` (the lines in the widgets), `HelpClaimsTest`.

### Claude's choices (to confirm)

- The lines use the same text style as the count line (bodyMedium), below the graph canvas.

### Open questions

- "(xm) ... the same set as the menus": for the hypergraph, a click where several triangles overlap
  also opens a menu for triples with one cell. "(xm)" follows "drawn double strength" (m >= 2 cells).

## 2026-11-18: Color scheme and line width, Settings widget

### Request (Manfred)

Line width and color spectrum adjustable. Port the color schemes of ~/github/blurred-memory (several
are implemented there) and offer the scheme as a dropdown; the colors are computed from n.

### Decisions

- (Formulas superseded by "Rainbow schemes in OKLCH".) Port
  `blurred-memory/shared/src/commonMain/kotlin/org/bytefred/blurredmemory/shared/ColorPalettes.kt`
  unchanged in its formulas: rainbow, rainbow2, rainbow3-2, rainbow3-k (see blurred-memory
  docs/11-color-palettes.md), with count = n and index = circle index. Also port its unit tests
  (ColorPaletteTest) where they apply.
- Dropdown entries: Standard (ArrView's current fixed colors), rainbow, rainbow2, rainbow3-2,
  rainbow3-k. Default rainbow2 (Manfred); changed to Standard (Manfred, 2026-11-18).
- Line width: slider 0.5 to 8, default 3 (Manfred; changed to 4 on 2026-11-18), for the curves on the canvas and in the SVG export.
- Placement (Manfred: "Layout is really settings, layout is a subgroup"; decided with a reviewer): the
  Layout widget becomes "Settings", in the same toolbar slot. It has two subgroups with headings in
  PoCoView's style (copy it exactly):
  - "Display": Color scheme dropdown, then Line width.
  - "Layout": Model 1/2 chips, Max. iterations, eps.

  One "Reset to defaults" at the bottom resets everything in the widget, as in PoCoView. The View menu
  item and the remembered open-widget pref follow the rename (an old stored "Layout" id still opens
  Settings).
- The scheme colors everything that uses the circle colors: curves, labels, SVG export, and the
  vertices of the intersection graph and of the triangle hypergraph. Color scheme and line width are
  remembered like the other display settings.

### Implementation (2026-11-18)

- `core/ColorPalettes.kt` and `ColorPaletteTest` copied from blurred-memory (only the package and a
  provenance note changed). `ui/ColorScheme.kt`: Standard + the four palettes, `color(c, n)`.
- Settings widget as PoCoView's Display widget: "Display" heading (titleSmall), Color scheme
  (PoCoView's `SelectField` dropdown), "Line width: 3.0 px" + slider; 12 dp space, "Layout" heading,
  model chips, Max. iterations, eps; 8 dp space, Reset to defaults (always enabled, as in PoCoView).
- Prefs `colorScheme` (enum name, unknown -> default) and `lineWidth` (clamped to 0.5..8).
- Tests: `SettingsUiTest` (dropdown by clicks with pixel check of the graph vertices, slider by
  swipes with more inked canvas pixels, Reset, remembered and corrupt prefs, old "LAYOUT" id, SVG).

### Claude's choices (to confirm)

- Reset to defaults also sets the model back to Model 1 (the chips are in the widget; "everything in
  the widget").
- The SVG uses the same line width number as the canvas (the SVG is 1000 x 1000, the canvas in
  pixels), so the SVG curves look relatively thinner on a big canvas.
- The color scheme does not change the triangle/digon fills, the stripes or the highlights.
- Unlike PoCoView's Display widget, the first subgroup has a heading too ("Display"), as the spec says.
- As in PoCoView, Reset to defaults is always enabled; the color scheme dropdown is a row with the
  label left and the field (150 dp) right, like PoCoView's dropdowns.

### Open questions

- "Layout" now names two things: the Settings subgroup (model, iterations, eps) and the View menu
  heading for auto / portrait / landscape (how the widgets are arranged). Rename the View menu one
  (e.g. "Window layout")?
- `SelectField` (PoCoView) and `ColorPalettes.kt` (blurred-memory) are now copies in ArrView;
  candidates for kotlin-common. PoCoView's line width label has the "3" instead of "3.0" web issue
  fixed here with `oneDecimal`.

## 2026-11-18: Create options ordered along the circle, creates in the right-click menu

### Request (Manfred)

"It would be cool to order the cells along the circle when there are several possibilities for a
digon create; and a right-click on a cell should offer the digon creates too: show the options of that
cell, i.e. which pairs are possible, and if ambiguous for a pair (there can be several within the cell)
list them."

### Decisions

- Where several cells are listed for a create of i,j (intersection graph menu), they are ordered
  along circle i (the smaller index), in the direction of its sequence, starting at its first edge.
  Options inside one cell are ordered the same way (by the position of the pushed edge of i along
  circle i, then of j along circle j). Claude's reading, to confirm.
- Right-click face menu: besides its current items, the face's digon creates: one entry per pair,
  a pair with several options in the cell gets a submenu with the starred descriptions (same labels,
  hover highlight and submenu mechanics as the left-click menu).

### Implementation (2026-11-18)

- `Arrangement.sidePosition(a)`: the index of a side's arc (crossing k to the next one) in its
  circle's list; `createOrder`: by the side of i, then the side of j. `CellActions.createsOf(i, j)`
  is in this order, so the intersection graph menu lists its cells by the first side of i (in list
  order) from which a create through that cell starts, and the options inside a cell (submenu) in
  the same order. The canvas menus (left and right click) list the pairs by i, then j, and the
  options of a pair in this order.
- Right-click menu, top to bottom: Flip triangle / Collapse digon (as before), then one entry
  "Create digon i j" per pair (pairs by i, then j; a pair with several options opens the starred
  options as a submenu; with one option the entry does it), then Make outer face. It now uses the
  same menu as the left click (hover highlight, submenu column, Escape, outside click).
- Tests: `DigonCreateTest.createsOfAPairAreOrderedAlongTheCircles`, `ActionsUiTest`
  (`graphMenuOfCellsWithSubmenus` checks the on-screen order of cells and options,
  `rightClickMenuListsTheCreatesOfTheFace`: single create, submenu, order).

### Claude's choices (to confirm)

- "Starting at its first edge": the first edge of circle i is the arc from the first to the second
  entry of its list; a side traversed backwards counts with its arc's position.
- Right-click entries are labeled "Create digon 1 3" (verb as the other items "Flip triangle",
  "Collapse digon"); they come after Flip / Collapse and before Make outer face. Unlike the left
  click, the pair level is kept even when the face has only one pair ("one entry per pair").
- A cell that circle i touches several times sits in the graph menu at its first touch (the first
  side of i, in list order, from which a create through it starts). The two cells on both sides of
  the same arc of i have the same position there; then the side of j decides.
- The right-click menu is now the same menu as the left click, so pointing at Flip triangle,
  Collapse digon or Make outer face highlights the cell too.

## 2026-11-18: Outer face clickable, submenus for ambiguous creates

### Request (Manfred)

The outer face must be clickable on the canvas too (flip, collapse, create, with the "!" on hover):
"!" whenever an action is possible in the hovered cell, to suggest to the user that something can be
done. If a circle occurs several times on a cell, a digon create of a pair in that cell is ambiguous
(possibly on both sides, e.g. 1 and 5 in "1 2 2 1 3 3 1 4 5 6 6 5 7 7 5 8 8 5 9"); the user picks
which edges to merge.

### Decisions (Manfred's answers, 2026-11-18)

- Several options: a menu with submenus (pair -> its options on the canvas; pair -> cell -> its
  options in the intersection graph). Going back from the menu to the canvas to pick edges was
  rejected ("silly"). The two edges to push are marked with a star instead of brackets, e.g.
  "1* 2 2 1 3 3 1 4 5* 6 6 5 7 7 5 8 8 5 9". Hovering an entry highlights the cell (and its two edges).
- Outer face "!": in the corner (top left, top right, bottom left, bottom right) where there is room;
  arrangements are rounded, so the corners have more room than the middle.

### Implementation (2026-11-18)

- A click into the outer face (no drag) flips, collapses or creates like in any other cell; a drag
  still pans. The right-click face menu is unchanged.
- Menus: canvas cell -> pairs ("1 3"; with only one pair its options directly) -> options; graph
  pair -> cells (with only one cell its options directly) -> options; hypergraph hit triples ->
  cells (one triple: its cells directly). A level with a single option is skipped: such an entry is
  that option. Options are the cell description with a star after the two pushed sides
  (`cellDescription(f, marked)`), no brackets. Hovering an entry highlights its cell(s) in yellow
  and the two sides of a create in orange. Escape or a click outside closes the menu.
- Tests: `ActionsUiTest` (outer triangle flip and outer create by clicks, the "!" in a corner, pair ->
  options and cell -> options submenus, star labels, hover highlight with sides, Escape).

### Claude's choices (to confirm)

- Corner rule: the four canvas corners moved 28 px inwards; of those that lie in the outer face,
  the one farthest from the curves (distance to points sampled along all curves). No corner in the
  outer face (zoomed far in): no "!".
- Submenu = a second column inside the same popup, to the right of the entries, opened by pointing
  at (or clicking) a group entry, with a drawn ">" on group entries. The column has its room from
  the start (an empty area until a group is pointed at), so the menu does not move or grow under
  the pointer when a submenu opens. Pointing at a single-option entry of the first column closes
  the submenu.
- Group entries: canvas pair "1 3"; a pair with one option keeps the label "1 3" (a click does it,
  pointing at it highlights its sides). Graph: a cell with several options shows its plain
  description (no stars); a cell with one option shows that option's starred description.
  Hypergraph: triple "1 3 5"; pointing at it highlights all its triangle cells.
- The canvas heading names the pair when there is only one ("Create a digon of 1 3"). The submenu
  column repeats the group entry as its heading. Entries of the outer face carry " (outer face)"
  everywhere (canvas too). Collapse entries in the graph menu are never grouped (a pair has at most
  one collapsible digon anyway).
- Escape: the menu takes the keyboard focus and closes on Escape itself (besides the popup's own
  dismissal); a click outside closes it without acting on the canvas.
- A click in empty space (the outer face) that moves less than 4 px is a click, so it acts on the
  outer face; dragging pans as before.
- Highlight of the two sides: orange `#FFB300`, 10 px wide under the curves. The highlight stays
  until the pointer is on another entry or the menu closes.
- Not tested by clicks: a canvas cell with one pair and several options (options directly). No such
  cell occurs among the connected arrangements with n <= 5, nor after up to four digon creates on
  them. The graph case (one cell, several options) is tested.
- Note on the example in the request: "1 2 2 1 ..." has two consecutive sides on circle 2, which a
  cell cannot have (two sides of one circle meet only at a crossing of two circles); the star
  notation is used as given.

## 2026-11-18: Digon create, actions in the graph views, triangle hypergraph

### Request (Manfred)

"What is missing is the digon-create flip (digon collapse works already)." In the intersection graph,
draw the edge of a pair that could create a digon dashed. Put a wide yellow stripe behind the edge of
every pair i,j that can do a digon create or a digon collapse, and make it clickable so that a click
performs the flip. Add a view "Triangle hypergraph": the n vertices on a circle as in the
intersection graph, but instead of edges draw the triangle cells i,j,k of the arrangement (a 3-uniform
hypergraph). A triple with several triangle cells is drawn twice as strong. Clicking a triangle flips it.

### Decisions (Manfred's answers, 2026-11-18)

- Digon create: two circles i,j that do not cross and both have an edge on a common cell; pushing
  one across the other gives two new crossings and a new digon. Inverse of digon collapse.
- Canvas: hovering a cell where an action is possible shows a "!" in the cell. A triangle flips and
  a digon collapses on click as before. A cell with exactly one digon create flips on click; a cell
  with several create options opens a menu to choose which pair to merge.
- Intersection graph: dashed edge for a non-crossing pair that can create a digon (non-crossing
  pairs that cannot stay undrawn). Wide yellow stripe behind every pair that can create or collapse.
  Ambiguous pairs (several cells to create through, or several digons to collapse) get a stripe twice
  as strong. Click on a pair: unique -> the flip happens; ambiguous -> a menu to choose the cell.
  No "!" in the graph views.
- Triangle hypergraph: own widget/menu item named "Triangle hypergraph"; vertices as in the
  intersection graph; one triangle per triple that bounds a triangle cell; a triple with two or more
  triangle cells is drawn twice as strong (no further scaling). Triangles are filled transparent, so overlaps add up
  and many triangles are visible as a darker area (the whole n-gon may be covered). A click collects all triangles under
  the pointer: a single triple with a single cell flips directly, otherwise a menu lists every hit
  triple with its cells.
- Cells in menus are described by the circles of their boundary edges in cyclic order, always
  separated by spaces, e.g. "1 2 1 3 1 3 1 4 1 4 1 5 1 5". Hovering a menu entry highlights that cell in the
  canvas.

### Implementation (2026-11-18)

- Core: `DigonCreate(face, i, j, dartI, dartJ)`, `digonCreates()` / `digonCreatesIn(f)` (every face,
  every non-crossing pair with a side on it, every choice of those sides), `digonCreate(op)`: each of
  the two sides gets two new entries `-o, +o` in list order (`o` the other circle, negated if the
  other side is a backward dart). `CellActions` (per arrangement): creates per face and pair,
  collapsible digons, triangles per triple. `cellDescription(f, marked)`.
- Tests: `DigonCreateTest` (every create of the n <= 4 sets, all of `n5-connected-all`, samples of the
  others up to n = 14: valid, +2 crossings, +2 faces, one digon of the pair, p2 + 1 minus the digons
  across the two sides, collapse of the new digon gives the exact sequences back; collapse then create
  gives the original back exactly (up to list rotation) through the face the digon merged into),
  `ActionsUiTest` (clicks). Sample sets: every set with n <= 4 or at most 30 members and
  `n5-connected-all` in full, about 25 members of the others up to n = 14.

- Finding: a pair never has two collapsible digons. Two digons of one pair use three or four of its
  four arcs, so one circle crosses no other one and a collapse would cut it off. So "several digons
  to collapse" does not occur; double stripes and graph menus come from creates only (the code
  handles collapses generally; `DigonCreateTest` checks this on all samples).

### Claude's choices (to confirm)

- "Possible" means the flip succeeds: a digon whose collapse is refused (the arrangement would fall
  apart) gets no "!", no stripe and is not counted for ambiguity.
- Outer face: (superseded by the entry "Outer face clickable" above: the outer face is clickable on
  the canvas like every other cell, with its "!" in a corner.) The graph views include the outer face (creates through it, a triangle as outer face); in
  menus it is marked " (outer face)", and its highlight is a thick yellow line along its boundary.
- Ambiguous = more than one option: in the canvas a cell with two creates of the same pair (one of
  the circles has several sides on it) opens the menu too; in the graph such a pair is "several
  cells to create through" (double stripe, menu).
- Menu texts (the brackets and the canvas entries are superseded by the stars and submenus of the
  entry above): canvas heading "Create a digon", entries `1 3: [1] 2 [3] 2` (pair, then the cell with
  the two sides of the create in brackets). Graph: heading "Create a digon of 1 3" or "Collapse a
  digon of 1 3", entries the cells (creates with the two sides in brackets). Hypergraph: heading
  "Flip a triangle", entries `1 2 3: 1 3 2` (triple, then the cell). Equal entries get " (1)",
  " (2)", ... The cell description starts at its lexicographically smallest rotation, in the
  boundary order of the face (face to the right of its darts).
- Highlight of a hovered menu entry: yellow `#FFD600` at alpha 0.53 filled over the cell (model 1
  digon: a yellow disc around its touching dot).
- "!": a drawn badge (dark teal disc of radius 9 px with a white bar and dot, no font), at the grid
  point of the cell farthest from its boundary; for a model 1 digon 16 px above the touching dot.
- Intersection graph: stripe `#FFD600` at alpha 0.4, 10 dp wide; twice as strong = drawn twice.
  Dashed edge 5 dp dash / 4 dp gap, same color as the solid edges. A click hits the nearest striped
  pair within 8 dp of its edge.
- Triangle hypergraph: fill orange `#FB8C00` at alpha 0.18 with a thin outline at alpha 0.4, a triple
  with >= 2 triangle cells drawn twice. Above it "p3 triangles on k triples". A click on a point in a
  single triangle of a triple with one cell flips; otherwise a menu of all hit triples and cells.
- Status after a create: "Created a digon of i and j".
- Menu order: canvas create menu by pair (i, then j); graph menu by face; hypergraph menu by triple.
- "Triangle hypergraph" sits after "Intersection graph" in the toolbar chips and the View menu.
- The canvas "!" sits at the grid point farthest from the boundary (24 x 24 grid over the face); for
  a face too thin for the grid, the middle of its widest horizontal chord.
- The right-click face menu is unchanged (no create entries there; see open questions).

### Extra requests (Manfred, 2026-11-18)

- Web header subtitle "Arrangement viewer" instead of "Arrangements of pseudocircles".
- Toolbar status separator "  ·  " as in PoCoView instead of "   |   " (replaces the ASCII-only
  rule of phase 3a for this character; checked to render on the web).

### Open questions

- Should the right-click face menu also list the digon creates of the face?
- Should creates through the outer face be possible on the canvas? (Answered: yes, see above.)

## 2026-11-17: Broad tests

### Request (Manfred)

"write sensible broad tests, like in the other repos: examples, features, buttons, dialogs, everything
that is implemented".

### Decisions and interpretations

- Every example member goes through all text forms; drawings: all of n <= 5 (LayoutTest), for
  n >= 6 lists up to 25 fully, longer ones sampled (first, last, three in between).
- Every menu item and every widget / dialog button is clicked once with an assertion on its effect,
  except those that open the system file dialog (not drivable in a test; the state side of saving and
  opening is tested).
- Copy in the tests goes to a fake clipboard, never the real one.
- `jsTest` stays out of `scripts/test.sh` (mocha's 2 s limit per test; see doc/DEVELOPMENT.md).
- Overview per area: doc/DEVELOPMENT.md, "What the tests cover".

## 2026-11-17: Phase 3b, widgets, dialogs, help

### Request (Manfred, via the phase plan)

- Widgets (columns, toggled in the toolbar and the View menu, remembered): Properties (n, crossings,
  faces, p-vector with p2 and p3 prominent, non-intersecting pairs, classes connected / intersecting /
  digon-free / pseudo great circles / cylindrical, Krupp / NonKrupp triples); Sequences (editable,
  one line per circle, Apply validates with Linhart-Ortner, reason in the error dialog, unapplied
  draft counts as unsaved); Encoding (model 1 sparse6 if intersecting, else a note why not; model 2
  sparse6; editable with Apply, Copy); Intersection graph (K_n on a circle, labels 1..n in the circle
  colors, edge ij iff i and j cross, small fixed size); Layout (max iterations, eps, Model 1/2,
  Reset to defaults).
- Examples dialog (Arrangement menu, first item, and from Welcome): the core groups as a tree, each
  set a leaf; the selected set shows description, size and for lists a member chooser (number
  1..size, previous / next); Load; no "Loading..."; state kept between openings; drawn tree arrows.
- Import / Export (sequences, model 1 / model 2 sparse6; import detects `{` / `:`), Open / Save file
  (JSON with name + sequences, or text) with PoCoView's "Save changes?" flow for Load / Import /
  Open / close / Cmd+Q; Export SVG.
- Help: General, Widgets, Formats, Keyboard shortcuts, About ArrView (generated licenses, website,
  papers). Plain short ASCII texts, a HelpClaimsTest. Welcome dialog like PoCoView.

### Decisions and interpretations

- Unsaved = the arrangement differs from the one at the last load or save, or a widget draft differs
  from the current text (compared live, as PoCoView does). **All three editors** (sequences, model 1,
  model 2) count as drafts, not only the sequences: an unapplied sparse6 edit would be lost the same
  way. Drafts stay when the arrangement changes on the canvas (as in PoCoView); applying a stale
  draft replaces the arrangement (undoable).
- Applying a draft is one undo step; text that decodes to the current arrangement just drops the draft.
- Sequences widget: the text format with one circle per line, keys right-aligned
  (`{1: [...],` / ` 2: [...]}`); lines do not wrap, the field scrolls sideways. The sparse6 fields
  wrap. Copy copies what the field shows (the draft, if any).
- Model 1 sparse6 is offered for every intersecting arrangement (also n = 2), while the Model 1
  drawing needs a face with 3 or more sides (so not n = 2), as decided in phase 3a.
- Saved files: JSON `{"name": ..., "sequences": [[...], ...]}` (list i for circle i, entries as in
  the text format) or the sequences text (`.txt`). Open file / Import read JSON (quoted key after
  `{`), sequences (`{` or `[`) or a sparse6 line (model 1 tried first, then model 2). An imported
  arrangement without a name is called "imported"; a JSON name wins over the file name.
- Examples: everything collapsed at first; a leaf's details show "n = N, M arrangements" and, for
  lists, `< [#] > of M`; an out-of-range number shows "1 to M" and disables Load. Loading a member
  names it `<set> #<i>`.
- Properties: "connected" is always yes (disconnected input is rejected). Krupp / NonKrupp count the
  triples of pairwise crossing circles.
- Intersection graph: 240 dp, vertex 1 on top, clockwise; "k of n(n-1)/2 pairs cross" above it.
- Layout settings are remembered like the other display settings. Fields apply while typing when the
  value is valid (max. iterations >= 1, eps > 0); no upper bound on max. iterations (Manfred).
- Export dialog: format chips Sequences / Model 1 sparse6 / Model 2 sparse6 (model 1 disabled if not
  intersecting) instead of PoCoView's dropdown. Export SVG uses the drawing of the current
  arrangement and model (disabled while it is computed), 1000 x 1000, colors as on the canvas.
- About: website link, the EJC page of Linhart-Ortner, the two Felsner-Scheucher papers as plain
  citations (no DOI links, to avoid wrong links), build line, license texts. Feedback address and
  mailto as in PoCoView.
- The Welcome "Don't show again" label toggles the checkbox too (in PoCoView only the box does).
- Copy uses `LocalClipboardManager` like PoCoView; its deprecation warning stays visible (the new
  `LocalClipboard` needs platform-specific clip entries).

## 2026-11-17: Phase 3a, app shell and drawing

### Request (Manfred, via the phase plan)

- App shell ported from PoCoView: theme, menus (MenuButton, one open menu, one-shot press guard,
  Escape), split pane with draggable dividers, scrollbars, BigDialog, preferences, file open/save,
  `isWeb`; header in the menu bar (bold "ArrView", web-only subtitle "Arrangements of
  pseudocircles"); toolbar row with the status at the right (name, n, short message; info green,
  fades after 3 s); widget columns next to / below the canvas. Undo/Redo (Ctrl+Z / Ctrl+Y) for
  arrangement changes.
- Drawing: the iterated weighted Tutte embedding of draw7.sage / draw3.sage (paper: weights
  `p(A(f1)) + p(A(f2)) + q(|uv|/j)`, `p(x) = x^4`, `q(x) = x^2/10`, outer face on a regular
  polygon, iterate until the weight change is below eps or max iterations), plain Kotlin solver.
  Model 1 (primal graph, digons as touchings, intersecting only) and model 2 (vertex-edge-face
  graph, always). Default view model 1 if possible. Outer face: largest face (or draw7's maximal
  symmetry if cheap); right-click a face, "Make outer face". Smooth curves, one color and a label
  per circle; triangles and digons filled; hover highlight. Layout off the UI thread, cancellable,
  never crashing.
- Click a triangle: flip; click a digon: collapse ("the arrangement would fall apart" if refused);
  undoable; re-layout keeping the outer face if it still exists. Zoom/pan as in PoCoView.
- Start with `Examples.start`. No "Loading..." anywhere; no text glyphs that need web fallback fonts.

### Decisions and interpretations

- **Weights: the sage code, not the paper's formula.** Taken literally (outer polygon on the unit
  circle, weights exactly `A(f1)^4 + A(f2)^4 + (|uv|/j)^2/10`), the paper's formula collapses the
  start example: after 10 iterations the smallest face has area 0 and the interior vertices end
  up in the corners of the outer polygon. draw7.sage converges (smallest / largest face area
  0.031 / 0.144 for the start example), so ArrView implements draw7.sage: plain Tutte embedding
  first (weights `1e-6`), then `w <- w + 0.1 (|uv|^2 - w) + c * sum (j A(f))^4` over the faces of
  `uv`, with `c = 1` in model 1 (draw7.sage) and `c = 0.001` in model 2 (draw3.sage). Stop when the
  normalized weight vector changes by less than eps. **To be confirmed by Manfred.**
- Settings (in `AppState.layoutSettings`, UI in phase 3b): max iterations 5 (Manfred, 2026-11-17;
  sage uses 100), eps
  `1e-8` (draw3.sage; draw7.sage has `1e-10`). With these weights the change rarely drops below
  eps, so mostly all iterations run; with 100 iterations n = 6 takes 3 ms (model 1) / 21 ms (model 2) on the JVM,
  n = 14 13 / 118 ms, the largest example (Füredi–Palásti n = 42, model 2) 1.9 s.
- Safeguards not in sage: weights below `1e-12` times the largest are raised to it, non-finite ones
  become the largest; a solve with a non-finite result is dropped and the iteration stops. The
  linear system is solved by Jacobi-preconditioned conjugate gradients, warm-started from the
  previous embedding.
- **Outer face: largest face first, symmetry breaks ties.** A largest face (model 1: no digon), and
  among the largest ones the one with the most symmetries (automorphisms of the arrangement, mirror
  images included, mapping the face to itself; draw7.sage's criterion, computed on the
  combinatorial map, cheap), then the first. Maximal symmetry alone picks a triangle for the start
  example, which leaves large empty regions; the largest face (a quadrangle) looked better.
- **Curves: interpolating cubic Bezier pieces, not the paper's B-spline.** The paper takes a
  2-subdivision (points at distance `d(v)` <= 1/3 of the shortest edge at `v`) and a B-spline,
  which does not pass through the crossings. ArrView draws every arc between two crossings as one
  cubic Bezier piece through the crossings, so that the face fills and the hit tests follow the
  curves exactly. The tangent at a crossing is parallel to the line through its two neighbors on
  the circle and shortened by the turn there (factor `(1 + cos(turn)) / 2`, so sharp turns stay
  sharp, which keeps the curves inside the outer polygon); handles are a third of the chord. With
  short handles as in the paper (`d(v)`) the curves looked pinched and wavy. In model 2 the arc
  vertices only steer the tangents (curves through them zigzag), except on the sides of a digon,
  where the curve passes through them so the two sides stay apart (n = 2).
- Model 1 digons: both crossings of a digon are drawn at the middle of its (single) edge, both
  curves tangent to that edge, so they touch there; a small blue dot marks the touching point, a
  click within 10 px collapses the digon. Model 1 needs an intersecting arrangement with a face of
  at least 3 sides (not n = 2); otherwise model 2 is drawn and the Model 1 chip is disabled. The
  model chosen in the menu / toolbar is remembered (also across sessions); after a digon collapse
  the drawing falls back to model 2, and model 1 returns with undo.
- Labels: per circle at the middle of one of its longer pieces (at least half the longest),
  farthest from the center, at least 0.15 times the drawing radius away from earlier labels.
- Colors: 12 distinct circle colors (cycled for n > 12); triangles light orange, digons light
  blue, other faces unfilled; the outer face is never filled.
- Interaction: left click on a bounded triangle flips it, on a digon collapses it, other faces do
  nothing; a click into the outer face does nothing (empty space is for panning; superseded on
  2026-11-18: the outer face acts like the other cells). Right-click (or
  Ctrl+click on the Mac) on any face, the outer one included, opens its menu: "Flip triangle",
  "Collapse digon", "Make outer face" (not for the current outer face, not for digons in model 1).
- Outer face after a change: the face drawn outside before the change stays outside if it still
  exists (same sides: circle, crossing entry and direction of every side), otherwise the default.
  Undo / redo restore the arrangement with its outer face. The outer face choice itself is not an
  undo step (view only).
- An edited arrangement keeps its name with " (modified)" until it equals the loaded one again.
- The drawing is computed in a background job (one Tutte embedding per step, `yield()` in
  between, so the single-threaded web UI stays responsive); a change cancels it. The previous
  drawing stays until the new one is done; clicks on it are ignored while it shows another
  arrangement. The last 32 drawings are cached (undo / redo and model switches are instant).
- Menus (phase 3a): Arrangement (Open file..., Save file...), Edit (Undo, Redo), View (Fit, Zoom
  in / out, Model 1 / Model 2, widgets, layout auto / portrait / landscape). Examples and Help
  followed in phase 3b. Open file reads intersection sequences or a sparse6 line (model 1, else
  model 2); Save file writes the sequences (`<name>.txt`). Keys: Ctrl/Cmd+Z undo, Ctrl/Cmd+Shift+Z
  and Ctrl/Cmd+Y redo, + / - zoom, 0 / Home fit, Escape closes a menu.
- Toolbar: "Drawing" chips Model 1 / Model 2, "Widgets" chips, the status
  `name   |   n = 6   |   message` (the label "Widgets" was removed 2026-12-08, see that entry). Only ASCII in UI texts ("...", "|", "x"); the menu checkmarks
  are drawn paths.
- First widget: Properties (n, faces, p3, p2, non-intersecting pairs, class, p-vector), a minimal
  one so the widget columns work; phase 3b adds the other widgets.

## 2026-11-17: First version, arrangements of pseudocircles

### Request (Manfred, summarized)

A web app (Kotlin Multiplatform + Compose, like PoCoView; GitHub Pages) to explore arrangements of
pseudocircles interactively. Later possibly a general "ArrView" with modes for lines (y = kx + d, no
vertical lines), pseudolines, circles (center, radius) and pseudocircles. Focus now: pseudocircles,
with the data of the pseudocircles website / the results folders.

- Drawing like `draw7` (iterated weighted Tutte embedding, smooth curves), faces colored.
- Click a triangle: combinatorial triangle flip. Click a digon: the digon flips over, the two
  pseudocircles become disjoint (only if the arrangement stays connected).
- Show the intersection orders (like the λ matrix in PoCoView) and the sparse6 string; both are
  editable (unlike λ in PoCoView, the combinatorics is the whole data here). Invalid input is
  rejected with an explanation (validity: Linhart–Ortner).
- Properties: p-vector (p2, p3, … ; p2 and p3 are the most relevant), number of non-intersecting
  pairs, and an intersection graph widget: K_n straight-line drawing, vertices labeled 1..n, edge
  ij only if circles i and j cross.
- Not only pairwise intersecting arrangements: connected ones too (model 2). No touchings as
  a concept of their own; digons may be drawn as touchings (as in the old model 2 drawings).
- Model 1 <-> model 2: conversion and switching the drawing between both (intersecting / great
  only; connected only model 2).
- Examples prepared from the results folder, grouped:
  - pseudo great circles (all triples Krupp)
  - intersecting + digon-free
  - intersecting (model 1)
  - connected (model 2)
  General (disconnected) arrangements are left out on purpose.
- Settings for the layout (iterations etc.); goal: nice pictures, not many iterations.
- Header like ksat / PoCoView: "ArrView" + web-only subtitle.
- Concepts may be taken over from PoCoView (GUI), ksat-chess (loading from strings), the old
  sage programs and rusty-arrangements.

### Sources

- Old sage code: `~/github/research/pca/pseudocircles/computations/` (`program/basics.py`,
  `program/draw7.sage`, `program_py3/`, `model2_program/` incl. `convert_to_model2.sage`,
  `convert_back_to_model1.sage`, `model2basics.sage`, `draw3.sage`), public subset in
  `~/github/pseudocircle-arrangements-tools/pseudocircles_intersecting/`.
- Rust port: `~/github/rusty-arrangements` (intersection sequences, faces, triangle flip,
  canonical form, sparse6 + model 2 decoding in `scripts/probe/model2.rs`).
- Validity: Linhart–Ortner, EJC 11 (2004) #R30, in `~/github/research/pca/literature`.
- Website: https://www3.math.tu-berlin.de/diskremath/pseudocircles/ (formats on `?show=information`).
- Drawing method: Felsner & Scheucher, "Arrangements of Pseudocircles: Triangles and Drawings",
  Section "Iterated Tutte Embeddings".

### Decisions and interpretations (first version)

- Repo `~/github/ArrView`, origin `git@github.com:manfredscheucher/ArrView.git` (Manfred pushes).
  Web dev-server port 8611. Subtitle: "Arrangements of pseudocircles".
- Internal data: the signed intersection sequences per pseudocircle (as in rusty-arrangements and
  Linhart–Ortner). Everything else (primal graph, faces, model 1 / model 2 graphs, sparse6) is
  computed from them.
- Formats read and written: intersection sequences (`{1: [2, -2, 3, -3], ...}`), model 1 sparse6
  (dual graph, intersecting only), model 2 sparse6 (primal-dual graph; the website's encoding with
  one pendant leaf per face; the old hub encoding is read as well).
- Validity of edited sequences (Linhart–Ortner, EJC 11 (2004) #R30): Def. 2.4 (i)–(iii) (allowed
  and unique entries, `+k` in list `i` iff `-i` in list `k`), Def. 2.5 (v) (two circles cross
  twice or not at all), Def. 2.4 (iv) (connected), Def. 5.1 / Thm. 5.4 (consistent) and Thm. 4.3
  for genus 0 (Euler characteristic `V - E + F = 2`, which alone decides representability on the
  sphere). Every rejection names the condition and the circles/entries involved. Thm. 4.5 (ii)
  ("some crossing is not within any circle") is not used: it characterizes drawings in the plane
  with all circles oriented counterclockwise, while here orientations are arbitrary (the first
  version used it and wrongly rejected mirror images and flips).
- sparse6 strings written by ArrView (model 1 and model 2) use an arbitrary vertex numbering, so they
  are equal to the research/website strings (sage `canonical_label().sparse6_string()`) only up to
  isomorphism. Open point for the UI phase: canonical labeling of exported strings, if wanted.
- Ortner's 4-tuple criterion (Manfred: checking all 4-tuples suffices, given a cyclic order per
  pseudocircle, to know that a description is an arrangement of pseudocircles): the source is not
  available locally, so it is NOT implemented. It awaits the source from Manfred.
- Drawing: model 1 view = iterated weighted Tutte embedding of the primal graph (digons as
  touchings); model 2 view = the same on the vertex-edge-face graph (digons as real 2-gons). The
  outer face can be chosen (default: as in draw7, maximal symmetry or the largest face).
- Bundled examples (phase 2): compiled into the app, no runtime loading. The data files are in
  `composeApp/examples/` (copied by `scripts/import_examples.py`, sources in
  `doc/DEVELOPMENT.md`); the Gradle task `generateExamples` embeds them as strings; the catalog
  (names, groups, descriptions) is `core/Examples.kt`. Lists are stored compactly as the original
  sparse6 lines and decoded on demand, members addressed by index ("#17 of 278"), so large lists
  need no tree rows. Raw data: 505 KB (limit ~2 MB).
- Example names: `n<N>-<class>-<description>`, class `great`, `digonfree` (intersecting and
  digon-free), `intersecting` or `connected`; a list member is `<name> #<index + 1>`.
- Example groups and contents (all complete lists unless "some"):
  - Pseudo great circles: n = 3..8 (1, 1, 1, 4, 11, 135).
  - Intersecting, digon-free: n = 3..6 (1, 2, 14, 2131). n = 6 is 140 KB, so it is included.
  - Intersecting: n = 2..5 (1, 2, 8, 278).
  - Connected (model 2): n = 3..5 (3, 21, 984), 208 KB.
  - Triangle minimizing (website `?show=triangles`, digon-free): n = 3..9 all, n = 10..14 some (the
    317 for n = 10 included, 81 KB after conversion to sparse6).
  - Triangle maximizing: the website files (n = 5: 12 triangles digon-free and 13 with a digon,
    n = 6: 20, n = 7: 28 and 29, n = 8: 37 and n = 9: 48, the last two "some").
  - Füredi–Palásti construction: n = 6, 12, ..., 42 (one each).
  - Named: Krupp, NonKrupp, 3-Chain (typed in as sequences), the non-circularizable ones of the
    website (n = 5 numbers 1–4, n = 6 numbers 1–3 digon-free), `n6_nonr_all_triangles_krupp_number2`,
    `n6_nonr_edelsbrunnerramos` and the Pappus one (n = 9). `n6_edelsbrunner_nonr` is left out: it is
    isomorphic to `n6_nonr_edelsbrunnerramos` (checked once with a probe; the file is not bundled).
- Start example (TO BE CONFIRMED by Manfred, who said "something like the N6 triangle"):
  `n6-digonfree-nonr-8-triangles` = `n6_nonr_number1_8triangles`, the non-circularizable digon-free
  arrangement of 6 pseudocircles with 8 triangles. The tests show it is the only digon-free
  arrangement of 6 pseudocircles with 8 triangles (the same as the website's triangle minimizer
  `all6_df_8_triangles`), so "N6 triangle" (N₆^Δ) most likely means it. Alternatives: the four
  triangle maximizers `n6-digonfree-20-triangles` (one of them a great-circle arrangement) and
  `n6-intersecting-nonr-all-triangles-krupp`.
