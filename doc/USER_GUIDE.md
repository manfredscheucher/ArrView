# ArrView user manual

ArrView is a viewer for arrangements of pseudocircles. You change an arrangement by flipping
triangles, collapsing and creating digons, and look at its combinatorial properties. It runs in the
browser (https://scheucher.dev/ArrView/) and as a desktop app; both work the same unless noted.

![ArrView with the Intersections and Triangles widgets](img/overview.png)

## Basics

- An arrangement of pseudocircles is a set of simple closed curves where every two meet at most
  twice and cross at each meeting point. Only the combinatorics counts. ArrView shows connected
  arrangements: the union of the curves is connected.
- A face with 3 sides is a triangle (light orange), one with 2 sides a digon (light blue).
- Circles are numbered from 1; the color scheme gives each a color.
- The drawing is computed in the background; until it is done, the previous one stays.

## The screen

- Menu bar: Arrangement, Edit, View, Help.
- Toolbar: the widget buttons, the arrows `<` `>` for files and example sets with several
  arrangements, and the status: name, n and the last message. Warnings stay until the next message,
  other messages fade.
- A notice bar above the canvas shows one-line notices (model switch, several arrangements loaded)
  with "Don't show again" and a close button.
- Canvas: the drawing. Widgets: next to or below the canvas.

At the first start a Welcome dialog says what ArrView is for; "Don't show again" turns it off.
The web version needs WebGL (hardware acceleration).

## Load arrangements

All in the Arrangement menu.

**Examples…** lists the bundled arrangements as a tree. Families are at the top, then Database
(all arrangements of each class for small n, one group per class), Combinatorial properties, Non-circularizable and
Circularizability unknown. Combinatorial properties has the minimum number of triangles, triangle-saturated
arrangements, the maximum number of triangles, the maximum number of digons, digongraphs and Misc (Koester's
arrangement). Families generate a construction (e.g. Füredi–Palásti) for the n you choose; the triangle
families are also listed in their groups. A group with one set is shown as that set, except Misc and Circularizability unknown. Entries are
named as in the papers, with sub- and superscripts (N₆^tri, N₆^c8:1), otherwise "n = 6" or "n = 6, 8
triangles" (n and what tells it apart from the other entries of its group); the status line names a loaded
example the same way, after its group ("Minimum number of triangles, 10 triangles"). A selected entry has an "i": what
it is, and under "Literature:" its papers ("Felsner, Scheucher 2017, Arrangements of pseudocircles: on
circularizability"; the year of the first arXiv version), linked. Load opens the whole set at its first arrangement; < and > in the toolbar
step through it. A loaded family has its n in the toolbar ("n: − 16 +"): stepping or typing another n
loads the family at that n (undo goes back). Blanc's family is offered for n = 4, 6, 10, 16, 18, 22, 24,
28, 30, 34, 42 (his construction up to the cap 42; Blanc 2008, The best polynomial bounds for the number of
triangles in a simple arrangement of n pseudo-lines); the n field skips the others. The feedback box at the bottom has a mail address for
interesting arrangements.
In the browser the address bar links to the loaded example, e.g.
`?example=n6-intersecting-circularizability-unknown&number=12`, or `?example=fueredi-palasti&n=17` for a
family; opening the link shows it again.

![Examples dialog](img/examples.png)

**Import…** reads pasted text; the format is detected (see [File formats](#file-formats)).

**Open file…** reads `.json`, `.txt`, `.enc`, `.mod1s6`, `.mod2s6` and `.s6`.

Loading is one undo step. If the arrangement has unsaved changes, ArrView first asks "Save changes?"
(Save JSON, Save text, Discard, Cancel); on the desktop also when closing. An unapplied edit in the
Encoding widget is never saved.

### Several arrangements

A file, a pasted text or an example set can hold several arrangements; one is shown at a time.
`<` `>` in the toolbar, PageUp/PageDown or `,` and `.` step through them, and a notice says how many
were loaded. Edits are kept when you switch; switching clears the undo history.

## View

- Zoom: mouse wheel, pinch, `+`/`-`. Pan: drag, or two fingers. Fit: View > Fit, Home or `0`.
- Until you zoom or pan, the drawing refits when the canvas changes size.
- **View > Sphere (3D)** shows any arrangement on a sphere, where no face is the outer one. The back
  side shows through the sphere, its curves dashed and its crossings as dots. Drag to rotate, wheel or pinch to zoom, arrow keys turn it, `0`
  or **Reset view** resets. It stays on while you load or step through examples (edits happen in the
  plane). **Back to plane** or Esc returns.

## Change the arrangement

| Face | Click |
|---|---|
| Triangle | flip it |
| Digon | collapse it (refused if the arrangement would fall apart) |
| Face where two non-crossing circles both have a side | create a digon |

The outer face works the same. A "!" appears in the face under the mouse when a click does
something (for the outer face in a corner of the canvas). Several digon creates open a menu.

- In menus a face is written as the circles of its sides in order, e.g. `1 2 1 3`. For a digon
  create, a star marks the two sides that are pushed together, e.g. `1* 2 3* 2`.
- Pointing at an entry highlights its face in yellow and those two sides in orange.
- Several ways to create a digon of circles i < j are listed along circle i, then along circle j.

![The ways to create a digon of 3 and 4](img/digon-create.png)

**Face menu**: right-click a face (Ctrl+click on a Mac, long press on touch screens): Flip triangle,
Collapse digon, one "Create digon i j" per pair, and Make outer face.

Undo and Redo are in the Edit menu; they also take back Make outer face.

### Remove a circle, insert a new one

**Circle menu**: right-click an arc, the piece of a circle between two crossings: Insert pseudocircle
here and Remove circle i.

- **Remove circle i**: the circles after it move down by one. It is grayed out if the rest would
  fall apart ("would disconnect the arrangement") or only one circle would be left ("needs at least
  2 circles").
- **Insert pseudocircle here** starts insert mode. The arc pieces the new curve can cross next pulse
  in orange; click one to cross it. When an orange ring pulses at the start point, click it to close
  the curve; the new circle becomes circle n+1. Only moves that still allow closing are offered.
- **Undo step** in the bar, Backspace or Ctrl+Z take back the last crossing; **Cancel** or Esc leave
  insert mode without a change.

### Pseudolines

For an arrangement of great pseudocircles the circle menu of circle i also has **View arrangement of
pseudolines**. Circle i becomes the line at infinity: the other circles are drawn as pseudolines on one side
of it (only the crossings there), and the 2n - 2 crossings on circle i form a regular polygon, the outer
face of a Tutte embedding; the two ends of a pseudoline are opposite corners. It is only a view: **Back to
pseudocircles** in the bar or Esc returns, and loading or editing ends it. Otherwise the entry is grayed out
("needs great pseudocircles"). Example: Non-circularizable > n = 9, Ringel.

## Widgets

The toolbar buttons and the View menu show and hide the widgets. View > Layout: auto (by window
width), portrait (below the canvas) or landscape (next to it). Dividers can be dragged. Opening more
than "Max. widgets" closes the least recently clicked one.

### Properties

n, crossings, faces, non-intersecting pairs, Krupp and NonKrupp triples, the p-vector (pk = faces
with k sides), and the classes intersecting, digon-free, pseudo great circles and cylindrical.
Symmetries: how many maps of the arrangement on the sphere onto itself there are, split into
rotations and mirrored ones, e.g. `48 (24 rotations, 24 mirrored)` for the Krupp (check needed).

### Encoding

The sequences, the model 1 sparse6 (intersecting arrangements only) and the model 2 sparse6. Edit
one and press Apply; ArrView checks the conditions of Linhart and Ortner and says why invalid text is
rejected. Revert goes back, Copy copies.

![Encoding widget](img/encoding.png)

### Intersections

The intersection graph: an edge where two circles cross. A dashed edge: the two circles do not cross
but can create a digon. A yellow stripe marks every pair that can create or collapse a digon; click
it to do it. Below: "possible digon creates (k): 1 3 (x2), 2 4" and the same for collapses; each
entry is a link, a click does what a click on the pair does.

### Triangles

The triangle hypergraph: a transparent triangle for every triple of circles that bounds a triangle
face. Click one to flip it; a menu appears if there are several. A triple is written ascending ("Flip
a triangle of 1 2 3"). Below: "possible triangle flips (k): ..."; click an entry to flip.

### Settings

- Display: Color scheme (Incremental, the default, hues by halving the gaps on the color wheel,
  independent of n; Standard, a fixed list of 12 colors; rainbow and rainbow2, computed from n) and
  Line width (0.5 to 8 px, default 5). Export SVG uses both.
- Widgets: Max. widgets (default 2).
- Layout, for the drawing only: Visualization (model 2, the default, or model 1) and Max. iterations
  (at least 1, default 50).
- Reset to defaults resets all of them. Settings, open widgets, dividers and layout are remembered.

### Visualization

- Model 2 (primal-dual graph, default): works for every connected arrangement, digons are regions.
- Model 1 (primal graph, legacy): needs a 3-connected graph (always the case for intersecting
  arrangements of at least 3 circles, only for some connected ones). A digon's circles touch at a
  blue dot.

Choosing model 1 shows the notice "Model 1 is the legacy view." If model 1 cannot show the
arrangement or its drawing fails, ArrView switches to model 2 and says so in the notice bar.
Help > Visualization shows the primal, dual and primal-dual graph of the start example.

![Help, Visualization](img/visualization.png)

## Save and export

- **Save file…**: Save JSON or Save text writes all arrangements of the file or set, with your edits.
- **Export…**: the arrangement as Sequences, Model 1 sparse6 (intersecting only) or Model 2
  sparse6, with Copy.
- **Export SVG…** saves the whole drawing as shown.

## Help

The Help menu has short pages (General, Visualization, Widgets, Formats, Keyboard shortcuts, Further
reading) and About ArrView (source code, literature, version, licenses, feedback).

## Keyboard and mouse

| Key or gesture | Action |
|---|---|
| Esc | close the open menu; in insert mode cancel the new circle; leave the sphere or pseudoline view |
| Ctrl+O | open a file |
| Ctrl+S | save to a file |
| Ctrl+Z | undo |
| Backspace | in insert mode undo the last step |
| Ctrl+Shift+Z or Ctrl+Y | redo |
| + / - | zoom in / out |
| Home or 0 | fit |
| Arrow keys | turn the sphere |
| PageUp or , | previous arrangement of a file or example entry |
| PageDown or . | next arrangement of a file or example entry |
| Click a face | flip, collapse or create a digon |
| Right-click or long press | the menu of a face or an arc |
| Drag / wheel or pinch | pan / zoom (on the sphere: rotate / zoom) |

On a Mac, Cmd works like Ctrl and Ctrl+click like a right-click. While you type in a field or a menu
is open, only Esc, Ctrl+O and Ctrl+S work.

## File formats

- Sequences: `{1: [2, -2, 3, -3], 2: [...], ...}`. List i has the crossings along circle i in its
  orientation: +j where circle j crosses it from right to left, -j the other way.
- Model 1 sparse6: the dual graph of an intersecting arrangement, in nauty's sparse6 format.
- Model 2 sparse6: the primal-dual graph plus a leaf at every face vertex; works for every connected
  arrangement. The older encoding with marker hubs is read too.
- The published data (Help > Further reading) uses both sparse6 forms; the vertex numbering may differ.
- JSON: `{"name": ..., "n": ..., "sequences": [[...], ...]}`; `"mod1s6"` or `"mod2s6"` work instead of
  `"sequences"`. `"crossingColors"` (`R`, `G`, `B` per entry) colors the crossings.

Several arrangements: one per line, a JSON list, or a set object
`{"name": ..., "arrangements": [{...}, ...]}` like the example files. Save JSON writes such a set
object, Save text the sequences separated by an empty line.
