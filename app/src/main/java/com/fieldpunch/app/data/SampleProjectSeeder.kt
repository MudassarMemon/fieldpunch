// Seeds the Riverside Medical Office TI sample project and its photos.
package com.fieldpunch.app.data

import androidx.annotation.DrawableRes
import com.fieldpunch.app.R
import com.fieldpunch.app.markup.DEFAULT_STROKE_WIDTH
import com.fieldpunch.app.markup.MarkupAnnotation
import com.fieldpunch.app.markup.MarkupFontFamily
import com.fieldpunch.app.markup.createMarkupId
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val SAMPLE_PROJECT_CODE = "RMO-TI-2026"

private data class SamplePhotoSpec(
    val tag: PhotoTag,
    val caption: String,
    @DrawableRes val drawableRes: Int,
    val metadata: PhotoMetadata? = null,
    val markup: List<MarkupAnnotation> = emptyList(),
)

private data class SampleItemSpec(
    val title: String,
    val location: String,
    val trades: List<String>,
    val priority: PunchPriority,
    val status: PunchStatus,
    val subs: List<String>,
    val dueInDays: Int,
    val notes: String,
    val photos: List<SamplePhotoSpec>,
    val completedSubs: List<String> = emptyList(),
    val rewalkNote: String? = null,
    @DrawableRes val rewalkDrawableRes: Int? = null,
    val rewalkMarkup: List<MarkupAnnotation> = emptyList(),
)

private val SAMPLE_SUBS = listOf(
    "Cascade Fire Protection",
    "Pacific Door & Hardware",
    "Willamette Millwork",
    "Brightline Electric",
    "River City Plumbing",
    "Summit Mechanical",
    "Northstar Finishes",
    "Apex Flooring",
    "Columbia Roofing",
    "Basalt Concrete",
    "Greenline Landscape",
    "Northline General Contractors",
    "ClearView Glass",
)

private fun isoDatePlusDays(days: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, days)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

private fun calloutText(
    x: Float,
    y: Float,
    text: String,
    bgHex: String = "#E53935",
    scale: Float = 0.92f,
): MarkupAnnotation.Text = MarkupAnnotation.Text(
    id = createMarkupId(),
    colorHex = "#FFFFFF",
    x = x,
    y = y,
    text = text,
    scale = scale,
    backgroundColorHex = bgHex,
    bold = true,
    font = MarkupFontFamily.SANS,
)

private fun buildSampleItems(now: Long): List<SampleItemSpec> = listOf(
    SampleItemSpec(
        title = "Draft · lobby closer not yet detailed",
        location = "Main Lobby",
        trades = listOf("Doors & Hardware"),
        priority = PunchPriority.MEDIUM,
        status = PunchStatus.DRAFT,
        subs = emptyList(),
        dueInDays = 4,
        notes = "Captured during the morning walk. Finish title, trade, and subcontractor after the rest of the floor.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Lobby closer draft photo",
                drawableRes = R.drawable.img_punch_lobby_closer_1798741132450,
                metadata = PhotoMetadata(now - 7_200_000L, 45.5122, -122.67855, 90f),
            ),
        ),
    ),
    SampleItemSpec(
        title = "Exam 214 door closer slams and does not latch",
        location = "Exam Room 214",
        trades = listOf("Doors & Hardware", "Carpentry"),
        priority = PunchPriority.URGENT,
        status = PunchStatus.IN_PROGRESS,
        subs = listOf("Pacific Door & Hardware", "Willamette Millwork"),
        dueInDays = 1,
        notes = "Adjust closer speed and latch bolt. Verify ADA opening force after adjustment. Millwork to ease the strike if the door still binds.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Closer arm and latch",
                drawableRes = R.drawable.img_punch_door_closer_1798741095080,
                metadata = PhotoMetadata(now - 86_400_000L, 45.51248, -122.67802, 315f),
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.25f, top = 0.34f, right = 0.54f, bottom = 0.58f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.16f, startY = 0.72f, endX = 0.44f, endY = 0.52f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.06f, 0.74f, "Adjust sweep & latch valves"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "Door in open position",
                drawableRes = R.drawable.img_punch_door_closer_1798741095080,
            ),
            SamplePhotoSpec(
                tag = PhotoTag.AFTER,
                caption = "Temporary closer adjustment",
                drawableRes = R.drawable.img_punch_lobby_closer_1798741132450,
                markup = listOf(
                    calloutText(0.08f, 0.10f, "Temp adjustment — verify force", bgHex = "#1E88E5"),
                ),
            ),
        ),
        completedSubs = listOf("Pacific Door & Hardware"),
        rewalkNote = "2 weeks later, still not addressed. Door still slams and the latch misses the strike.",
        rewalkDrawableRes = R.drawable.img_punch_door_closer_1798741095080,
        rewalkMarkup = listOf(
            MarkupAnnotation.Cloud(
                id = createMarkupId(),
                colorHex = "#E53935",
                left = 0.25f, top = 0.33f, right = 0.55f, bottom = 0.59f,
                strokeWidth = DEFAULT_STROKE_WIDTH,
            ),
            calloutText(0.08f, 0.12f, "Re-walk: still slams"),
        ),
    ),
    SampleItemSpec(
        title = "Corridor 2A ceiling tile stained at sprinkler head",
        location = "Level 2 Corridor 2A",
        trades = listOf("Fire & Life Safety"),
        priority = PunchPriority.HIGH,
        status = PunchStatus.OPEN,
        subs = listOf("Cascade Fire Protection"),
        dueInDays = 3,
        notes = "Replace two 2x2 tiles and confirm escutcheon is tight to the head. Do not paint over the stain.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Stain at sprinkler escutcheon",
                drawableRes = R.drawable.img_punch_ceiling_stain_1798741094210,
                markup = listOf(
                    MarkupAnnotation.Cloud(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.29f, top = 0.26f, right = 0.73f, bottom = 0.65f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.18f, startY = 0.18f, endX = 0.45f, endY = 0.46f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.06f, 0.07f, "Replace tile & tighten escutcheon"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "Ceiling grid before tile swap",
                drawableRes = R.drawable.img_punch_ceiling_stain_1798741094210,
            ),
        ),
    ),
    SampleItemSpec(
        title = "Reception millwork scribe gap exceeds 1/8 inch",
        location = "Main Reception",
        trades = listOf("Carpentry"),
        priority = PunchPriority.MEDIUM,
        status = PunchStatus.OPEN,
        subs = listOf("Willamette Millwork"),
        dueInDays = 5,
        notes = "Scribe the north return to the gypsum wall and recaulk with matching sealant.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Gap at north return",
                drawableRes = R.drawable.img_punch_millwork_gap_1798741095471,
                markup = listOf(
                    MarkupAnnotation.Rect(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.47f, top = 0.08f, right = 0.56f, bottom = 0.90f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.72f, startY = 0.34f, endX = 0.55f, endY = 0.40f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.58f, 0.20f, "Gap > 1/8\" — scribe & caulk"),
                ),
            ),
        ),
    ),
    SampleItemSpec(
        title = "Nurse station GFCI receptacle dead",
        location = "Nurse Station 2",
        trades = listOf("Electrical"),
        priority = PunchPriority.HIGH,
        status = PunchStatus.OPEN,
        subs = listOf("Brightline Electric"),
        dueInDays = 2,
        notes = "Reset or replace GFCI. Confirm downstream receptacles on the same circuit are live.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Dead GFCI at station",
                drawableRes = R.drawable.img_punch_gfci_outlet_1798741096548,
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.29f, top = 0.50f, right = 0.61f, bottom = 0.85f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.16f, startY = 0.30f, endX = 0.42f, endY = 0.54f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.05f, 0.17f, "No power — check ckt 14"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "GFCI receptacle overview",
                drawableRes = R.drawable.img_punch_gfci_outlet_1798741096548,
            ),
        ),
    ),
    SampleItemSpec(
        title = "Break room sink drain leaks at P-trap",
        location = "Staff Break Room",
        trades = listOf("Plumbing"),
        priority = PunchPriority.HIGH,
        status = PunchStatus.IN_PROGRESS,
        subs = listOf("River City Plumbing"),
        dueInDays = 2,
        notes = "Reseat slip nuts and replace washer. Check cabinet floor for water damage.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Active drip at P-trap",
                drawableRes = R.drawable.img_punch_ptrap_leak_1798741111289,
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.46f, top = 0.36f, right = 0.63f, bottom = 0.64f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.76f, startY = 0.28f, endX = 0.57f, endY = 0.55f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.58f, 0.14f, "Active drip at P-trap"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "Cabinet floor staining",
                drawableRes = R.drawable.img_punch_ptrap_leak_1798741111289,
                markup = listOf(
                    MarkupAnnotation.Rect(
                        id = createMarkupId(),
                        colorHex = "#F97316",
                        left = 0.42f, top = 0.62f, right = 0.72f, bottom = 0.78f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.40f, 0.80f, "Check cabinet base", bgHex = "#F97316"),
                ),
            ),
        ),
    ),
    SampleItemSpec(
        title = "VAV box 2-07 rattles above conference room",
        location = "Conference 220",
        trades = listOf("HVAC"),
        priority = PunchPriority.MEDIUM,
        status = PunchStatus.OPEN,
        subs = listOf("Summit Mechanical"),
        dueInDays = 6,
        notes = "Inspect damper linkage and hanger isolation. Balance after repair.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Access panel at VAV 2-07",
                drawableRes = R.drawable.img_punch_vav_hvac_1798741111298,
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.46f, top = 0.38f, right = 0.68f, bottom = 0.69f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.18f, startY = 0.72f, endX = 0.50f, endY = 0.54f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.06f, 0.75f, "Inspect linkage & hangers"),
                ),
            ),
        ),
    ),
    SampleItemSpec(
        title = "Level 2 corridor paint holidays at outside corners",
        location = "Level 2 Corridor",
        trades = listOf("Drywall & Paint"),
        priority = PunchPriority.LOW,
        status = PunchStatus.OPEN,
        subs = listOf("Northstar Finishes"),
        dueInDays = 7,
        notes = "Touch up eggshell finish. Protect new wallcovering at the elevator lobby.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Holiday at outside corner",
                drawableRes = R.drawable.img_punch_paint_corner_1798741111886,
                markup = listOf(
                    MarkupAnnotation.Rect(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.44f, top = 0.10f, right = 0.58f, bottom = 0.90f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.22f, startY = 0.42f, endX = 0.45f, endY = 0.48f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.05f, 0.29f, "Touch up eggshell"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "Corner before touch-up",
                drawableRes = R.drawable.img_punch_paint_corner_1798741111886,
            ),
        ),
    ),
    SampleItemSpec(
        title = "LVT seam lifting at exam 208 threshold",
        location = "Exam Room 208",
        trades = listOf("Flooring"),
        priority = PunchPriority.MEDIUM,
        status = PunchStatus.CLOSED,
        subs = listOf("Apex Flooring"),
        dueInDays = -2,
        notes = "Reheat and roll seam. Closed after superintendent walk.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "Lifted LVT seam",
                drawableRes = R.drawable.img_punch_lvt_seam_1798741112426,
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.42f, top = 0.47f, right = 0.78f, bottom = 0.67f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.24f, startY = 0.28f, endX = 0.61f, endY = 0.53f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.06f, 0.14f, "Reheat & roll lifted seam"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.AFTER,
                caption = "Seam rolled and closed",
                drawableRes = R.drawable.img_sample_cover_1798741092793,
                markup = listOf(
                    calloutText(0.08f, 0.80f, "Verified rolled flat", bgHex = "#1E88E5"),
                ),
            ),
        ),
    ),
    SampleItemSpec(
        title = "Roof hatch gasket torn at northeast corner",
        location = "Roof Access",
        trades = listOf("Exterior & Roofing"),
        priority = PunchPriority.URGENT,
        status = PunchStatus.OPEN,
        subs = listOf("Columbia Roofing"),
        dueInDays = 1,
        notes = "Replace hatch gasket before next rain. Confirm hatch latches evenly.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Torn hatch gasket",
                drawableRes = R.drawable.img_punch_roof_hatch_1798741113395,
                markup = listOf(
                    MarkupAnnotation.Cloud(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.35f, top = 0.37f, right = 0.72f, bottom = 0.70f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.24f, startY = 0.22f, endX = 0.53f, endY = 0.45f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.06f, 0.08f, "Replace gasket before rain"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "Hatch curb overview",
                drawableRes = R.drawable.img_punch_roof_hatch_1798741113395,
            ),
        ),
    ),
    SampleItemSpec(
        title = "Loading dock curb chipped at overhead door",
        location = "Loading Dock",
        trades = listOf("Concrete & Masonry"),
        priority = PunchPriority.LOW,
        status = PunchStatus.IN_PROGRESS,
        subs = listOf("Basalt Concrete"),
        dueInDays = 8,
        notes = "Patch with polymer-modified repair mortar and match broom finish.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Chipped dock curb",
                drawableRes = R.drawable.img_punch_dock_curb_1798741113823,
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.31f, top = 0.49f, right = 0.65f, bottom = 0.80f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.16f, startY = 0.38f, endX = 0.42f, endY = 0.58f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.05f, 0.24f, "Patch w/ repair mortar"),
                ),
            ),
        ),
    ),
    SampleItemSpec(
        title = "Exit sign at stair B not illuminated",
        location = "Stair B, Level 2",
        trades = listOf("Fire & Life Safety", "Electrical"),
        priority = PunchPriority.URGENT,
        status = PunchStatus.IN_PROGRESS,
        subs = listOf("Brightline Electric"),
        dueInDays = 1,
        notes = "Replace LED exit sign and verify battery backup during test.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Dark exit sign",
                drawableRes = R.drawable.img_punch_exit_sign_1798741131209,
                markup = listOf(
                    MarkupAnnotation.Rect(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.39f, top = 0.09f, right = 0.61f, bottom = 0.31f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.74f, startY = 0.26f, endX = 0.61f, endY = 0.20f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.62f, 0.29f, "Unlit — replace LED"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "Stair B landing",
                drawableRes = R.drawable.img_punch_exit_sign_1798741131209,
            ),
        ),
    ),
    SampleItemSpec(
        title = "Irrigation valve box lid missing at entry planter",
        location = "Main Entry Planter",
        trades = listOf("Landscaping"),
        priority = PunchPriority.MEDIUM,
        status = PunchStatus.OPEN,
        subs = listOf("Greenline Landscape"),
        dueInDays = 4,
        notes = "Replace lid and reset box flush with finished grade.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Open valve box",
                drawableRes = R.drawable.img_punch_valve_box_1798741130100,
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.27f, top = 0.38f, right = 0.74f, bottom = 0.78f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.18f, startY = 0.24f, endX = 0.38f, endY = 0.44f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.06f, 0.11f, "Missing lid — reset flush"),
                ),
            ),
        ),
    ),
    SampleItemSpec(
        title = "ACT grid out of level in open office west",
        location = "Open Office West",
        trades = listOf("General"),
        priority = PunchPriority.MEDIUM,
        status = PunchStatus.OPEN,
        subs = listOf("Northline General Contractors"),
        dueInDays = 5,
        notes = "Relevel grid to 1/8 inch in 10 feet. Coordinate with lighting whips.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Laser on grid line",
                drawableRes = R.drawable.img_punch_act_grid_1798741131052,
                markup = listOf(
                    MarkupAnnotation.Rect(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.36f, top = 0.43f, right = 0.68f, bottom = 0.56f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.28f, startY = 0.70f, endX = 0.48f, endY = 0.54f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.08f, 0.72f, "Grid dips > 1/8\" — relevel"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "West bay overview",
                drawableRes = R.drawable.img_punch_act_grid_1798741131052,
            ),
        ),
    ),
    SampleItemSpec(
        title = "Toilet 203 grab bar blocking not verified",
        location = "Restroom 203",
        trades = listOf("Carpentry"),
        priority = PunchPriority.HIGH,
        status = PunchStatus.OPEN,
        subs = listOf("Willamette Millwork"),
        dueInDays = 3,
        notes = "Open wall if needed and confirm blocking. Photograph fasteners before close-in.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Grab bar mounting",
                drawableRes = R.drawable.img_punch_grab_bar_1798741131614,
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.59f, top = 0.31f, right = 0.77f, bottom = 0.63f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.42f, startY = 0.22f, endX = 0.64f, endY = 0.38f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.10f, 0.10f, "Verify blocking & fasteners"),
                ),
            ),
        ),
    ),
    SampleItemSpec(
        title = "Janitor closet mop sink faucet drips",
        location = "Janitor Closet 2",
        trades = listOf("Plumbing"),
        priority = PunchPriority.LOW,
        status = PunchStatus.CLOSED,
        subs = listOf("River City Plumbing"),
        dueInDays = -4,
        notes = "Cartridge replaced. Closed after 24-hour drip check.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "Dripping faucet",
                drawableRes = R.drawable.img_punch_mop_sink_1798741132096,
                markup = listOf(
                    MarkupAnnotation.Oval(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.52f, top = 0.24f, right = 0.64f, bottom = 0.66f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.76f, startY = 0.42f, endX = 0.62f, endY = 0.44f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.64f, 0.26f, "Replace cartridge"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.AFTER,
                caption = "Dry faucet after repair",
                drawableRes = R.drawable.img_punch_mop_sink_1798741132096,
            ),
        ),
    ),
    SampleItemSpec(
        title = "Window film bubbling at south curtain wall",
        location = "South Curtain Wall",
        trades = listOf("Exterior & Roofing"),
        priority = PunchPriority.MEDIUM,
        status = PunchStatus.IN_PROGRESS,
        subs = listOf("ClearView Glass"),
        dueInDays = 6,
        notes = "Replace two lites of solar film. Keep interior shades protected.",
        photos = listOf(
            SamplePhotoSpec(
                tag = PhotoTag.ISSUE,
                caption = "Bubbles at film edge",
                drawableRes = R.drawable.img_punch_window_film_1798741132650,
                markup = listOf(
                    MarkupAnnotation.Cloud(
                        id = createMarkupId(),
                        colorHex = "#E53935",
                        left = 0.46f, top = 0.15f, right = 0.75f, bottom = 0.88f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    MarkupAnnotation.Arrow(
                        id = createMarkupId(),
                        colorHex = "#FDD835",
                        startX = 0.20f, startY = 0.44f, endX = 0.48f, endY = 0.50f,
                        strokeWidth = DEFAULT_STROKE_WIDTH,
                    ),
                    calloutText(0.05f, 0.30f, "Replace 2 lites of film"),
                ),
            ),
            SamplePhotoSpec(
                tag = PhotoTag.BEFORE,
                caption = "South elevation interior",
                drawableRes = R.drawable.img_punch_window_film_1798741132650,
            ),
            SamplePhotoSpec(
                tag = PhotoTag.AFTER,
                caption = "First lite replaced",
                drawableRes = R.drawable.img_sample_cover_1798741092793,
            ),
        ),
    ),
)

suspend fun loadSampleJobsiteProject(repo: FieldPunchRepository): Long {
    val now = System.currentTimeMillis()
    val coverPath = repo.photoStorage.saveDrawableResource(
        resId = R.drawable.img_sample_cover_1798741092793,
        prefix = "sample_cover",
    ).orEmpty()

    val projectId = repo.createProject(
        name = "Riverside Medical Office TI",
        siteAddress = "1840 Harbor Way, Suite 200, Portland, OR 97201",
        clientName = "Northline General Contractors",
        projectCode = SAMPLE_PROJECT_CODE,
        notes = "Interior tenant improvement punch walk. Owner occupancy scheduled after life-safety signoff.",
        coverPath = coverPath,
        subcontractors = SAMPLE_SUBS,
        now = now,
    )
    val items = buildSampleItems(now)
    items.forEachIndexed { index, spec ->
        val createdAt = now - (items.size - index) * 3_600_000L
        val itemId = repo.createItem(
            projectId = projectId,
            title = spec.title,
            location = spec.location,
            trades = spec.trades,
            subcontractors = spec.subs,
            priority = spec.priority,
            status = spec.status,
            dueDateIso = isoDatePlusDays(spec.dueInDays),
            notes = spec.notes,
            now = createdAt,
        )
        for (photo in spec.photos) {
            val path = repo.photoStorage.saveDrawableResource(
                resId = photo.drawableRes,
                prefix = "samplephoto",
            ) ?: continue
            repo.addPhoto(
                projectId = projectId,
                punchItemId = itemId,
                originalPath = path,
                tag = photo.tag,
                caption = photo.caption,
                metadata = photo.metadata ?: PhotoMetadata(capturedAtMillis = createdAt),
                markup = photo.markup,
                now = createdAt,
            )
        }
        for (sub in spec.completedSubs) {
            repo.setSubcontractorCompleted(itemId, sub, true, createdAt + 1_800_000L)
        }
        if (spec.rewalkNote != null) {
            val updateId = repo.addManualUpdate(itemId, spec.rewalkNote, emptyList(), isRewalk = true, now = now)
            val rewalkRes = spec.rewalkDrawableRes ?: R.drawable.img_punch_door_closer_1798741095080
            val rewalkPath = repo.photoStorage.saveDrawableResource(
                resId = rewalkRes,
                prefix = "rewalkphoto",
            )
            if (rewalkPath != null) {
                repo.addPhoto(
                    projectId = projectId,
                    punchItemId = itemId,
                    updateId = updateId,
                    originalPath = rewalkPath,
                    tag = PhotoTag.ISSUE,
                    caption = "Re-walk photo",
                    metadata = PhotoMetadata(now, 45.5124, -122.6781, 315f),
                    markup = spec.rewalkMarkup,
                    now = now,
                )
            }
        }
    }
    return projectId
}

/**
 * Seamlessly upgrades any previously seeded Riverside Medical Office TI sample project
 * (which used flat placeholder graphics and had no cover photo) to use the new bundled
 * photorealistic construction inspection photos and vector markups.
 */
suspend fun upgradeLegacySampleProjectsIfNeeded(repo: FieldPunchRepository) {
    val legacyProjects = repo.getAllProjects().filter {
        it.projectCode == SAMPLE_PROJECT_CODE && it.coverPath.isBlank()
    }
    if (legacyProjects.isEmpty()) return

    val specsByTitle = buildSampleItems(System.currentTimeMillis()).associateBy { it.title }
    for (project in legacyProjects) {
        val coverPath = repo.photoStorage.saveDrawableResource(
            resId = R.drawable.img_sample_cover_1798741092793,
            prefix = "sample_cover",
        ).orEmpty()
        if (coverPath.isNotBlank()) {
            repo.updateProject(project.copy(coverPath = coverPath), now = project.updatedAt)
        }
        val items = repo.getItemsByProject(project.id)
        for (item in items) {
            val spec = specsByTitle[item.title] ?: continue
            val existingPhotos = repo.getPhotosByItem(item.id)
            val primaryPhotos = existingPhotos.filter { it.updateId == null }.sortedBy { it.sortOrder }
            primaryPhotos.forEachIndexed { idx, photo ->
                val isLegacySample = File(photo.originalPath).name.startsWith("sample_")
                val photoSpec = spec.photos.getOrNull(idx) ?: spec.photos.firstOrNull()
                if (isLegacySample && photoSpec != null) {
                    val newPath = repo.photoStorage.saveDrawableResource(
                        resId = photoSpec.drawableRes,
                        prefix = "samplephoto",
                    )
                    if (newPath != null) {
                        repo.replacePhotoWithAsset(photo.id, newPath, photoSpec.markup)
                    }
                }
            }
            val rewalkPhotos = existingPhotos.filter { it.updateId != null }
            for (photo in rewalkPhotos) {
                val isLegacyRewalk = File(photo.originalPath).name.startsWith("rewalk_")
                val rewalkRes = spec.rewalkDrawableRes
                if (isLegacyRewalk && rewalkRes != null) {
                    val newPath = repo.photoStorage.saveDrawableResource(
                        resId = rewalkRes,
                        prefix = "rewalkphoto",
                    )
                    if (newPath != null) {
                        repo.replacePhotoWithAsset(photo.id, newPath, spec.rewalkMarkup)
                    }
                }
            }
        }
    }
}
