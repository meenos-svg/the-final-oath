package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerEmpire
import com.example.data.Territory
import com.example.data.formatCompact
import com.example.data.TurfBanner
import com.example.ui.theme.CrownGold
import com.example.ui.theme.ForgedIron
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh

/** Long-press on the map: officers plant banners or build the Alliance Mine (part 67); any member can burn a rival banner (part 72). */
@Composable
fun BannerDialog(x: Long, y: Long, empire: PlayerEmpire, banners: List<TurfBanner>, onPlant: () -> Unit, onMine: (String) -> Unit, onDismiss: () -> Unit,
                 canPlant: Boolean = true, onBurn: (TurfBanner) -> Unit = {}, ownStrongholds: List<Pair<Long, Long>> = emptyList(),
                 nowMs: Long = System.currentTimeMillis(), onBuild: (TurfBanner) -> Unit = {}, onLeaveBuild: (TurfBanner) -> Unit = {},
                 onPlaceBuilding: (String) -> Unit = {}, blocker: String? = null, turfInfo: Territory.TurfInfo? = null) {
    val ours = banners.count { it.allianceId == empire.allianceId && it.kind == "BANNER" }
    val turrets = banners.count { it.allianceId == empire.allianceId && it.kind == "TURRET" }
    val onTurf = canPlant && Territory.inTurf(banners, empire.allianceId, x, y, ownStrongholds)
    val touches = Territory.touchesLand(banners, empire.allianceId, x, y, ownStrongholds)
    val rivals = Territory.rivalsAt(banners, empire.allianceId, x, y)
    // part 182: our banner sites near this spot (any member can send builders)
    val sites = banners.filter { it.allianceId == empire.allianceId && empire.allianceId.isNotBlank() && it.constructing &&
        kotlin.math.abs(it.sqX - x) <= Territory.BANNER_RADIUS && kotlin.math.abs(it.sqY - y) <= Territory.BANNER_RADIUS }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ForgedIron,
        title = { Text("Alliance land at ($x, $y)", color = CrownGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // part 184: the Alliance Treasury pays for every alliance building
                if (canPlant) turfInfo?.let { t ->
                    Text("🏛 Alliance Treasury: ${formatCompact(t.food)} Food • ${formatCompact(t.wood)} Wood • ${formatCompact(t.stone)} Stone • ${formatCompact(t.gold)} Gold",
                        color = CrownGold, fontSize = 12.sp, modifier = Modifier.testTag("turf_treasury"))
                }
                // our banners near here that are cut off
                banners.filter { it.allianceId == empire.allianceId && !it.connected && it.claimsLand && !it.constructing &&
                    kotlin.math.abs(it.sqX - x) <= Territory.BANNER_RADIUS && kotlin.math.abs(it.sqY - y) <= Territory.BANNER_RADIUS }.forEach { b ->
                    Text("⚠ Supply Line Cut (Gate Lost): the ${b.label} at (${b.sqX}, ${b.sqY}) holds no land and gives no bonuses until the line to the stronghold is restored.",
                        color = androidx.compose.ui.graphics.Color(0xFFFF8A65), fontSize = 12.sp, modifier = Modifier.testTag("supply_cut"))
                }
                rivals.forEach { b ->
                    Text("A rival ${b.label} stands here. ${formatCompact(Territory.BANNER_GUARD)}+ militia guard it; burn it to free the land " +
                        "(${formatCompact(Territory.BURN_DUEL_POINTS)} points on Duel Day 6).", color = ParchmentIvory, fontSize = 13.sp)
                    OutlinedButton(onClick = { onBurn(b) }, modifier = Modifier.testTag("burn_banner")) { Text("🔥 Burn this ${b.label}") }
                }
                sites.forEach { b ->
                    val pct = (b.buildProgress(nowMs) * 100).toInt()
                    val left = b.buildLeftMs(nowMs)
                    Text("🚧 ${b.label.replaceFirstChar { it.uppercase() }} site at (${b.sqX}, ${b.sqY}): $pct% built" + (left?.let { " • done in ${com.example.data.formatCountdown(it)}" } ?: " • no builders yet"),
                        color = CrownGold, fontSize = 13.sp)
                    Text("Send troops to build it: the more troop power working, the faster it rises. It holds no land until it's finished.",
                        color = WeatheredAsh, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onBuild(b) }, modifier = Modifier.testTag("build_banner")) { Text("🔨 Send builders") }
                        OutlinedButton(onClick = { onLeaveBuild(b) }, modifier = Modifier.testTag("leave_banner_build")) { Text("Call mine back") }
                    }
                }
                if (canPlant) {
                    val (stone, wood) = Territory.bannerCost(ours)
                    Text("A banner claims the 15 × 15 squares around it (only on its side of a wall) and must touch your connected land. " +
                        "Crossing a wall needs a gate your alliance holds while it's open. You have $ours up (10, more with Banner Expansion).",
                        color = ParchmentIvory, fontSize = 13.sp)
                    Text("Paid from the Alliance Treasury, not your city: ${formatCompact(stone)} Stone + ${formatCompact(wood)} Wood (each banner costs a little more).",
                        color = CrownGold, fontSize = 12.sp)
                    Territory.PERKS.forEach { Text("• $it", color = WeatheredAsh, fontSize = 12.sp) }
                    blocker?.let { Text("⛔ $it", color = androidx.compose.ui.graphics.Color(0xFFFF6B6B), fontSize = 13.sp,
                        modifier = Modifier.background(androidx.compose.ui.graphics.Color(0x33FF6B6B), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp).testTag("banner_blocker")) }
                    if (blocker == null) Text("✅ This spot works: green on the map.", color = androidx.compose.ui.graphics.Color(0xFF81C784), fontSize = 12.sp)
                    OutlinedButton(onClick = onPlant, enabled = blocker == null, modifier = Modifier.testTag("plant_banner")) {
                        Text("🚩 Place a banner site (Treasury)")
                    }
                }
                if (canPlant && onTurf) {
                    // part 183: turrets on our land
                    val (ts, tw, tg) = Territory.TURRET_COST
                    Text("🏹 A turret strikes enemy marches within ${Territory.TURRET_RANGE} squares every minute and gives members' castles in range +10% defense. " +
                        "$turrets of 4 up. Treasury: ${formatCompact(ts)} Stone, ${formatCompact(tw)} Wood, ${formatCompact(tg)} Gold.", color = ParchmentIvory, fontSize = 12.sp)
                    OutlinedButton(onClick = { onPlaceBuilding("TURRET") }, enabled = turrets < 4, modifier = Modifier.testTag("place_turret")) { Text("🏹 Place a turret site") }
                }
                if (canPlant && com.example.data.Districts.slot(x, y) == 5) {
                    // part 183: a forward outpost just inside an inner gate the alliance holds
                    val (os, ow, og) = Territory.OUTPOST_COST
                    Text("🏕 Forward outpost: just inside an inner gate your alliance holds while it's open. It carries your supply line into the Crownlands " +
                        "even without a stronghold in this realm. Treasury: ${formatCompact(os)} Stone, ${formatCompact(ow)} Wood, ${formatCompact(og)} Gold.",
                        color = ParchmentIvory, fontSize = 12.sp)
                    OutlinedButton(onClick = { onPlaceBuilding("OUTPOST") }, modifier = Modifier.testTag("place_outpost")) { Text("🏕 Place a forward outpost site") }
                }
                if (onTurf) {
                    Text("Build the Alliance Mine here (it moves if you already have one):", color = ParchmentIvory, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("FOOD" to "🌾", "TIMBER" to "🪵", "STONE" to "🪨", "GOLD" to "🪙").forEach { (r, icon) ->
                            OutlinedButton(onClick = { onMine(r) }, modifier = Modifier.weight(1f).testTag("mine_$r")) { Text(icon) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = WeatheredAsh) } }
    )
}
