package org.bytefred.arrview.ui

import org.bytefred.arrview.core.ThreeCircles
import org.bytefred.arrview.core.Arrangement
import org.bytefred.arrview.core.BlancFamily
import org.bytefred.arrview.core.DrawModel
import org.bytefred.arrview.core.Examples
import org.bytefred.arrview.core.FAMILIES
import org.bytefred.arrview.core.FileFormat
import org.bytefred.arrview.core.LOAD_EXTENSIONS
import org.bytefred.arrview.core.LayoutSettings
import org.bytefred.arrview.core.arrangementFile
import org.bytefred.arrview.core.values
import org.bytefred.arrview.core.canBeOuter
import org.bytefred.arrview.core.cellDescription
import org.bytefred.arrview.core.digonCreates
import org.bytefred.arrview.core.hasModel1
import org.bytefred.arrview.core.parseJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the Help pages state, checked against the code (as PoCoView's HelpClaimsTest). */
class HelpClaimsTest {
    private val pages = HelpPage.entries.associateWith { helpText(it).joinToString(" ") }

    /** doc/USER_GUIDE.md (the tests run in composeApp/). */
    private val guide: String = File("../doc/USER_GUIDE.md").readText()

    /** [guide] with its line breaks as spaces (sentences wrap). */
    private val flatGuide: String = guide.replace(Regex("\\s*\n\\s*"), " ")

    private fun assertSays(page: HelpPage, claim: String) =
        assertTrue(claim in pages.getValue(page), "Help ${page.title} should say \"$claim\"")

    @Test
    fun onlyAscii() {
        for ((page, text) in pages) {
            // plus "…" (menu entries that open a dialog), "−" and accented letters (Füredi), as in plainText
            val bad = text.filter { it.code !in 32..126 && it != '…' && it != '−' && !it.isLetter() }
            assertEquals("", bad, "non-ASCII characters on the Help page ${page.title}")
        }
    }

    @Test
    fun everyWidgetIsExplained() {
        for (w in Widget.entries) assertSays(HelpPage.WIDGETS, "${w.label}: ")
    }

    @Test
    fun layoutDefaults() {
        assertSays(HelpPage.WIDGETS, "Max. iterations, default ${LayoutSettings().maxIterations}.")
        assertSays(HelpPage.WIDGETS, "Widgets: Max. widgets, default ${AppState.DEFAULT_MAX_WIDGETS}.")
        assertTrue("eps" !in pages.getValue(HelpPage.WIDGETS), "eps is not in the GUI")
    }

    @Test
    fun modelNames() {
        assertSays(HelpPage.WIDGETS, "Visualization, default \"${DrawModel.MODEL2.option}\", and Max. iterations")
        assertSays(HelpPage.GENERAL, "The drawing is model 2 by default")
    }

    @Test
    fun makeOuterFaceCanBeUndone() {
        assertSays(HelpPage.GENERAL, "The Edit menu has Undo and Redo; Make outer face can be undone like a flip.")
        val s = AppState(CoroutineScope(Dispatchers.Default))
        fun outer(): Int? = runBlocking { s.awaitLayout() }.let { s.outerFace }
        val before = outer()
        val other = s.arrangement.faces.indices.first { it != before && s.arrangement.canBeOuter(it, s.model) }
        s.makeOuterFace(other)
        assertEquals(other, outer())
        s.undo()
        assertEquals(before, outer())
        s.redo()
        assertEquals(other, outer())
    }

    @Test
    fun visualizationPage() {
        for (kind in GraphKind.entries) assertSays(HelpPage.VISUALIZATION, kind.title)
        assertSays(HelpPage.VISUALIZATION, "the start example, the digon-free arrangement of 6 pseudocircles with 8 triangles.")
        assertEquals(8, Examples.start.arrangement().triangleCount)
        assertSays(HelpPage.VISUALIZATION, "Papers: Help > Further reading.")
        assertSays(HelpPage.VISUALIZATION, "up to Max. iterations times, set in the Settings widget.")
        // the papers are on Help > Further reading
        assertTrue(FURTHER_READING.all { it.second.startsWith("https://") })
        // every paper given as a source behind an "i" has its line there
        val urls = FURTHER_READING.map { it.second }.toSet()
        val sources = Examples.sets.flatMap { it.links } + FAMILIES.flatMap { it.references }
        for (link in sources) assertTrue(link.url in urls, link.citation)
    }

    @Test
    fun signConvention() {
        // "+j in list i and -i in list j are the same crossing": every +j in list i has its -i in list j
        val krupp = Arrangement.krupp()
        for (i in 0 until krupp.n) for (e in krupp.list(i)) if (e > 0) assertTrue(-(i + 1) in krupp.list(e - 1))
        assertSays(HelpPage.FORMATS, "So +j in list i and -i in list j are the same crossing.")
    }

    @Test
    fun arrangementMenuItems() {
        // the menu itself: MenusAndDialogsUiTest.theMenusHaveTheirItems
        for (item in ARRANGEMENT_MENU) assertSays(HelpPage.GENERAL, item)
        for (item in ARRANGEMENT_MENU) assertTrue("**$item**" in guide, "USER_GUIDE.md: Arrangement menu $item")
        assertTrue("short pages (${HelpPage.entries.joinToString(", ") { it.title }}) and About ArrView" in flatGuide, "USER_GUIDE.md: Help menu")
    }

    @Test
    fun model1NeedsAThreeConnectedGraph() {
        assertSays(
            HelpPage.VISUALIZATION,
            "It needs a 3-connected graph, with a digon's two arcs as one edge: always the case for intersecting " +
                "arrangements of at least 3 circles, only for some connected ones. Otherwise, or if the drawing fails, " +
                "ArrView switches to model 2.",
        )
        assertTrue("always the case for intersecting arrangements of at least 3 circles, only for some connected ones" in flatGuide)
        var someConnected = false
        for (set in Examples.sets.filter { it.n <= 5 }) for (i in 0 until set.size) {
            val arr = set.arrangement(i)
            val name = set.memberName(i)
            if (arr.isIntersecting && arr.n >= 3) assertTrue(arr.hasModel1, "$name: intersecting, n >= 3")
            if (arr.hasModel1) assertTrue((arr.isIntersecting && arr.n >= 3) || arr.primalIsThreeConnected, name)
            if (arr.hasModel1 && !arr.isIntersecting) someConnected = true
        }
        assertTrue(someConnected, "some non-intersecting arrangement has model 1")
    }

    @Test
    fun faceColors() {
        assertSays(HelpPage.GENERAL, "Triangles are filled light orange, digons light blue.")
        assertTrue(helpText(HelpPage.GENERAL).first().startsWith("$PSEUDOCIRCLES_INTRO ArrView shows connected arrangements: the union of the curves is connected."))
        // the welcome is one short line; the intro stays in Help > General
        assertTrue(WELCOME_TEXT.startsWith("Arrangements of pseudocircles: load one under Arrangement > Examples"))
        assertTrue(PSEUDOCIRCLES_INTRO !in WELCOME_TEXT)
        assertTrue(WELCOME_TEXT.all { it.code in 32..126 }, "ASCII only")
        // orange: red > green > blue; blue: blue on top; both light
        assertTrue(TRIANGLE_FILL.red > TRIANGLE_FILL.green && TRIANGLE_FILL.green > TRIANGLE_FILL.blue)
        assertTrue(DIGON_FILL.blue > DIGON_FILL.red && DIGON_FILL.blue > DIGON_FILL.green)
        for (c in listOf(TRIANGLE_FILL, DIGON_FILL)) assertTrue(minOf(c.red, c.green, c.blue) > 0.6f, "$c is light")
    }

    @Test
    fun shortcutsAreTheHandledKeysAndTheUserGuideHasTheSame() {
        // the keys themselves: CanvasInteractionUiTest (undoRedoShortcuts, zoomAndFitKeys, shortcutsAreOff...)
        val lines = helpText(HelpPage.SHORTCUTS)
        for (line in listOf("Esc: close the open menu; in insert mode cancel the new circle; leave the sphere or pseudoline view", "Ctrl+Z: undo", "Backspace: in insert mode undo the last step", "Ctrl+Shift+Z or Ctrl+Y: redo", "+ / -: zoom in / out", "Home or 0: fit")) {
            assertTrue(line in lines, line)
            val (key, action) = line.split(": ")
            assertTrue("| $key | $action |" in guide, "USER_GUIDE.md: $line")
        }
        assertTrue("PageUp or ,: previous arrangement of a file or example entry" in lines)
        assertTrue("PageDown or .: next arrangement of a file or example entry" in lines)
        assertTrue("| PageUp or , | previous arrangement" in guide && "| PageDown or . | next arrangement" in guide, "USER_GUIDE.md: PageUp / PageDown")
        assertSays(HelpPage.SHORTCUTS, "On a Mac, Cmd works like Ctrl")
        assertTrue("On a Mac, Cmd works like Ctrl and Ctrl+click like a right-click." in flatGuide)
        // the sphere view (keys: SphereUiTest)
        assertSays(HelpPage.GENERAL, "View > Sphere (3D) shows any arrangement on a sphere")
        assertTrue("**View > Sphere (3D)** shows any arrangement on a sphere" in flatGuide, "USER_GUIDE.md: sphere view")
        // the key rows of the guide's table (before the mouse rows) are exactly the Help's keys
        val guideKeys = guide.substringAfter("## Keyboard and mouse").lines().filter { it.startsWith("| ") }
            .map { it.split(" | ").first().removePrefix("| ") }.drop(1).takeWhile { !it.startsWith("Click") }
        val helpKeys = lines.filter { ": " in it && !it.startsWith("Mouse") }.map { it.substringBefore(": ") }
        assertEquals(helpKeys, guideKeys)
    }

    @Test
    fun userGuideLayoutDefaults() {
        val d = LayoutSettings()
        assertTrue("Visualization (model 2, the default, or model 1) and Max. iterations (at least 1, default ${d.maxIterations})" in flatGuide)
        assertTrue("Line width (0.5 to 8 px, default 5)" in flatGuide)
        assertEquals(0.5f..8f, AppState.LINE_WIDTH_RANGE)
        assertEquals(5f, AppState.DEFAULT_LINE_WIDTH)
        assertEquals(listOf("Incremental", "Standard", "rainbow", "rainbow2"), ColorScheme.entries.map { it.label })
        assertTrue(
            "Color scheme (Incremental, the default, hues by halving the gaps on the color wheel, independent of n; " +
                "Standard, a fixed list of 12 colors; rainbow and rainbow2, computed from n)" in flatGuide,
        )
    }

    @Test
    fun listsBelowTheGraphs() {
        // the Help examples are in the format of the lists
        assertEquals("possible digon creates (3): 1 3 (x2), 2 4, 2 5", possibleList("digon creates", listOf(listOf(0, 2) to 2, listOf(1, 3) to 1, listOf(1, 4) to 1)))
        assertSays(HelpPage.WIDGETS, "possible digon creates (3): 1 3 (x2), 2 4, 2 5. (x2) marks a pair with 2 ways.")
        assertEquals("possible triangle flips (3): 1 2 3 (x2), 1 2 4, 3 4 6", possibleList("triangle flips", listOf(listOf(0, 1, 2) to 2, listOf(0, 1, 3) to 1, listOf(2, 3, 5) to 1)))
        assertSays(HelpPage.WIDGETS, "possible triangle flips (3): 1 2 3 (x2), 1 2 4, 3 4 6; click an entry to flip it")
        assertSays(HelpPage.WIDGETS, "The entries are links: a click does what a click on the pair in the graph does")
        assertTrue("a click does what a click on the pair does" in flatGuide)
        assertEquals("possible digon collapses (0): none", possibleList("digon collapses", emptyList()))
        assertTrue("\"possible digon creates (k): 1 3 (x2), 2 4\"" in flatGuide)
    }

    @Test
    fun triplesAscendingFacesOriented() {
        assertTrue("A triple is written ascending (\"Flip a triangle of 1 2 3\")." in flatGuide)
        assertEquals("Flip a triangle of 1 2 3", triangleHeading(listOf(listOf(2, 0, 1))))
        assertEquals("Flip a triangle", triangleHeading(listOf(listOf(0, 1, 2), listOf(0, 1, 3))))
    }

    @Test
    fun examplesDialog() {
        assertSays(HelpPage.GENERAL, "Examples… lists the bundled arrangements by property.")
        assertSays(HelpPage.GENERAL, "Families, at the top, generates a construction for the n you choose.")
        // Blanc's covered n as the family offers them, in Help, the user guide and the family's (i)
        val blanc = "n = ${BlancFamily.values.joinToString()}"
        assertSays(HelpPage.GENERAL, "Blanc's family is offered for $blanc (his construction up to the cap ${BlancFamily.maxN})")
        assertTrue(blanc in guide.replace(Regex("\\s+"), " "), "user guide: $blanc")
        assertTrue(blanc in BlancFamily.description, "description: $blanc")
        assertEquals(FAMILIES_KEY, "Families")
        // the guide names the top level: Families, Database, then the other supergroups (one of a single
        // group by that group's title)
        val others = Examples.supergroups.drop(1).map { sg -> Examples.groupsIn(sg).singleOrNull()?.title ?: sg.title }
        assertEquals("Database", Examples.supergroups.first().title)
        assertTrue(
            "Families are at the top, then Database (all arrangements of each class for small n, one group per class), " +
                others.dropLast(1).joinToString(", ") + " and " + others.last() + "." in flatGuide,
            "USER_GUIDE.md: Examples top level",
        )
    }

    @Test
    fun settingsWidget() {
        assertSays(
            HelpPage.WIDGETS,
            "Incremental, the default, halves the gaps on the color wheel; Standard has 12 fixed colors; " +
                "rainbow and rainbow2 depend on n.",
        )
        assertEquals(listOf("Incremental", "Standard", "rainbow", "rainbow2"), ColorScheme.entries.map { it.label })
        assertEquals("Incremental", ColorScheme.DEFAULT.label)
        assertSays(HelpPage.WIDGETS, "line width, default 5 px; Export SVG… uses both.")
        assertSays(HelpPage.WIDGETS, "Reset to defaults resets everything in the widget.")
    }

    @Test
    fun savedFileFormat() {
        assertSays(HelpPage.FORMATS, "Save file… writes JSON {\"name\": ..., \"n\": ..., \"sequences\": [[...], ...]}, list i for circle i")
        val json = arrangementFile("x", Arrangement.krupp(), FileFormat.JSON)
        val root = parseJson(json) as Map<*, *>
        assertEquals(listOf("name", "n", "sequences"), root.keys.toList())
        assertEquals(Arrangement.krupp().lists.map { l -> l.map { it.toLong() } }, root["sequences"])
        // the sequences example of the Formats page is a real arrangement (the NonKrupp)
        val example = "{1: [2, -2, 3, -3], 2: [...], ...}"
        assertSays(HelpPage.FORMATS, example)
        val nonKrupp = ThreeCircles.nonKrupp
        assertTrue(nonKrupp.toString().startsWith(example.substringBefore(" 2:")))
    }

    @Test
    fun flipsInTheGraphViewsAndTheMenuNotation() {
        assertSays(HelpPage.GENERAL, "Click a face where two non-crossing circles both have a side to create a digon;")
        assertSays(HelpPage.GENERAL, "A \"!\" appears in the face under the mouse")
        assertSays(HelpPage.GENERAL, "Pointing at a menu entry highlights its face in yellow")
        assertSays(HelpPage.GENERAL, "A star marks the two sides a digon create pushes together.")
        assertSays(HelpPage.GENERAL, "for the outer face it appears in a corner of the canvas.")
        assertTrue("\"Create digon i j\" per pair" in flatGuide && "listed along circle i" in flatGuide, "USER_GUIDE.md: right-click creates, order")
        assertSays(HelpPage.GENERAL, "highlights its face in yellow and those two sides in orange.")
        // orange: red > green > blue
        assertTrue(HIGHLIGHT_SIDE.red > HIGHLIGHT_SIDE.green && HIGHLIGHT_SIDE.green > HIGHLIGHT_SIDE.blue)
        assertSays(HelpPage.WIDGETS, "A dashed edge: the two circles do not cross but can create a digon.")
        assertSays(HelpPage.WIDGETS, "A yellow stripe marks every pair")
        assertSays(HelpPage.WIDGETS, "A triple with two or more triangle faces is twice as strong.")
        // yellow: red and green high, blue low; transparent so overlaps add up
        for (c in listOf(STRIPE_COLOR, HIGHLIGHT_FILL)) assertTrue(c.red > 0.9f && c.green > 0.8f && c.blue < 0.2f && c.alpha < 1f, "$c is yellow")
        assertTrue(HYPEREDGE_FILL.alpha < 0.5f)
        // the example of the user guide is a real starred option: the chain 1-2-3 (1 and 3 do not cross)
        val chain = Arrangement.parse("{1: [2, -2], 2: [1, -1, 3, -3], 3: [2, -2]}")
        val entries = chain.digonCreates().map { op -> chain.cellDescription(op.face, setOf(op.dartI, op.dartJ)) }
        val example = "1* 2 3* 2"
        assertTrue(example in entries, "$entries")
        assertTrue("`$example`" in guide, "USER_GUIDE.md: create menu example")
        assertTrue("## Triangles" in guide && "A dashed edge: the two circles do not cross but can create a digon." in flatGuide, "USER_GUIDE.md: graph views")
    }

    @Test
    fun circleMenuAndInsertMode() {
        // the labels of the canvas (CircleEditUiTest clicks them)
        for (claim in listOf("Insert pseudocircle here and Remove circle i", "Undo step, Backspace or Ctrl+Z", "Cancel or Esc")) {
            assertSays(HelpPage.GENERAL, claim)
        }
        for (claim in listOf("Insert pseudocircle here and Remove circle i", "\"would disconnect the arrangement\"", "\"needs at least 2 circles\"",
            "**Undo step** in the bar, Backspace or Ctrl+Z", "**Cancel** or Esc")) {
            assertTrue(claim in flatGuide, "USER_GUIDE.md: $claim")
        }
    }

    @Test
    fun plainText() {
        // as PoCoView: ASCII only, plus "…" (menu entries that open a dialog), "−" (the menus use both, and
        // the web font has them) and accented letters (names such as Füredi); no "…." (a menu item ending a sentence)
        val texts = pages.mapKeys { it.key.title } +
            mapOf(
                "Welcome" to WELCOME_TEXT, "About" to "$ABOUT $SOURCE_CODE_LINE", "Papers" to PAPERS.joinToString(" "),
                "Further reading" to FURTHER_READING.joinToString(" ") { it.first },
            )
        for ((where, text) in texts) {
            assertEquals("", text.filter { it.code !in 32..126 && it != '…' && it != '−' && !it.isLetter() }, "non-ASCII characters in $where")
            assertTrue("…." !in text && "...." !in text, "\"….\" in $where")
        }
        assertSays(HelpPage.WIDGETS, "possible digon creates (3): 1 3 (x2), 2 4, 2 5.")
    }

    @Test
    fun aboutNamesAllThreeOperations() {
        assertTrue("triangle flips, digon collapses and digon creates" in ABOUT)
        assertTrue(ABOUT.startsWith("ArrView is a Kotlin viewer"))
    }

    @Test
    fun helpPagesAreReferredToAsHelpMenuPaths() {
        for ((page, text) in pages) {
            assertTrue("Help page" !in text && "page Visualization" !in text, "Help ${page.title}: write Help > X")
            // every "Help > X" names a Help menu entry
            val entries = HelpPage.entries.map { it.title } + "About ArrView"
            for (m in Regex("Help > ").findAll(text)) {
                val rest = text.substring(m.range.last + 1)
                assertTrue(entries.any { rest.startsWith(it) }, "Help > ${rest.take(20)} is no Help menu entry")
            }
        }
    }

    @Test
    fun openFileExtensions() {
        assertEquals(listOf("json", "txt", "enc", "mod1s6", "mod2s6", "s6"), LOAD_EXTENSIONS)
        assertSays(HelpPage.FORMATS, "Open file… accepts .json, .txt, .enc, .mod1s6, .mod2s6 and .s6 files.")
        assertTrue("`.json`, `.txt`, `.enc`, `.mod1s6`, `.mod2s6` and `.s6`" in flatGuide)
    }

    @Test
    fun layoutModesOfTheViewMenu() {
        assertEquals(listOf("auto", "portrait", "landscape"), LayoutMode.entries.map { it.name.lowercase() })
        assertSays(HelpPage.WIDGETS, "View > Layout: auto puts them next to the canvas in a wide window and below it in a narrow one, portrait always below, landscape always next to it.")
        assertSays(HelpPage.WIDGETS, "Layout, for the drawing only: Visualization")
    }
}
