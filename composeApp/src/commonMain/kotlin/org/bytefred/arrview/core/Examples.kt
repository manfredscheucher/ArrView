package org.bytefred.arrview.core

/** The pseudocircles website (most of the bundled data comes from it). */
const val PSEUDOCIRCLES_WEBSITE = "https://www3.math.tu-berlin.de/diskremath/pseudocircles/"

/**
 * A paper behind a set or family: its [title], [authors] ("Felsner, Scheucher", "Chiu et al." for more
 * than three) and [year] (of the first arXiv version, else of the publication), linked to [url] (the
 * arXiv abs page, else the DOI). In the files a link is `{"title", "authors", "year", "url"}`, the same
 * in PoCoView and RotSysView.
 */
data class ExampleLink(val title: String, val url: String, val authors: String? = null, val year: Int? = null) {
    /** The line under "Literature:": "Felsner, Scheucher 2017, Arrangements of pseudocircles: on circularizability". */
    val citation: String get() = if (authors == null || year == null) title else "$authors $year, $title"
}

/**
 * A property an example can have. A file stores the ones all its members share (`"properties"`,
 * checked by `ExamplesTest`); the Examples dialog no longer shows them as tags (spec 2026-12-16, the
 * Properties widget shows them).
 */
enum class ExampleProperty(val label: String, val holds: (Arrangement) -> Boolean) {
    GREAT("great", { it.isGreat }),
    INTERSECTING("intersecting", { it.isIntersecting }),
    DIGON_FREE("digon-free", { it.isDigonFree });

    companion object {
        fun of(label: String): ExampleProperty = entries.firstOrNull { it.label == label } ?: error("unknown property '$label'")
    }
}

/**
 * A top-level node of the examples tree (`composeApp/examples/index.json`, `"supergroups"`), e.g.
 * Database or Non-circularizable. [id] is unique among the supergroups. It has no links: those belong
 * to the sets.
 */
class ExampleSupergroup(
    val id: String,
    val title: String,
    /** One or two short sentences, or null. */
    val description: String?,
    /** Not yet approved by Manfred (`"checkNeeded": true`, doc/CHECK_NEEDED.md): the heading carries the tag. */
    val checkNeeded: Boolean = false,
) {
    override fun toString() = id
}

/**
 * A group of bundled examples inside its [supergroup] (in display order, as in the index). [id] is
 * unique among all groups (the loader checks it, see [Examples.group]). It has no links: those belong
 * to the sets.
 */
class ExampleGroup(
    val supergroup: ExampleSupergroup,
    val id: String,
    val title: String,
    /** One or two short sentences, or null. */
    val description: String?,
    /** Generated families that belong here too (`"families"`: ids of [FAMILIES]), listed before the sets. */
    val families: List<ArrangementFamily> = emptyList(),
    /** Not yet approved by Manfred (`"checkNeeded": true`): its heading (or its lone leaf) carries the tag. */
    val checkNeeded: Boolean = false,
    /** Shown as a node even with a single set (`"showHeader": true`, Misc); otherwise a group of one set is that set. */
    val showHeader: Boolean = false,
) {
    override fun toString() = "${supergroup.id}/$id"
}

/**
 * A bundled file of arrangements (often just one), PoCoView's example format: a JSON object with
 * the metadata and the arrangement's encoding (`"sequences"`, `"mod1s6"` or `"mod2s6"`, maybe
 * `"crossingColors"`), or for several the list `"arrangements"` of such objects. Members are
 * addressed by their index `0 until size` and decoded on demand.
 *
 * Names follow `n<N>-<class>-<description>` with the class `great`, `digonfree` (intersecting and
 * digon-free), `intersecting` or `connected`; they name a loaded arrangement. A member of a list is
 * named `<name> #<index + 1>`. The dialog shows the [label]. A file listed in several groups gives one
 * [ExampleSet] per listing (with that [group]), so a selection belongs to one leaf.
 */
class ExampleSet internal constructor(
    /** The file below `composeApp/examples/`. */
    val path: String,
    val name: String,
    val group: ExampleGroup,
    /** Number of pseudocircles of every member. */
    val n: Int,
    /**
     * Short, understandable without the description (the tree shows it): the paper's name with
     * sub- and superscripts as `N_{6}^{c8:1}` (rendered by `nameText`), else `n = k` or
     * `n = k, <what tells it from its siblings>`.
     */
    val label: String,
    /** One or two short sentences. */
    val description: String,
    /** Its literature: papers, at least one (the info's "Literature:" lines). */
    val links: List<ExampleLink>,
    /**
     * Where the data comes from (a path below `~/github/research/pca/pseudocircles/`, `data/` below
     * `~/github/research/pca/`), null if typed in.
     */
    val source: String?,
    /** The arrangement objects of the members. */
    private val members: List<Map<*, *>>,
    /** The properties all members share (`"properties"`). */
    val properties: Set<ExampleProperty> = emptySet(),
    /** Former names (`"aliases"`): example links with them still open this set. */
    val aliases: List<String> = emptyList(),
) {
    private val decoded = HashMap<Int, NamedArrangement>()

    private fun member(index: Int): NamedArrangement = decoded.getOrPut(index) {
        try {
            jsonArrangement(members[index], n)
        } catch (e: InvalidArrangementException) {
            error("$path, arrangement ${index + 1}: ${e.message}")
        }
    }

    /** Number of members. */
    val size: Int get() = members.size

    /** The stored encoding of member [index]: a sparse6 string, or the sequences in the text format. */
    fun text(index: Int): String {
        val o = members[index]
        return (o[JsonEncoding.MODEL1.key] ?: o[JsonEncoding.MODEL2.key]) as? String ?: member(index).arrangement.toString()
    }

    /** Member [index], decoded. */
    fun arrangement(index: Int): Arrangement = member(index).arrangement

    /** Whether the members come with colors of their crossings. */
    val hasColors: Boolean get() = members.any { CROSSING_COLORS_KEY in it }

    /** The color word of every crossing entry of member [index] (in the order of its sequences), or null. */
    fun colors(index: Int): List<String>? = member(index).colors

    /** The name of member [index]: the set's name, with `#<index + 1>` for lists. */
    fun memberName(index: Int): String = if (size == 1) name else "$name #${index + 1}"

    /** The position of member [index] in the list, like `#17 of 278`. */
    fun position(index: Int): String = "#${index + 1} of $size"

    /**
     * What the status line calls it: the paper's name, else what the label says besides n after the
     * title of its group (of its supergroup where the group title is itself "n = ..."), e.g.
     * "Minimum number of triangles, 10 triangles", "Intersecting", "Non-circularizable, Ringel".
     */
    val displayName: String
        get() {
            if (!label.startsWith("n = ")) return label
            val context = if (group.title.startsWith("n = ")) group.supergroup.title else group.title
            return context + label.removePrefix("n = $n")
        }
}

/** A member of an [ExampleSet]. */
data class ExampleRef(val set: ExampleSet, val index: Int) {
    val name: String get() = set.memberName(index)

    fun arrangement(): Arrangement = set.arrangement(index)
}

/**
 * The catalog of bundled examples (`composeApp/examples/index.json`): supergroups, their groups, the
 * sets of each group. Data provenance and the schema: `doc/DEVELOPMENT.md`.
 */
object Examples {
    /** The supergroups in display order. */
    val supergroups: List<ExampleSupergroup>

    /** All groups, supergroup after supergroup, in display order. */
    val groups: List<ExampleGroup>

    /** Every listing of a file: the sets of every group, in the order of the index. */
    private val listings: List<ExampleSet>

    /** All sets, one per file (the first listing of a file listed twice), in the order of the index. */
    val sets: List<ExampleSet>

    init {
        val index = jsonObject(parseJson(bundled(INDEX)), INDEX)
        val supergroups = ArrayList<ExampleSupergroup>()
        val groups = ArrayList<ExampleGroup>()
        val files = ArrayList<Pair<ExampleGroup, String>>()
        for (s in index.list("supergroups", INDEX)) {
            val so = jsonObject(s, INDEX)
            checkNoLinks(so)
            val sg = ExampleSupergroup(
                so.string("id", INDEX), so.string("title", INDEX), so.optString("description", INDEX), so.flag("checkNeeded", INDEX),
            )
            require(supergroups.none { it.id == sg.id }) { "$INDEX: supergroup id '${sg.id}' twice" }
            supergroups += sg
            for (g in so.list("groups", INDEX)) {
                val go = jsonObject(g, INDEX)
                checkNoLinks(go)
                val families = (go["families"]?.let { go.list("families", INDEX) } ?: emptyList<Any?>()).map { id ->
                    FAMILIES.firstOrNull { it.id == id } ?: error("$INDEX: no family '$id'")
                }
                val group = ExampleGroup(
                    sg, go.string("id", INDEX), go.string("title", INDEX), go.optString("description", INDEX), families,
                    go.flag("checkNeeded", INDEX), go.flag("showHeader", INDEX),
                )
                groups += group
                val paths = go.list("files", INDEX).map { it as? String ?: error("$INDEX: file names must be strings") }
                require(paths.size == paths.toSet().size) { "$INDEX: a file twice in '$group'" }
                for (p in paths) files += group to p
            }
        }
        checkGroupIds(groups)
        // a file listed twice is parsed once; its "group" names one of the groups or supergroups listing it
        val parsed = HashMap<String, Map<*, *>>()
        val listings = files.map { (group, path) ->
            val o = parsed.getOrPut(path) { jsonObject(parseJson(bundled(path)), path) }
            val titles = files.filter { it.second == path }.flatMap { listOf(it.first.title, it.first.supergroup.title) }
            require(o["group"] in titles) { "$path: \"group\" is none of $titles" }
            parseSet(path, o, group)
        }
        this.supergroups = supergroups
        this.groups = groups
        this.listings = listings
        this.sets = listings.distinctBy { it.path }
    }

    /** The index file: the supergroups with their groups and files. */
    const val INDEX = "index.json"

    /** One listing of an example file ([o], parsed) in [group]: the metadata and the members (decoded on demand). */
    private fun parseSet(path: String, o: Map<*, *>, group: ExampleGroup): ExampleSet {
        val n = (o["n"] as? Long)?.toInt() ?: error("$path: \"n\" must be a number")
        val members = o["arrangements"]?.let { list ->
            (list as? List<*>)?.map { jsonObject(it, path) }?.takeIf { it.isNotEmpty() }
                ?: error("$path: \"arrangements\" must be a list of objects")
        } ?: listOf(o)
        return ExampleSet(
            path, o.string("name", path), group, n, o.string("label", path), o.string("description", path),
            links(o, path), o["source"] as String?, members, properties(o, path),
            (o["aliases"]?.let { o.list("aliases", path) } ?: emptyList<Any?>()).map { it as? String ?: error("$path: aliases must be strings") },
        )
    }

    /** The optional "properties" of [o]: labels of [ExampleProperty]. */
    private fun properties(o: Map<*, *>, file: String): Set<ExampleProperty> =
        (o["properties"]?.let { o.list("properties", file) } ?: emptyList<Any?>()).map {
            ExampleProperty.of(it as? String ?: error("$file: properties must be strings"))
        }.toSet()

    private fun bundled(path: String): String =
        GeneratedExamples.FILES[path]?.joinToString("") ?: error("example file $path is not bundled")

    private fun jsonObject(v: Any?, file: String): Map<*, *> = v as? Map<*, *> ?: error("$file: expected a JSON object")

    private fun Map<*, *>.string(key: String, file: String): String = this[key] as? String ?: error("$file: \"$key\" must be a string")

    private fun Map<*, *>.optString(key: String, file: String): String? =
        if (this[key] == null) null else this[key] as? String ?: error("$file: \"$key\" must be a string")

    /** An optional boolean, false if missing. */
    private fun Map<*, *>.flag(key: String, file: String): Boolean =
        if (this[key] == null) false else this[key] as? Boolean ?: error("$file: \"$key\" must be true or false")

    private fun Map<*, *>.list(key: String, file: String): List<*> = this[key] as? List<*> ?: error("$file: \"$key\" must be a list")

    /** The optional "links" of [o]. */
    private fun links(o: Map<*, *>, file: String): List<ExampleLink> = (o["links"]?.let { o.list("links", file) } ?: emptyList<Any?>()).map {
        val l = jsonObject(it, file)
        val year = if (l["year"] == null) null else (l["year"] as? Long)?.toInt() ?: error("$file: \"year\" must be a number")
        ExampleLink(l.string("title", file), l.string("url", file), l.optString("authors", file), year)
    }

    /** Links belong to the sets: a supergroup or group ([node], from the index) with "links" is refused. */
    internal fun checkNoLinks(node: Map<*, *>) {
        require("links" !in node) { "$INDEX: '${node["id"]}' has links; links belong to the sets" }
    }

    /** The supergroup with the given [id]. */
    fun supergroup(id: String): ExampleSupergroup = supergroups.first { it.id == id }

    /** Group ids are unique among all groups, not only within a supergroup ([group] looks a group up by its id alone). */
    internal fun checkGroupIds(groups: List<ExampleGroup>) {
        val twice = groups.groupBy { it.id }.values.firstOrNull { it.size > 1 } ?: return
        error("$INDEX: group id '${twice[0].id}' twice (in ${twice.joinToString { "'${it.supergroup.id}'" }})")
    }

    /** The group with the given [id] (group ids are unique among all groups, see [checkGroupIds]). */
    fun group(id: String): ExampleGroup = groups.single { it.id == id }

    /** The groups of [supergroup], in display order. */
    fun groupsIn(supergroup: ExampleSupergroup): List<ExampleGroup> = groups.filter { it.supergroup == supergroup }

    /** The set with the given [name] or former name (its first listing), or null. */
    fun byName(name: String): ExampleSet? = sets.firstOrNull { it.name == name } ?: sets.firstOrNull { name in it.aliases }

    /** The sets of [group], in catalog order. */
    fun inGroup(group: ExampleGroup): List<ExampleSet> = listings.filter { it.group == group }

    /**
     * What the status line calls the arrangement [name]: a bundled set's [ExampleSet.displayName], a
     * generated family member's family name (the status line adds n), else [name] (a file).
     */
    fun displayName(name: String): String =
        sets.firstOrNull { it.name == name }?.displayName
            ?: FAMILIES.firstOrNull { f -> f.values.any { f.arrangementName(it) == name } }?.name
            ?: name

    /** The example shown at start (to be confirmed by Manfred, see doc/SPEC.md). */
    val start: ExampleRef get() = ExampleRef(byName("n6-digonfree-nonr-8-triangles")!!, 0)
}
