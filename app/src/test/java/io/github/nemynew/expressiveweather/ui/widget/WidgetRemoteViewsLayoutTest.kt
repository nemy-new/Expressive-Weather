package io.github.nemynew.expressiveweather.ui.widget

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node

class WidgetRemoteViewsLayoutTest {

    private val allowedRemoteViewTags = setOf(
        "FrameLayout",
        "LinearLayout",
        "RelativeLayout",
        "GridLayout",
        "TextView",
        "ImageView",
        "Button",
        "ImageButton",
        "ProgressBar",
        "Chronometer",
        "AnalogClock",
        "TextClock",
        "CheckBox",
        "RadioButton",
        "RadioGroup",
        "Switch",
        "ViewFlipper",
        "ListView",
        "GridView",
        "StackView",
        "AdapterViewFlipper",
        "ViewStub"
    )

    @Test
    fun allWidgetLayouts_useOnlyRemoteViewsAllowedTags() {
        val candidateRoots = listOf(
            File("src/main/res"),
            File("app/src/main/res")
        )
        val resDir = candidateRoots.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/res from ${File(".").absolutePath}")

        val layoutDirs = resDir.listFiles { file ->
            file.isDirectory && (file.name == "layout" || file.name.startsWith("layout-"))
        }?.toList().orEmpty()

        val widgetXmlFiles = layoutDirs.flatMap { dir ->
            dir.listFiles { f -> f.isFile && f.name.startsWith("widget_") && f.name.endsWith(".xml") }
                ?.toList()
                .orEmpty()
        }

        assertTrue("Expected widget_*.xml files under $resDir", widgetXmlFiles.isNotEmpty())

        val factory = DocumentBuilderFactory.newInstance()
        val violations = mutableListOf<String>()

        for (file in widgetXmlFiles) {
            val doc = factory.newDocumentBuilder().parse(file)
            collectDisallowedTags(doc.documentElement, file.name, violations)
        }

        assertTrue(
            "Found tags not supported by Android RemoteViews (causes InflateException / 'Can't load widget'):\n" +
                violations.joinToString("\n"),
            violations.isEmpty()
        )
    }

    @Test
    fun allWidgetLayouts_excludeDataSourceAndRadarAttributionViews() {
        val candidateRoots = listOf(
            File("src/main/res/layout"),
            File("app/src/main/res/layout")
        )
        val layoutDir = candidateRoots.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/res/layout from ${File(".").absolutePath}")

        val factory = DocumentBuilderFactory.newInstance()
        for (fileName in listOf("widget_weather_radar.xml", "widget_weather_radar_tall.xml")) {
            val file = File(layoutDir, fileName)
            assertTrue("Missing $fileName", file.isFile)
            val doc = factory.newDocumentBuilder().parse(file)
            val radarContainer = findElementById(doc.documentElement, "@+id/widget_radar_container")
            assertTrue("Expected widget_radar_container in $fileName", radarContainer != null)

            val radarMap = findElementById(radarContainer!!, "@+id/widget_radar_map")
            assertTrue("Expected widget_radar_map inside widget_radar_container in $fileName", radarMap != null)

            val radarAttr = findElementById(doc.documentElement, "@+id/widget_radar_attribution")
            assertTrue("Expected widget_radar_attribution to be removed in $fileName", radarAttr == null)
        }

        val widgetLayouts = layoutDir.listFiles { f ->
            f.isFile && f.name.startsWith("widget_") && f.name.endsWith(".xml")
        }?.toList().orEmpty()
        assertTrue("Expected widget_*.xml files under $layoutDir", widgetLayouts.isNotEmpty())
        for (file in widgetLayouts) {
            val doc = factory.newDocumentBuilder().parse(file)
            val sourceAttr = findElementById(doc.documentElement, "@+id/widget_source_attribution")
            assertTrue("Expected widget_source_attribution to be removed in ${file.name}", sourceAttr == null)
        }
    }

    @Test
    fun rectangularWidgetLayouts_matchHorizontalAndBottomPadding() {
        val candidateRoots = listOf(
            File("src/main/res/layout"),
            File("app/src/main/res/layout")
        )
        val layoutDir = candidateRoots.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/res/layout from ${File(".").absolutePath}")

        val rectLayouts = listOf(
            "widget_weather_compact.xml",
            "widget_weather_compact_wide.xml",
            "widget_weather_medium.xml",
            "widget_weather_medium_tall.xml",
            "widget_weather_wide_hourly.xml",
            "widget_weather_large.xml",
            "widget_weather_weekly.xml",
            "widget_weather_radar.xml",
            "widget_weather_radar_tall.xml",
            "widget_weather_clock.xml",
            "widget_weather_clock_shadow.xml",
            "widget_weather_clock_compact.xml",
            "widget_weather_clock_compact_shadow.xml"
        )
        val factory = DocumentBuilderFactory.newInstance()
        for (fileName in rectLayouts) {
            val file = File(layoutDir, fileName)
            assertTrue("Missing $fileName", file.isFile)
            val doc = factory.newDocumentBuilder().parse(file)
            val root = findElementById(doc.documentElement, "@+id/widget_root")
            assertTrue("Missing @+id/widget_root in $fileName", root != null)
            val padAll = root!!.getAttribute("android:padding")
            val padStart = root.getAttribute("android:paddingStart").ifEmpty { root.getAttribute("android:paddingHorizontal").ifEmpty { padAll } }
            val padEnd = root.getAttribute("android:paddingEnd").ifEmpty { root.getAttribute("android:paddingHorizontal").ifEmpty { padAll } }
            val padBottom = root.getAttribute("android:paddingBottom").ifEmpty { root.getAttribute("android:paddingVertical").ifEmpty { padAll } }
            assertTrue("Expected non-empty padding in $fileName", padStart.isNotEmpty() && padEnd.isNotEmpty() && padBottom.isNotEmpty())
            assertTrue(
                "Expected paddingStart ($padStart) == paddingEnd ($padEnd) == paddingBottom ($padBottom) in $fileName",
                padStart == padEnd && padEnd == padBottom
            )
        }
    }

    @Test
    fun clockWidgetLayouts_useNativeTextClockForZeroLag() {
        val candidateRoots = listOf(
            File("src/main/res/layout"),
            File("app/src/main/res/layout")
        )
        val layoutDir = candidateRoots.firstOrNull { it.isDirectory }
            ?: error("Could not locate app/src/main/res/layout from ${File(".").absolutePath}")

        val clockLayouts = listOf(
            "widget_weather_clock.xml",
            "widget_weather_clock_shadow.xml",
            "widget_weather_clock_compact.xml",
            "widget_weather_clock_compact_shadow.xml"
        )
        val factory = DocumentBuilderFactory.newInstance()
        for (fileName in clockLayouts) {
            val file = File(layoutDir, fileName)
            assertTrue("Missing $fileName", file.isFile)
            val doc = factory.newDocumentBuilder().parse(file)
            val timeView = findElementById(doc.documentElement, "@+id/widget_clock_time")
            val dateView = findElementById(doc.documentElement, "@+id/widget_clock_date")
            val timeBitmapView = findElementById(doc.documentElement, "@+id/widget_clock_time_bitmap")
            val dateBitmapView = findElementById(doc.documentElement, "@+id/widget_clock_date_bitmap")
            assertTrue("Expected widget_clock_time TextClock in $fileName", timeView?.tagName == "TextClock")
            assertTrue("Expected widget_clock_date TextClock in $fileName", dateView?.tagName == "TextClock")
            assertTrue(
                "Expected optional Google Sans Flex ImageViews (gone by default) in $fileName",
                timeBitmapView?.tagName == "ImageView" &&
                    timeBitmapView.getAttribute("android:visibility") == "gone" &&
                    dateBitmapView?.tagName == "ImageView" &&
                    dateBitmapView.getAttribute("android:visibility") == "gone"
            )
            assertTrue(
                "Expected Pixel system google-sans font on widget_clock_time in $fileName",
                timeView?.getAttribute("android:fontFamily") == "google-sans" &&
                    timeView.getAttribute("android:fontVariationSettings") == "'wght' 600, 'ROND' 100"
            )
            assertTrue(
                "Expected Pixel system google-sans font on widget_clock_date in $fileName",
                dateView?.getAttribute("android:fontFamily") == "google-sans" &&
                    dateView.getAttribute("android:fontVariationSettings") == "'wght' 500, 'ROND' 100"
            )
        }
    }

    private fun findElementById(root: Element, targetId: String): Element? {
        if (root.getAttribute("android:id") == targetId) return root
        val children = root.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child is Element) {
                val found = findElementById(child, targetId)
                if (found != null) return found
            }
        }
        return null
    }

    private fun collectDisallowedTags(node: Node, fileName: String, out: MutableList<String>) {
        if (node is Element) {
            val tag = node.tagName
            if (tag !in allowedRemoteViewTags) {
                out.add("$fileName: <$tag> is not a @RemoteView-compatible widget view")
            }
        }
        val children = node.childNodes
        for (i in 0 until children.length) {
            collectDisallowedTags(children.item(i), fileName, out)
        }
    }
}
