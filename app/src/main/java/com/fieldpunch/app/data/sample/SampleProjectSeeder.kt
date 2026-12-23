package com.fieldpunch.app.data.sample

import android.graphics.Color
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.repo.FieldPunchRepository
import java.time.LocalDate

class SampleProjectSeeder(
    private val repository: FieldPunchRepository,
) {
    suspend fun loadSampleProject(): Long {
        val today = LocalDate.now()
        val projectId = repository.createProject(
            name = "Riverside Medical Office TI",
            siteAddress = "1840 Harbor Way, Suite 200, Portland, OR 97201",
            clientName = "Northline General Contractors",
            projectCode = "RMO-TI-2026",
            notes = "Interior tenant improvement punch walk. Owner occupancy scheduled after life-safety signoff.",
        )
        sampleItems.forEachIndexed { index, spec ->
            val itemId = repository.createItem(
                projectId = projectId,
                title = spec.title,
                location = spec.location,
                trade = spec.trade,
                priority = spec.priority,
                status = spec.status,
                assignee = spec.assignee,
                dueDateEpochDay = today.plusDays(spec.dueInDays.toLong()).toEpochDay(),
                notes = spec.notes,
            )
            spec.photos.forEach { photo ->
                repository.addGeneratedPhoto(
                    projectId = projectId,
                    punchItemId = itemId,
                    tag = photo.tag,
                    caption = photo.caption,
                ) { dest ->
                    SamplePhotoFactory.writeJobsitePhoto(
                        destination = dest,
                        title = spec.location,
                        subtitle = photo.caption,
                        accent = photo.accent,
                    )
                }
            }
            // Keep sample timestamps slightly staggered for realistic Created/Updated values.
            val item = repository.getItem(itemId)
            if (item != null) {
                repository.updateItem(item, now = System.currentTimeMillis() - (sampleItems.size - index) * 3_600_000L)
            }
        }
        return projectId
    }

    private data class SamplePhoto(
        val tag: PhotoTag,
        val caption: String,
        val accent: Int,
    )

    private data class SampleItem(
        val title: String,
        val location: String,
        val trade: String,
        val priority: PunchPriority,
        val status: PunchStatus,
        val assignee: String,
        val dueInDays: Int,
        val notes: String,
        val photos: List<SamplePhoto>,
    )

    companion object {
        private val sampleItems = listOf(
            SampleItem(
                title = "Corridor 2A ceiling tile stained at sprinkler head",
                location = "Level 2 Corridor 2A",
                trade = "Fire & Life Safety",
                priority = PunchPriority.HIGH,
                status = PunchStatus.OPEN,
                assignee = "Cascade Fire Protection",
                dueInDays = 3,
                notes = "Replace two 2x2 tiles and confirm escutcheon is tight to the head. Do not paint over the stain.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Stain at sprinkler escutcheon", Color.parseColor("#B91C1C")),
                    SamplePhoto(PhotoTag.BEFORE, "Ceiling grid before tile swap", Color.parseColor("#B45309")),
                ),
            ),
            SampleItem(
                title = "Exam 214 door closer slams and does not latch",
                location = "Exam Room 214",
                trade = "Doors & Hardware",
                priority = PunchPriority.URGENT,
                status = PunchStatus.IN_PROGRESS,
                assignee = "Pacific Door & Hardware",
                dueInDays = 1,
                notes = "Adjust closer speed and latch bolt. Verify ADA opening force after adjustment.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Closer arm and latch", Color.parseColor("#B91C1C")),
                    SamplePhoto(PhotoTag.BEFORE, "Door in open position", Color.parseColor("#1D4ED8")),
                    SamplePhoto(PhotoTag.AFTER, "Temporary closer adjustment", Color.parseColor("#2F6B4F")),
                ),
            ),
            SampleItem(
                title = "Reception millwork scribe gap exceeds 1/8 inch",
                location = "Main Reception",
                trade = "Carpentry",
                priority = PunchPriority.MEDIUM,
                status = PunchStatus.OPEN,
                assignee = "Willamette Millwork",
                dueInDays = 5,
                notes = "Scribe the north return to the gypsum wall and recaulk with matching sealant.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Gap at north return", Color.parseColor("#B45309")),
                ),
            ),
            SampleItem(
                title = "Nurse station GFCI receptacle dead",
                location = "Nurse Station 2",
                trade = "Electrical",
                priority = PunchPriority.HIGH,
                status = PunchStatus.OPEN,
                assignee = "Brightline Electric",
                dueInDays = 2,
                notes = "Reset or replace GFCI. Confirm downstream receptacles on the same circuit are live.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Dead GFCI at station", Color.parseColor("#B91C1C")),
                    SamplePhoto(PhotoTag.BEFORE, "Panel directory for circuit 14", Color.parseColor("#1D4ED8")),
                ),
            ),
            SampleItem(
                title = "Break room sink drain leaks at P-trap",
                location = "Staff Break Room",
                trade = "Plumbing",
                priority = PunchPriority.HIGH,
                status = PunchStatus.IN_PROGRESS,
                assignee = "River City Plumbing",
                dueInDays = 2,
                notes = "Reseat slip nuts and replace washer. Check cabinet floor for water damage.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Active drip at P-trap", Color.parseColor("#B91C1C")),
                    SamplePhoto(PhotoTag.BEFORE, "Cabinet floor staining", Color.parseColor("#B45309")),
                ),
            ),
            SampleItem(
                title = "VAV box 2-07 rattles above conference room",
                location = "Conference 220",
                trade = "HVAC",
                priority = PunchPriority.MEDIUM,
                status = PunchStatus.OPEN,
                assignee = "Summit Mechanical",
                dueInDays = 6,
                notes = "Inspect damper linkage and hanger isolation. Balance after repair.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Access panel at VAV 2-07", Color.parseColor("#1D4ED8")),
                ),
            ),
            SampleItem(
                title = "Level 2 corridor paint holidays at outside corners",
                location = "Level 2 Corridor",
                trade = "Drywall & Paint",
                priority = PunchPriority.LOW,
                status = PunchStatus.OPEN,
                assignee = "Northstar Finishes",
                dueInDays = 7,
                notes = "Touch up eggshell finish. Protect new wallcovering at the elevator lobby.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Holiday at outside corner", Color.parseColor("#B45309")),
                    SamplePhoto(PhotoTag.BEFORE, "Corner before touch-up", Color.parseColor("#4B5563")),
                ),
            ),
            SampleItem(
                title = "LVT seam lifting at exam 208 threshold",
                location = "Exam Room 208",
                trade = "Flooring",
                priority = PunchPriority.MEDIUM,
                status = PunchStatus.CLOSED,
                assignee = "Apex Flooring",
                dueInDays = -2,
                notes = "Reheat and roll seam. Closed after superintendent walk.",
                photos = listOf(
                    SamplePhoto(PhotoTag.BEFORE, "Lifted LVT seam", Color.parseColor("#B45309")),
                    SamplePhoto(PhotoTag.AFTER, "Seam rolled and closed", Color.parseColor("#2F6B4F")),
                ),
            ),
            SampleItem(
                title = "Roof hatch gasket torn at northeast corner",
                location = "Roof Access",
                trade = "Exterior & Roofing",
                priority = PunchPriority.URGENT,
                status = PunchStatus.OPEN,
                assignee = "Columbia Roofing",
                dueInDays = 1,
                notes = "Replace hatch gasket before next rain. Confirm hatch latches evenly.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Torn hatch gasket", Color.parseColor("#B91C1C")),
                    SamplePhoto(PhotoTag.BEFORE, "Hatch curb overview", Color.parseColor("#1D4ED8")),
                ),
            ),
            SampleItem(
                title = "Loading dock curb chipped at overhead door",
                location = "Loading Dock",
                trade = "Concrete & Masonry",
                priority = PunchPriority.LOW,
                status = PunchStatus.IN_PROGRESS,
                assignee = "Basalt Concrete",
                dueInDays = 8,
                notes = "Patch with polymer-modified repair mortar and match broom finish.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Chipped dock curb", Color.parseColor("#B45309")),
                ),
            ),
            SampleItem(
                title = "Exit sign at stair B not illuminated",
                location = "Stair B, Level 2",
                trade = "Fire & Life Safety",
                priority = PunchPriority.URGENT,
                status = PunchStatus.IN_PROGRESS,
                assignee = "Brightline Electric",
                dueInDays = 1,
                notes = "Replace LED exit sign and verify battery backup during test.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Dark exit sign", Color.parseColor("#B91C1C")),
                    SamplePhoto(PhotoTag.BEFORE, "Stair B landing", Color.parseColor("#4B5563")),
                ),
            ),
            SampleItem(
                title = "Irrigation valve box lid missing at entry planter",
                location = "Main Entry Planter",
                trade = "Landscaping",
                priority = PunchPriority.MEDIUM,
                status = PunchStatus.OPEN,
                assignee = "Greenline Landscape",
                dueInDays = 4,
                notes = "Replace lid and reset box flush with finished grade.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Open valve box", Color.parseColor("#2F6B4F")),
                ),
            ),
            SampleItem(
                title = "ACT grid out of level in open office west",
                location = "Open Office West",
                trade = "General",
                priority = PunchPriority.MEDIUM,
                status = PunchStatus.OPEN,
                assignee = "Northline General Contractors",
                dueInDays = 5,
                notes = "Relevel grid to 1/8 inch in 10 feet. Coordinate with lighting whips.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Laser on grid line", Color.parseColor("#1D4ED8")),
                    SamplePhoto(PhotoTag.BEFORE, "West bay overview", Color.parseColor("#4B5563")),
                ),
            ),
            SampleItem(
                title = "Toilet 203 grab bar blocking not verified",
                location = "Restroom 203",
                trade = "Carpentry",
                priority = PunchPriority.HIGH,
                status = PunchStatus.OPEN,
                assignee = "Willamette Millwork",
                dueInDays = 3,
                notes = "Open wall if needed and confirm blocking. Photograph fasteners before close-in.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Grab bar mounting", Color.parseColor("#B91C1C")),
                ),
            ),
            SampleItem(
                title = "Janitor closet mop sink faucet drips",
                location = "Janitor Closet 2",
                trade = "Plumbing",
                priority = PunchPriority.LOW,
                status = PunchStatus.CLOSED,
                assignee = "River City Plumbing",
                dueInDays = -4,
                notes = "Cartridge replaced. Closed after 24-hour drip check.",
                photos = listOf(
                    SamplePhoto(PhotoTag.BEFORE, "Dripping faucet", Color.parseColor("#B45309")),
                    SamplePhoto(PhotoTag.AFTER, "Dry faucet after repair", Color.parseColor("#2F6B4F")),
                ),
            ),
            SampleItem(
                title = "Window film bubbling at south curtain wall",
                location = "South Curtain Wall",
                trade = "Exterior & Roofing",
                priority = PunchPriority.MEDIUM,
                status = PunchStatus.IN_PROGRESS,
                assignee = "ClearView Glass",
                dueInDays = 6,
                notes = "Replace two lites of solar film. Keep interior shades protected.",
                photos = listOf(
                    SamplePhoto(PhotoTag.ISSUE, "Bubbles at film edge", Color.parseColor("#1D4ED8")),
                    SamplePhoto(PhotoTag.BEFORE, "South elevation interior", Color.parseColor("#4B5563")),
                    SamplePhoto(PhotoTag.AFTER, "First lite replaced", Color.parseColor("#2F6B4F")),
                ),
            ),
        )
    }
}
