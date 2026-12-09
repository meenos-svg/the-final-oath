package com.example.ui

import androidx.activity.result.PickVisualMediaRequest

import androidx.activity.result.contract.ActivityResultContracts

import androidx.activity.compose.rememberLauncherForActivityResult

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Castle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.outlined.Castle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutUser
import com.example.notify.AlertTimers
import com.example.data.AllianceRepository
import com.example.data.EmpireRepository
import com.example.data.UiState
import com.example.data.WorldWarRepository
import com.example.ui.theme.BasaltSlate
import com.example.ui.theme.CrownGold
import com.example.ui.theme.DarkInkOnGold
import com.example.ui.theme.EmberCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentIvory
import com.example.ui.theme.WeatheredAsh
import com.example.viewmodel.CrownfallViewModel

private data class NavDest(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val CrownfallDestinations = listOf(
    NavDest(R.string.nav_citadel, Icons.Filled.Castle, Icons.Outlined.Castle, "nav_citadel"),
    NavDest(R.string.nav_realm, Icons.Filled.Public, Icons.Outlined.Public, "nav_realm"),
    NavDest(R.string.nav_alliance, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_alliance"),
    NavDest(R.string.nav_war_room, Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents, "nav_war_room"),
    NavDest(R.string.nav_mail, Icons.Filled.Mail, Icons.Outlined.Mail, "nav_mail")
)

private const val MAIL_TAB = 4
/** The old War Room tab's slot (part 105): kept so the other tabs keep their numbers, never shown. */
private const val WAR_TAB_RETIRED = 3

@Composable
fun CrownfallMainShell(
    currentUserId: String,
    initialDisplayName: String?,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CrownfallViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                CrownfallViewModel(
                    empireRepository = EmpireRepository(),
                    worldWarRepository = WorldWarRepository(),
                    allianceRepository = AllianceRepository(),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName
                )
            }
        }
    )

    // #231: count the daily login again if the app comes back after the UTC reset
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, viewModel) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) viewModel.onAppResumed()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val empireState by viewModel.empireState.collectAsStateWithLifecycle()
    // part 122: tell the loading screen once the citadel has loaded (or failed, so the error shows)
    LaunchedEffect(empireState is UiState.Loading) { if (empireState !is UiState.Loading) com.example.AppBoot.citadelReady.value = true }
    val kingdoms by viewModel.realmKingdoms.collectAsStateWithLifecycle()
    val marches by viewModel.activeMarches.collectAsStateWithLifecycle()
    val battleLogs by viewModel.battleLogs.collectAsStateWithLifecycle()
    val alliances by viewModel.alliances.collectAsStateWithLifecycle()
    val currentAlliance by viewModel.currentAlliance.collectAsStateWithLifecycle()
    val myInvites by viewModel.myInvites.collectAsStateWithLifecycle()
    val messages by viewModel.allianceMessages.collectAsStateWithLifecycle()
    val rallies by viewModel.allianceRallies.collectAsStateWithLifecycle()
    val aidRequests by viewModel.allianceAidRequests.collectAsStateWithLifecycle()
    val strongholds by viewModel.strongholds.collectAsStateWithLifecycle()
    val embassyState by viewModel.embassy.collectAsStateWithLifecycle()
    val gearState by viewModel.gearState.collectAsStateWithLifecycle()
    val armoryActions = ArmoryActions(
        state = gearState, onLoad = viewModel::loadGear, onForge = viewModel::forgeGear, onEquip = viewModel::equipGear,
        onUnequip = viewModel::unequipGear, onDismantle = viewModel::dismantleGear, onFuse = viewModel::fuseMaterials, onFinishFuse = viewModel::finishFusion,
        onSavePreset = viewModel::savePreset, onApplyPreset = viewModel::applyPreset
    )
    val helpRequests by viewModel.helpRequests.collectAsStateWithLifecycle()
    val helpPearls by viewModel.helpPearls.collectAsStateWithLifecycle()
    // quick help: keep allies' help requests fresh so the quick-help bubble pops up over the Alliance shield
    val helpAllianceId = currentAlliance?.id.orEmpty()
    LaunchedEffect(helpAllianceId) {
        if (helpAllianceId.isNotBlank()) while (true) { viewModel.loadHelps(); kotlinx.coroutines.delay(30_000) }
    }
    val hunting by viewModel.hunting.collectAsStateWithLifecycle()
    val incoming by viewModel.incoming.collectAsStateWithLifecycle()
    var incomingOpen by remember { mutableStateOf(false) }
    val helpActions = com.example.data.AllianceHelpActions(
        requests = helpRequests, myId = viewModel.currentUserId, onLoad = viewModel::loadHelps,
        onRequest = viewModel::requestHelp, onHelpAll = viewModel::helpAllAllies,
        onHelpOne = viewModel::helpAlly, pearls = helpPearls.first, pearlsLeft = helpPearls.second,
        chests = hunting.chests, onOpenChests = viewModel::openAllianceChests
    )
    val tradeState by viewModel.tradeStatus.collectAsStateWithLifecycle()
    val pacts by viewModel.alliancePacts.collectAsStateWithLifecycle()
    val realms by viewModel.realms.collectAsStateWithLifecycle()
    val camps by viewModel.camps.collectAsStateWithLifecycle()
    val viewedRealmId by viewModel.viewedRealmId.collectAsStateWithLifecycle()
    val mapEmpire by viewModel.mapEmpire.collectAsStateWithLifecycle()
    val landmarks by viewModel.landmarks.collectAsStateWithLifecycle()
    val dragons by viewModel.dragons.collectAsStateWithLifecycle()
    val wyrm by viewModel.wyrm.collectAsStateWithLifecycle()
    val wyrmShop by viewModel.wyrmShop.collectAsStateWithLifecycle()
    val upkeepCity by viewModel.upkeep.collectAsStateWithLifecycle()
    val spawns by viewModel.spawns.collectAsStateWithLifecycle()
    val banners by viewModel.banners.collectAsStateWithLifecycle()
    val allianceOverview by viewModel.allianceOverview.collectAsStateWithLifecycle()
    val allianceMembers by viewModel.allianceMembers.collectAsStateWithLifecycle()
    val teleportInvites by viewModel.teleportInvites.collectAsStateWithLifecycle()
    val allianceApplications by viewModel.allianceApplications.collectAsStateWithLifecycle()
    val myApplications by viewModel.myApplications.collectAsStateWithLifecycle()
    val nowEpochMs by viewModel.nowEpochMs.collectAsStateWithLifecycle()
    if (incomingOpen) IncomingDialog(incoming, nowEpochMs) { incomingOpen = false }
    // part 171: new and migrating lords pick their district (once, in their first day in a realm)
    var districtChoices by remember { mutableStateOf<com.example.data.DistrictChoices?>(null) }
    val homeRealmKey = (empireState as? UiState.Success)?.data?.homeRealmId
    LaunchedEffect(homeRealmKey) {
        if (homeRealmKey.isNullOrBlank()) return@LaunchedEffect
        com.example.data.DistrictWarRepository().choices()
            .onSuccess { c -> if (c != null && c.pickUntilMs > System.currentTimeMillis()) districtChoices = c }
    }
    districtChoices?.let { c ->
        DistrictPickerDialog(c, onPick = { slot, name, keep -> viewModel.chooseDistrict(slot, name, keep); districtChoices = null },
            onLater = { districtChoices = null })
    }
    val perResourceLastHarvestMs by viewModel.perResourceLastHarvestMs.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val mail by viewModel.mail.collectAsStateWithLifecycle()
    val scoutReportsAll by viewModel.scoutReports.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    GameAudioEffects(selectedTab, AttackEdge.active(incoming, nowEpochMs), battleLogs, viewModel.currentUserId)   // part 205
    val mailCtx = LocalContext.current
    // part 151: private chats count toward the Mail badge; the list refreshes every 30 s (and when Chat closes)
    val chatRooms by viewModel.chatRooms.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { while (true) { viewModel.refreshChatRooms(); kotlinx.coroutines.delay(30_000) } }
    val mailUnread = remember(mail, battleLogs, scoutReportsAll, messages, selectedTab, chatRooms) {
        mailUnreadTotal(mailCtx, viewModel.currentUserId, mail, battleLogs, scoutReportsAll, messages) +
            chatRooms.filter { it.direct }.sumOf { it.unread }
    }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMsg) {
        val msg = snackbarMsg
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Back press from secondary tabs returns to Citadel Home cleanly
    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val empire = (empireState as? UiState.Success)?.data
    AlertTimers(empire = empire, marches = marches, myUid = viewModel.currentUserId)
    var showAvatarPicker by remember { mutableStateOf(false) }
    var profileUid by remember { mutableStateOf<String?>(null) }
    var rankingsOpen by remember { mutableStateOf(false) }
    var mailComposeTo by remember { mutableStateOf<String?>(null) }
    var vipOpen by rememberSaveable { mutableStateOf(false) }
    var gemShopOpen by rememberSaveable { mutableStateOf(false) }
    var allianceTechOpen by rememberSaveable { mutableStateOf(false) }
    val allianceTechState by viewModel.allianceTech.collectAsStateWithLifecycle()
    var honorShopOpen by rememberSaveable { mutableStateOf(false) }
    var decorateOpen by rememberSaveable { mutableStateOf(false) }
    var adminOpen by rememberSaveable { mutableStateOf(false) }
    val adminState by viewModel.admin.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.loadAdmin() }
    if (adminOpen && adminState.isAdmin) {
        val found by viewModel.adminFound.collectAsStateWithLifecycle()
        AdminScreen(state = adminState, found = found, onLoad = viewModel::loadAdmin, onFind = viewModel::adminFind,
            onGive = viewModel::adminGive, onAnnounce = viewModel::adminAnnounce, onWarn = viewModel::adminWarn,
            onMute = viewModel::adminMute, onDismiss = { adminOpen = false })
    }
    if (decorateOpen && empire != null) {
        val decor by viewModel.decor.collectAsStateWithLifecycle()
        DecorateScreen(state = decor, empire = empire, nowMs = nowEpochMs, onLoad = viewModel::loadDecor,
            onEquip = viewModel::equipDecor, onDismiss = { decorateOpen = false })
    }
    var allianceCitadelOpen by rememberSaveable { mutableStateOf(false) }
    if (allianceCitadelOpen && empire != null) {
        val citadel by viewModel.citadel.collectAsStateWithLifecycle()
        AllianceCitadelScreen(
            state = citadel, empire = empire, nowMs = nowEpochMs, onLoad = viewModel::loadCitadel,
            onStartJob = viewModel::startCitadelJob, onRecall = viewModel::recallCitadelJob, onCollect = viewModel::dismissCitadelJob,
            onQueue = viewModel::queueCitadelUpgrade, onStartUpgrade = viewModel::startCitadelUpgrade,
            onCancelUpgrade = viewModel::cancelCitadelUpgrade, onSetPreferred = viewModel::setCitadelPreferred,
            onDismiss = { allianceCitadelOpen = false }
        )
    }
    var bagOpen by rememberSaveable { mutableStateOf(false) }
    var shieldOpen by rememberSaveable { mutableStateOf(false) }
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    var chatStartRoom by rememberSaveable { mutableStateOf<String?>(null) }   // part 147: a private chat opened from Mail
    // part 188: "short on resources: open crates from your bag?" for research, training, promoting, upgrading and healing
    val unpackAsk by viewModel.unpackAsk.collectAsStateWithLifecycle()
    unpackAsk?.let { ask -> BagUnpackDialog(ask.what, ask.missing, onOpen = viewModel::confirmUnpack, onDismiss = viewModel::cancelUnpack) }
    // part 192 (#278): an ally starts a rally: pop up "Join?" once per rally
    RallyAlertLayer(empire, rallies, nowEpochMs, RallyActions(empire, eta = { viewModel.rallyJoinEta(it) },
        send = { r, t, done -> viewModel.joinRallyWith(r, t, done) }))
    if (chatOpen) {
        ChatScreen(
            viewModel = viewModel,
            startTab = if (currentAlliance != null) com.example.data.ChatTab.ALLIANCE else com.example.data.ChatTab.KINGDOM,
            inAlliance = currentAlliance != null,
            onViewProfile = { uid -> chatOpen = false; chatStartRoom = null; profileUid = uid },
            onDismiss = { chatOpen = false; chatStartRoom = null; viewModel.refreshChatRooms() },
            startRoomId = chatStartRoom,
            // part 151: a tapped coordinate closes chat and shows that spot on the realm map
            onJumpTo = { x, y -> chatOpen = false; chatStartRoom = null; selectedTab = 1; com.example.data.MapJump.request.value = x to y },
            nowMs = nowEpochMs
        )
    }
    if (shieldOpen && empire != null) {
        ShieldDialog(empire = empire, nowEpochMs = nowEpochMs, onActivate = viewModel::activateShield, onDismiss = { shieldOpen = false })
    }
    if (bagOpen && empire != null) {
        val upkeep by viewModel.upkeep.collectAsStateWithLifecycle()
        ItemsScreen(empire = empire, upkeepPerHour = upkeep, onLoad = viewModel::loadUpkeep, onOpenCrate = viewModel::openCrates,
            onUseItem = { item, arg -> viewModel.buyGemItem(item, arg, useItem = true) },
            onOpenStore = { gemShopOpen = true }, onDismiss = { bagOpen = false },
            lootLog = viewModel.lootLog.collectAsStateWithLifecycle().value, onLoadLootLog = viewModel::loadLootLog)
    }
    if (allianceTechOpen && empire != null) {
        val tech by viewModel.allianceTech.collectAsStateWithLifecycle()
        val lastDonation by viewModel.lastDonation.collectAsStateWithLifecycle()
        val techRanks by viewModel.techRankings.collectAsStateWithLifecycle()
        AllianceTechScreen(empire = empire, state = tech, nowMs = nowEpochMs, lastDonation = lastDonation, rankings = techRanks,
            onLoad = viewModel::loadAllianceTech, onDonate = viewModel::donateAllianceTech, onResearch = viewModel::startAllianceTechResearch,
            onRecommend = viewModel::setAllianceTechRecommended, onClearCooldown = viewModel::clearDonationCooldown,
            onLoadRankings = viewModel::loadTechRankings, onOpenShop = { honorShopOpen = true }, onDismiss = { allianceTechOpen = false })
    }
    if (honorShopOpen && empire != null) {
        val store by viewModel.allianceStore.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { viewModel.loadAllianceStore() }
        GemShopScreen(empire = empire, nowMs = nowEpochMs, onBuy = { item, arg -> viewModel.buyGemItem(item, arg, honor = true) },
            onDismiss = { honorShopOpen = false }, honor = true, store = store, onStock = viewModel::stockAllianceStore)
    }
    if (gemShopOpen && empire != null) {
        GemShopScreen(empire = empire, nowMs = nowEpochMs, onBuy = { item, arg -> viewModel.buyGemItem(item, arg) }, onDismiss = { gemShopOpen = false },
            onUse = { item, arg -> viewModel.buyGemItem(item, arg, useItem = true) },
            onBuyToBag = viewModel::buyGemItemToBag)
    }
    if (vipOpen && empire != null) {
        val storeBuys by viewModel.vipStoreBuys.collectAsStateWithLifecycle()
        VipScreen(empire = empire, nowMs = nowEpochMs, onDismiss = { vipOpen = false },
            onClaimChest = viewModel::claimVipChest, onOpenGemShop = { gemShopOpen = true },
            storeBuys = storeBuys, onOpenStore = viewModel::loadVipStore, onBuy = viewModel::buyVipItem)
    }
    var talentsOpen by rememberSaveable { mutableStateOf(false) }
    var talentFocus by rememberSaveable { mutableStateOf<String?>(null) }   // a node to open the tree on (part 134)
    var skillDrawerOpen by rememberSaveable { mutableStateOf(false) }
    var sanctumOpen by rememberSaveable { mutableStateOf(false) }   // part 135
    var heroesOpen by rememberSaveable { mutableStateOf(false) }
    // part 155: estate production overview (from the HUD's resources) and Stats & Bonuses
    var resourceSheet by remember { mutableStateOf<com.example.data.ResourceType?>(null) }
    var statsGroup by remember { mutableStateOf<String?>(null) }
    resourceSheet?.let { res ->
        val eco by viewModel.economy.collectAsStateWithLifecycle()
        val owned = (empire?.items?.get(com.example.data.GemItem.PROD_BOOST_1D.name) ?: 0L) + (empire?.items?.get(com.example.data.GemItem.PROD_BOOST_7D.name) ?: 0L)
        ResourceOverviewSheet(eco, res, nowEpochMs, owned, onRefresh = { viewModel.refreshEconomy(force = true) },
            onSeeSources = { resourceSheet = null; statsGroup = "ECONOMY" },
            onUseBoost = {
                val item = if ((empire?.items?.get(com.example.data.GemItem.PROD_BOOST_1D.name) ?: 0L) > 0) com.example.data.GemItem.PROD_BOOST_1D
                    else com.example.data.GemItem.PROD_BOOST_7D
                if (owned > 0) { viewModel.buyGemItem(item, useItem = true); viewModel.refreshEconomy(force = true) } else { resourceSheet = null; gemShopOpen = true }
            },
            onDismiss = { resourceSheet = null }, crates = empire?.bag.orEmpty(), onOpenCrate = viewModel::openCrates)
    }
    statsGroup?.let { g ->
        val stats by viewModel.bonusStats.collectAsStateWithLifecycle()
        CastleBonusStatsScreen(stats, g, onLoad = viewModel::loadBonusStats,
            onUpgrade = { src ->
                statsGroup = null
                when (src) {
                    com.example.data.StatSource.TALENTS -> talentsOpen = true
                    com.example.data.StatSource.VIP -> vipOpen = true
                    com.example.data.StatSource.TITLE, com.example.data.StatSource.LOOKS -> decorateOpen = true
                    com.example.data.StatSource.HEROES -> heroesOpen = true
                    com.example.data.StatSource.ALLIANCE -> allianceTechOpen = true
                    com.example.data.StatSource.BOOST -> gemShopOpen = true
                    else -> selectedTab = 0
                }
            },
            onDismiss = { statsGroup = null })
    }
    var tavernOpen by rememberSaveable { mutableStateOf(false) }
    var arenaOpen by rememberSaveable { mutableStateOf(false) }
    var expeditionOpen by rememberSaveable { mutableStateOf(false) }
    val heroState by viewModel.heroState.collectAsStateWithLifecycle()
    val heroActions = HeroActions(state = heroState, onLoad = viewModel::loadHeroes, onAscend = viewModel::ascendHero,
        onTomes = viewModel::useHeroTomes, onSkill = viewModel::upgradeHeroSkill, onSetMarch = viewModel::setMarchHeroes, onOpenTavern = { tavernOpen = true }, onOpenArena = { arenaOpen = true }, onOpenExpedition = { expeditionOpen = true })
    var campaignOpen by rememberSaveable { mutableStateOf(false) }
    var eventsOpen by rememberSaveable { mutableStateOf(false) }
    var eventCenterOpen by rememberSaveable { mutableStateOf(false) }
    var riseOpen by rememberSaveable { mutableStateOf(false) }
    var wyrmOpen by rememberSaveable { mutableStateOf(false) }
    var courtOpen by rememberSaveable { mutableStateOf(false) }
    profileUid?.let { uid ->
        val myRole = currentAlliance?.roleOf(viewModel.currentUserId) ?: "NONE"
        LordProfileSheet(
            playerId = uid,
            isMe = uid == viewModel.currentUserId,
            myAllianceId = empire?.allianceId.orEmpty(),
            reloadKey = "${empire?.lordName}|${empire?.avatar}|${empire?.power}",
            loadProfile = viewModel::loadProfile,
            canInvite = myRole == "LEADER" || myRole == "OFFICER",
            onInvite = {
                kingdoms.firstOrNull { it.ownerUid == uid }?.let { viewModel.inviteLord(it) }
                profileUid = null
            },
            onChangeAvatar = { showAvatarPicker = true },
            onRename = viewModel::renameLord,
            onSetMotto = viewModel::setMotto,
            onDismiss = { profileUid = null },
            onOpenTalents = { profileUid = null; talentsOpen = true },
            onOpenHeroes = { profileUid = null; heroesOpen = true },
            myEmpire = empire,
            armory = armoryActions,
            onMail = { name -> profileUid = null; mailComposeTo = name; selectedTab = MAIL_TAB },
            onChat = { uid -> profileUid = null; viewModel.openDirectChat(uid, null) { r -> chatStartRoom = r; chatOpen = true } },
            onSetLordSkin = viewModel::setLordSkin,
            onOpenRankings = { profileUid = null; rankingsOpen = true },
            onOpenStats = { profileUid = null; statsGroup = "ECONOMY" },
            onSignOut = { profileUid = null; signOutUser(credentialManager = credentialManager, scope = scope, onSignOutComplete = onSignedOut) }
        )
    }
    // part 102: rankings live behind your avatar (Profile → Rankings), not on the bottom bar
    if (rankingsOpen && empire != null) {
        RankingsDialog(
            empire = empire,
            kingdoms = kingdoms,
            alliances = alliances,
            onViewProfile = { uid -> rankingsOpen = false; profileUid = uid },
            onDismiss = { rankingsOpen = false }
        )
    }
    // Watchtower: the list of scout reports, and the report on screen
    val scoutReports by viewModel.scoutReports.collectAsStateWithLifecycle()
    val openScoutReport by viewModel.openScoutReport.collectAsStateWithLifecycle()
    var scoutReportsOpen by remember { mutableStateOf(false) }
    if (scoutReportsOpen && empire != null) {
        ScoutReportsScreen(
            reports = scoutReports,
            myUid = viewModel.currentUserId,
            watchtowerLevel = empire.watchtowerLevel,
            nowEpochMs = nowEpochMs,
            onRefresh = viewModel::loadScoutReports,
            onOpen = { viewModel.showScoutReport(it) },
            onDismiss = { scoutReportsOpen = false }
        )
    }
    // part 196: a tapped report coordinate: go to the map and close the report screens over it
    val openMapAsk by com.example.data.MapJump.openMap.collectAsStateWithLifecycle()
    LaunchedEffect(openMapAsk) {
        if (openMapAsk == 0) return@LaunchedEffect
        selectedTab = 1; scoutReportsOpen = false; viewModel.showScoutReport(null); chatOpen = false; chatStartRoom = null
    }
    openScoutReport?.let { rep ->
        ScoutReportDialog(report = rep, myUid = viewModel.currentUserId, nowEpochMs = nowEpochMs,
            onDismiss = { viewModel.showScoutReport(null) },
            onShare = { t, n -> viewModel.shareToChat(t, "SCOUT", rep.id, note = n) })
    }
    if (heroesOpen) HeroesScreen(actions = heroActions, onDismiss = { heroesOpen = false })
    if (arenaOpen) {
        val arena by viewModel.arena.collectAsStateWithLifecycle()
        ArenaScreen(st = arena, heroes = heroState, onLoad = { viewModel.loadArena(); viewModel.loadHeroes() }, onSetTeam = viewModel::setArenaTeam,
            onFight = viewModel::arenaFight, onBuyTicket = viewModel::arenaBuyTicket, onClaim = viewModel::claimArenaReward, onShop = viewModel::arenaShop,
            onDismiss = { arenaOpen = false })
    }
    if (expeditionOpen && empire != null) {
        val exp by viewModel.expedition.collectAsStateWithLifecycle()
        ExpeditionScreen(st = exp, empire = empire, onLoad = viewModel::loadExpedition, onFight = viewModel::expeditionFight,
            onClaimIdle = viewModel::claimExpeditionIdle, onDismiss = { expeditionOpen = false })
    }
    if (tavernOpen) {
        val tavern by viewModel.tavern.collectAsStateWithLifecycle()
        val pulls by viewModel.pulls.collectAsStateWithLifecycle()
        TavernScreen(status = tavern, results = pulls, nowMs = nowEpochMs, onLoad = viewModel::loadTavern, onSummon = viewModel::summon,
            onClearResults = viewModel::clearPulls, onDismiss = { tavernOpen = false })
    }
    // Lord talents (from Iron Crown), opened from your own profile
    if (sanctumOpen && empire != null) {
        CommandSanctumDialog(
            empire = empire, onDismiss = { sanctumOpen = false },
            onCast = viewModel::castLordSkill,
            onOpenTalents = { focus -> sanctumOpen = false; talentFocus = focus; talentsOpen = true },
            onUpgrade = { viewModel.upgradeBuilding(com.example.data.BuildingType.SANCTUM) },
            savedPresets = gearState.presets, activePreset = empire.activePreset, onApplyPreset = viewModel::applyPreset
        )
    }
    if (talentsOpen && empire != null) {
        LordTalentTreeScreen(   // part 133: the three trees
            empire = empire,
            onLearn = viewModel::learnTalentNode,
            onReset = viewModel::resetTalents,
            onDismiss = { talentsOpen = false; talentFocus = null },
            focusNodeId = talentFocus,
            savedPresets = gearState.presets,
            activePreset = empire.activePreset,
            onLoadPresets = viewModel::loadGear,
            onSavePreset = viewModel::savePreset,
            onApplyPreset = viewModel::applyPreset
        )
    }
    if (courtOpen) {
        val court by viewModel.royalCourt.collectAsStateWithLifecycle()
        RoyalCourtScreen(
            court = court,
            onRefresh = viewModel::loadRoyalCourt,
            onGrant = viewModel::grantTitle,
            onRevoke = viewModel::revokeTitle,
            onDecree = viewModel::issueDecree,
            onDismiss = { courtOpen = false }
        )
    }
    // part 118: the Events button opens the Event Center; each row opens its event
    if (eventCenterOpen) {
        val cal by viewModel.eventCalendar.collectAsStateWithLifecycle()
        EventCenterScreen(cal = cal, nowMs = nowEpochMs, onLoad = viewModel::loadEventCalendar, onDismiss = { eventCenterOpen = false },
            onOpen = { ev ->
                when (ev) {
                    com.example.data.CalendarEvent.DUEL -> eventsOpen = true
                    com.example.data.CalendarEvent.RISE -> riseOpen = true
                    com.example.data.CalendarEvent.WYRM -> wyrmOpen = true
                    com.example.data.CalendarEvent.ARENA -> arenaOpen = true
                    com.example.data.CalendarEvent.CAMPAIGN -> campaignOpen = true
                    else -> Unit
                }
            })
    }
    if (wyrmOpen && empire != null) {
        WyrmEventScreen(
            state = wyrm, shop = wyrmShop, empire = empire, alliance = currentAlliance, nowEpochMs = nowEpochMs,
            onStrike = viewModel::strikeWyrm, onRally = viewModel::rallyWyrm, onLoadShop = viewModel::loadWyrmShop,
            onBuy = { viewModel.buyWyrmItem(it) }, onSetCosmetics = viewModel::setCosmetics, onDismiss = { wyrmOpen = false }
        )
    }
    if (eventsOpen) {
        val duel by viewModel.duel.collectAsStateWithLifecycle()   // part 70: the weekly Duel replaces the old weekly event
        DuelScreen(st = duel, nowMs = nowEpochMs, onLoad = viewModel::loadDuel, onClaim = viewModel::claimDuelChest, onDismiss = { eventsOpen = false })
    }
    if (campaignOpen && empire != null) {
        CampaignScreen(empire = empire, onAttack = viewModel::campaignAttack, onDismiss = { campaignOpen = false })
    }
    // Daily quests and login calendar: opens by itself once per launch when a login reward is waiting
    var questsOpen by rememberSaveable { mutableStateOf(false) }
    // Part 137: a quest's Go button: some targets live on the city, some elsewhere
    var questGo by remember { mutableStateOf<com.example.data.QuickAction?>(null) }
    val goQuest: (com.example.data.QuickAction) -> Unit = { a ->
        questsOpen = false
        when (a) {
            com.example.data.QuickAction.Realm -> selectedTab = 1
            com.example.data.QuickAction.Alliance -> selectedTab = 2
            com.example.data.QuickAction.Heroes -> heroesOpen = true
            com.example.data.QuickAction.Arena -> arenaOpen = true
            com.example.data.QuickAction.Tavern -> tavernOpen = true
            else -> { selectedTab = 0; questGo = a }
        }
    }
    val growthState by viewModel.growth.collectAsStateWithLifecycle()
    LaunchedEffect(empire?.id) { if (empire != null) { viewModel.loadChapter(); viewModel.loadGrowth() } }
    var loginPopupShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(empire != null) {
        val e = empire
        if (e != null && !loginPopupShown && com.example.data.Daily.canClaimLogin(e, System.currentTimeMillis())) {
            loginPopupShown = true
            questsOpen = true
        }
    }
    val tutorialCtx = LocalContext.current
    if (questsOpen) LaunchedEffect(Unit) { com.example.data.Tutorial.mark(tutorialCtx, com.example.data.TutorialStep.QUESTS) }
    val activityState by viewModel.activity.collectAsStateWithLifecycle()
    val chapterState by viewModel.chapter.collectAsStateWithLifecycle()
    if (questsOpen && empire != null) {
        DailyQuestsScreen(
            empire = empire,
            nowEpochMs = nowEpochMs,
            onClaimQuest = viewModel::claimDailyQuest,
            onClaimChest = viewModel::claimDailyChest,
            onClaimLogin = viewModel::claimLoginReward,
            onDismiss = { questsOpen = false },
            activity = activityState,
            onLoadActivity = viewModel::loadActivity,
            onClaimActivity = viewModel::claimActivityChest,
            onClaimExquisite = viewModel::claimActivityExquisite,
            onClaimWeekly = viewModel::claimActivityWeekly,
            chapter = chapterState,
            onLoadChapter = viewModel::loadChapter,
            onClaimChapter = viewModel::claimChapter,
            onClaimChapterTask = viewModel::claimChapterTask,
            growth = growthState,
            onLoadGrowth = viewModel::loadGrowth,
            onClaimGrowth = viewModel::claimGrowth,
            onGo = goQuest,
            onOpenRise = if (System.currentTimeMillis() - empire.createdAtMs < 10L * 86_400_000L || empire.createdAtMs == 0L) ({ riseOpen = true }) else null
        )
    }
    if (riseOpen) {
        val rise by viewModel.rise.collectAsStateWithLifecycle()
        RiseScreen(st = rise, nowMs = nowEpochMs, onLoad = viewModel::loadRise, onClaim = viewModel::claimRise, onDismiss = { riseOpen = false })
    }
    val pickerContext = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.uploadAvatar(pickerContext, uri)
    }
    if (showAvatarPicker) {
        AvatarPickerDialog(
            current = empire?.avatar ?: "crest:1",
            onPick = { viewModel.setAvatar(it); showAvatarPicker = false },
            onDismiss = { showAvatarPicker = false },
            onUpload = {
                showAvatarPicker = false
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = ObsidianVoid,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column {
                    CrownfallTopResourceHud(
                        empire = empire,
                        alliance = currentAlliance,
                        nowEpochMs = nowEpochMs,
                        perResourceLastHarvestMs = perResourceLastHarvestMs,
                        onAvatarClick = { profileUid = viewModel.currentUserId },
                        onVipClick = { vipOpen = true },
                        onGemsClick = { gemShopOpen = true },
                        onBagClick = { bagOpen = true },
                        onShieldClick = { shieldOpen = true },
                        onResourceClick = { resourceSheet = it }
                    )
                    IncomingBanner(incoming, nowEpochMs) { incomingOpen = true }
                }
            },
            bottomBar = {
                if (!useRail) {
                    CrownfallBottomBar(
                        selectedTab = selectedTab,
                        mailBadge = mailUnread,
                        chatLine = if (currentAlliance != null) latestChatLine(messages) else null,
                        onSelect = { selectedTab = it },
                        onLord = { profileUid = viewModel.currentUserId },
                        onChat = { chatOpen = true },
                        onHeroes = { heroesOpen = true },
                        onBag = { bagOpen = true },
                        helpCount = if (currentAlliance != null) helpActions.canHelp.size else 0,
                        helpPearls = com.example.data.HelpPearls.forHelps(helpActions.canHelp.size, helpActions.pearlsLeft),
                        onQuickHelp = viewModel::helpAllAllies
                    )
                }
            }
        ) { innerPadding ->
            // The citadel and realm map fill the whole screen; the top and bottom bars float over them.
            val fullBleed = (selectedTab == 0 || selectedTab == 1) && !useRail
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (fullBleed) PaddingValues(0.dp) else innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = BasaltSlate,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        CrownfallDestinations.forEachIndexed { index, dest ->
                            if (index == WAR_TAB_RETIRED) return@forEachIndexed   // part 105: no War tab
                            val selected = selectedTab == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    NavIcon(dest, selected, badge = if (index == MAIL_TAB) mailUnread else 0)
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = DarkInkOnGold,
                                    selectedTextColor = CrownGold,
                                    indicatorColor = CrownGold,
                                    unselectedIconColor = WeatheredAsh,
                                    unselectedTextColor = WeatheredAsh
                                ),
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (val state = empireState) {
                        UiState.Loading -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = CrownGold)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Raising Your Obsidian Citadel…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ParchmentIvory
                                )
                            }
                        }

                        is UiState.Error -> {
                            ObsidianCard(
                                highlightBorder = EmberCrimson,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp)
                                    .widthIn(max = 460.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.error_load_failed),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = EmberCrimson
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ParchmentIvory
                                )
                            }
                        }

                        is UiState.Success -> {
                            val emp = state.data
                            val contentModifier = if (selectedTab == 0 || selectedTab == 1) {
                                Modifier.fillMaxSize()
                            } else {
                                Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 720.dp)
                            }
                            Box(modifier = contentModifier) {
                                when (selectedTab) {
                                    0 -> CitadelScreen(
                                        empire = emp,
                                        onOpenAllianceTech = { allianceTechOpen = true },
                                        alliance = currentAlliance,
                                        nowEpochMs = nowEpochMs,
                                        perResourceLastHarvestMs = perResourceLastHarvestMs,
                                        onCollectTribute = viewModel::collectTribute,
                                        onCollectSingleResource = viewModel::collectSingleResource,
                                        onUpgradeBuilding = viewModel::upgradeBuilding,
                                        onSpeedupBuilding = viewModel::speedupBuilding,
                                        onSpeedupBuild2 = viewModel::speedupBuild2,
                                        onUnpackUpgrade = viewModel::unpackAndUpgrade,
                                        onUpgradePlot = viewModel::upgradePlot,
                                        onTrainTroops = viewModel::trainTroops,
                                        onSpeedupTraining = viewModel::speedupTraining,
                                        onStartResearch = viewModel::startResearch,
                                        onSpeedupResearch = viewModel::speedupResearch,
                                        onOpenScoutReports = { scoutReportsOpen = true },
                                        onOpenQuests = { questsOpen = true },
                                        pendingGo = questGo,
                                        questBadge = com.example.data.Quests.ready(chapterState, growthState),
                                        onGoConsumed = { questGo = null },
                                        onGoElsewhere = goQuest,
                                        onOpenCampaign = { campaignOpen = true },
                                        onOpenEvents = { eventCenterOpen = true },
                                        onHealWounded = viewModel::healWounded,
                                        onStartHeal = viewModel::startHeal,
                                        onQuickHealAll = viewModel::vipQuickHeal,
                                        embassy = embassyState,
                                        onLoadEmbassy = viewModel::loadEmbassy,
                                        onFinishTraps = viewModel::finishTraps,
                                        onRepairTraps = viewModel::repairTraps,
                                        onRecallReinforcement = viewModel::recallReinforcement,
                                        onDismissReinforcement = viewModel::dismissReinforcement,
                                        onHealNow = viewModel::healNow,
                                        onSpeedupHeal = viewModel::speedUpHeal,
                                        onPromoteTroops = viewModel::promoteTroops,
                                        onUpgradeTroops = viewModel::upgradeTroops,
                                        onSaveFormation = viewModel::saveMarchFormation,
                                        upkeepPerHour = upkeepCity,
                                        onLoadUpkeep = viewModel::loadUpkeep,
                                        onTrainTier = { t, n, tier -> viewModel.trainTroops(t, n, tier) },
                                        onQuickTrainTier = { t, n, tier -> viewModel.quickTrain(t, n, tier) },
                                        armory = armoryActions,
                                        help = helpActions,
                                        onBuildTraps = viewModel::buildTraps,
                                        onQuickTrain = viewModel::quickTrain,
                                        myMarches = marches.filter { it.ownerUid == viewModel.currentUserId },
                                        onOpenRealm = { selectedTab = 1 },
                                        onOpenTalents = { talentsOpen = true },
                                        onOpenHeroes = { heroesOpen = true },
                                        onOpenDecorate = { decorateOpen = true },
                                        isAdmin = adminState.isAdmin,
                                        onOpenAdmin = { adminOpen = true },
                                        onRepairWall = viewModel::repairWall,
                                        onReviveSanctuary = viewModel::reviveSanctuary,
                                        onOpenVip = { vipOpen = true },
                                        onOpenTavern = { tavernOpen = true },
                                        onOpenSanctum = { sanctumOpen = true },
                                        hudPadding = if (fullBleed) innerPadding else PaddingValues(0.dp)
                                    )

                                    1 -> {
                                      androidx.compose.runtime.LaunchedEffect(Unit) { viewModel.loadHeroes() }   // the Dispatch hero picker (part 78)
                                      RealmMapScreen(
                                        empire = mapEmpire ?: emp,
                                        alliance = currentAlliance,
                                        kingdoms = kingdoms,
                                        activeMarches = marches.filter {
                                            it.realmId == (viewedRealmId ?: emp.homeRealmId)
                                        },
                                        nowEpochMs = nowEpochMs,
                                        onDispatchMarch = viewModel::dispatchMarch,
                                        onRecallMarch = viewModel::recallMarch,
                                        onResolveMarch = viewModel::resolveMarchNow,
                                        onSpeedupMarch = viewModel::speedupMarch,
                                        onInstantReturn = viewModel::instantReturn,
                                        onMonsterHits = viewModel::setNextHits,
                                        heroState = viewModel.heroState.collectAsStateWithLifecycle().value,
                                        onMarchHeroes = viewModel::setNextHeroes,
                                        spawns = spawns,
                                        banners = banners,
                                        onPlantBanner = viewModel::plantBanner,
                                        onLeaveBannerBuild = viewModel::leaveBannerBuild,
                                        onPlaceAllianceBuilding = viewModel::placeAllianceBuilding,
                                        onBuildMine = viewModel::buildAllianceMine,
                                        onRallyBoss = viewModel::rallyBoss,
                                        onLaunchRally = viewModel::launchAllianceRally,
                                        onLaunchRallyTimed = { a, b, c, d, e, f, w -> viewModel.launchAllianceRally(a, b, c, d, e, f, w) },
                                        strongholds = strongholds,
                                        pactAllianceIds = pacts.filter { it.status == "ACTIVE" }
                                            .map { it.otherAllianceId }.toSet(),
                                        onFoundStronghold = viewModel::foundStronghold,
                                        onRelocateStronghold = viewModel::relocateStronghold,
                                        onReinforceStronghold = viewModel::reinforceStronghold,
                                        tradeStatus = tradeState,
                                        onOpenTrade = viewModel::loadTradeStatus,
                                        onSendResources = viewModel::sendResources,
                                        onWithdrawGarrison = viewModel::withdrawGarrison,
                                        onOpenCitadel = { allianceCitadelOpen = true },
                                        onCallForAid = viewModel::callForAid,
                                        onEndCallForAid = viewModel::endCallForAid,
                                        realms = realms,
                                        viewedRealmId = viewedRealmId.orEmpty(),
                                        homeEmpire = emp,
                                        camps = camps,
                                        onSelectRealm = viewModel::selectRealm,
                                        onMigrateRealm = viewModel::migrateRealm,
                                        allianceMembers = allianceMembers,
                                        onWarCross = { slot -> viewModel.warTeleport(slot) },
                                        onWarReturn = { viewModel.warReturnHome() },
                                        teleportInvites = teleportInvites,
                                        onLoadTeleportInvites = viewModel::loadTeleportInvites,
                                        onSendTeleportInvite = viewModel::sendTeleportInvite,
                                        onAnswerTeleportInvite = viewModel::answerTeleportInvite,
                                        onTeleportHere = { x, y -> viewModel.buyGemItem(com.example.data.GemItem.TELEPORT_PRECISE,
                                            kotlinx.serialization.json.buildJsonObject {
                                                put("x", kotlinx.serialization.json.JsonPrimitive(x * com.example.data.SERVER_MAP_SCALE + com.example.data.SERVER_MAP_SCALE / 2))
                                                put("y", kotlinx.serialization.json.JsonPrimitive(y * com.example.data.SERVER_MAP_SCALE + com.example.data.SERVER_MAP_SCALE / 2))
                                            }, useItem = (emp.items[com.example.data.GemItem.TELEPORT_PRECISE.name] ?: 0L) > 0) },
                                        onSendExpedition = viewModel::sendExpedition,
                                        onRecallCamp = viewModel::recallCamp,
                                        landmarks = landmarks,
                                        onAttackLandmark = viewModel::attackLandmark,
                                        onReinforceLandmark = viewModel::reinforceLandmark,
                                        onWithdrawLandmark = viewModel::withdrawLandmarkGarrison,
                                        onOpenRoyalCourt = { courtOpen = true },
                                        onViewProfile = { profileUid = it },
                                        dragons = dragons,
                                        onStrikeDragon = viewModel::strikeDragon,
                                        onRallyDragon = viewModel::rallyDragon,
                                        onLoadDragonBoard = viewModel::loadDragonBoard,
                                        wyrm = wyrm,
                                        onRememberSearch = viewModel::rememberMapSearch,
                                        onSaveFormation = { slot, name, army -> viewModel.saveMarchFormation(slot, name, army) },
                                        wyrmShop = wyrmShop,
                                        onStrikeWyrm = viewModel::strikeWyrm,
                                        onRallyWyrm = viewModel::rallyWyrm,
                                        onLoadWyrmShop = viewModel::loadWyrmShop,
                                        onBuyWyrm = { viewModel.buyWyrmItem(it) },
                                        onSetCosmetics = viewModel::setCosmetics,
                                        lootPreview = viewModel.lootPreview.collectAsStateWithLifecycle().value,
                                        onLoadLoot = viewModel::loadLootPreview,
                                        onScoutCastle = viewModel::scoutCastle,
                                        onShareSpot = { x, y, label, t, n -> viewModel.shareToChat(t, "COORD", x = x, y = y, label = label, note = n) },
                                        hudPadding = if (fullBleed) innerPadding else PaddingValues(0.dp),
                                        questsBadge = com.example.data.Daily.badge(emp, nowEpochMs),
                                        onOpenQuests = { questsOpen = true },
                                        onOpenCampaign = { campaignOpen = true },
                                        onOpenEvents = { eventCenterOpen = true }
                                    )
                                    }

                                    2 -> AllianceScreen(
                                        empire = emp,
                                        help = helpActions,
                                        currentAlliance = currentAlliance,
                                        allAlliances = alliances,
                                        kingdoms = kingdoms,
                                        myInvites = myInvites,
                                        messages = messages,
                                        rallies = rallies,
                                        aidRequests = aidRequests,
                                        nowEpochMs = nowEpochMs,
                                        onCreateAlliance = viewModel::createAlliance,
                                        onJoinAlliance = viewModel::joinAlliance,
                                        onDeclineInvite = viewModel::declineInvite,
                                        onLeaveOrDisband = viewModel::leaveOrDisbandAlliance,
                                        onSendMessage = viewModel::sendAllianceMessage,
                                        onLaunchQuickRally = viewModel::launchAllianceRally,
                                        onJoinRally = viewModel::joinAllianceRally,
                                        onResolveRally = viewModel::resolveAllianceRally,
                                        onRequestAid = viewModel::requestAllianceAid,
                                        onDonateAid = viewModel::donateAllianceAid,
                                        onContributeTech = { allianceTechOpen = true },
                                        onOpenCitadel = { allianceCitadelOpen = true },
                                        allianceTech = allianceTechState,
                                        onLoadTech = viewModel::loadAllianceTech,
                                        onInviteLord = viewModel::inviteLord,
                                        onToggleOfficer = viewModel::toggleOfficer,
                                        onTransferLeadership = viewModel::transferLeadership,
                                        onKickMember = viewModel::kickMember,
                                        rallyActions = RallyActions(emp, eta = { viewModel.rallyJoinEta(it) },
                                            send = { r, t, done -> viewModel.joinRallyWith(r, t, done) },
                                            kick = { r, uid -> viewModel.kickRallyJoiner(r, uid) },
                                            filter = { r, c, t -> viewModel.setRallyFilter(r, c, t) }),
                                        pacts = pacts,
                                        ownStronghold = strongholds.firstOrNull {
                                            emp.allianceId.isNotBlank() && it.allianceId == emp.allianceId
                                        },
                                        onProposePact = viewModel::proposePact,
                                        onRespondPact = viewModel::respondPact,
                                        onEndPact = viewModel::endPact,
                                        onViewProfile = { profileUid = it },
                                        overview = allianceOverview,
                                        members = allianceMembers,
                                        applications = allianceApplications,
                                        myApplications = myApplications,
                                        onUpdateSettings = viewModel::updateAllianceSettings,
                                        onSetAnnouncement = viewModel::setAllianceAnnouncement,
                                        onSetRank = viewModel::setMemberRank,
                                        onApply = viewModel::applyToAlliance,
                                        onCancelApplication = viewModel::cancelApplication,
                                        onRespondApplication = viewModel::respondApplication,
                                        onLoadLeaderboard = viewModel::loadLeaderboard
                                    )

                                    else -> MailScreen(
                                        myUid = viewModel.currentUserId,
                                        mail = mail,
                                        battleLogs = battleLogs,
                                        scoutReports = scoutReportsAll,
                                        allianceMessages = messages,
                                        inAlliance = currentAlliance != null,
                                        nowEpochMs = nowEpochMs,
                                        onRefresh = { viewModel.loadMail(); viewModel.loadScoutReports() },
                                        onOpenScoutReport = viewModel::showScoutReport,
                                        onRead = viewModel::markMailRead,
                                        onDelete = viewModel::deleteMail,
                                        onClaim = viewModel::claimMailGift,
                                        onSend = viewModel::sendMail,
                                        composeTo = mailComposeTo,
                                        onComposeConsumed = { mailComposeTo = null },
                                        onOpenChat = { other, subject -> viewModel.openDirectChat(other, subject) { r -> chatStartRoom = r; chatOpen = true } },
                                        directChats = chatRooms.filter { it.direct },
                                        onOpenRoom = { r -> chatStartRoom = r; chatOpen = true },
                                        onNewChat = { name -> viewModel.openDirectChatByName(name) { r -> chatStartRoom = r; chatOpen = true } },
                                        onShareReport = { kind, ref, t, n -> viewModel.shareToChat(t, kind, ref, note = n) },
                                        onClose = { selectedTab = 0 }
                                    )
                                }
                                // Part 137: the current Main Quest floats on the city, bottom-left
                                if (selectedTab == 0) {
                                    QuestFloatBar(chapterState, onClaim = viewModel::claimChapterTask, onGo = goQuest, onOpen = { questsOpen = true },
                                        modifier = Modifier.align(Alignment.BottomStart)
                                            .padding(bottom = if (fullBleed) innerPadding.calculateBottomPadding() else 0.dp)
                                            .padding(start = 8.dp, bottom = 8.dp))
                                }
                                // Part 138: Rise of the Citadel floats over the city and realm for new lords (days 1-10)
                                val riseState by viewModel.rise.collectAsStateWithLifecycle()
                                val riseWindow = emp.createdAtMs == 0L || System.currentTimeMillis() - emp.createdAtMs < 10L * 86_400_000L
                                LaunchedEffect(riseWindow) { if (riseWindow) viewModel.loadRise() }
                                // #235: the Quests/Events stack hangs from the top and these two from the bottom; on short
                                // screens (or big display/font size) they met. Measure the room and, when it is short, move
                                // them up beside the stack instead of on top of it.
                                val hudTop = if (fullBleed) innerPadding.calculateTopPadding() else 0.dp
                                val hudBottom = if (fullBleed) innerPadding.calculateBottomPadding() else 0.dp
                                if (selectedTab == 0 || selectedTab == 1) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.matchParentSize()) {
                                    val fit = HudSideLayout.fit(maxHeight, hudTop, hudBottom)
                                    if (riseWindow && riseState?.open != false) {
                                        RiseFloatingButton(riseState, nowEpochMs, onClick = { riseOpen = true },
                                            modifier = if (fit.riseBeside) Modifier.align(Alignment.TopEnd).padding(top = hudTop + 12.dp, end = 82.dp)
                                            else Modifier.align(Alignment.BottomEnd).padding(bottom = hudBottom).padding(end = 8.dp, bottom = HudSideLayout.RISE_BOTTOM))
                                    }
                                    // Part 134: Lord skill quick-cast on the city and realm screens
                                    LordSkillHudButton(
                                        empire = emp, onClick = { skillDrawerOpen = true },
                                        // map HUD tidy: on the realm map the crown sits at the right end of the location / Return row
                                        modifier = if (selectedTab == 1) Modifier.align(Alignment.BottomEnd).padding(bottom = hudBottom).padding(end = 8.dp, bottom = 2.dp)
                                        else if (fit.skillBeside) Modifier.align(Alignment.TopEnd).padding(top = hudTop + 116.dp, end = 82.dp)
                                        else Modifier.align(Alignment.BottomEnd).padding(bottom = hudBottom).padding(end = 8.dp, bottom = HudSideLayout.SKILL_BOTTOM)
                                    )
                                }
                                if (selectedTab == 0 || selectedTab == 1) {
                                    LordSkillDrawer(
                                        visible = skillDrawerOpen, empire = emp,
                                        onCast = viewModel::castLordSkill,
                                        onOpenTalents = { focus -> skillDrawerOpen = false; talentFocus = focus; talentsOpen = true },
                                        onDismiss = { skillDrawerOpen = false },
                                        modifier = Modifier.padding(bottom = if (fullBleed) innerPadding.calculateBottomPadding() else 0.dp)
                                    )
                                }
                                // First-time tutorial card (Citadel and Realm tabs)
                                if (!emp.tutorialDone && (selectedTab == 0 || selectedTab == 1)) {
                                    TutorialCard(
                                        empire = emp, nowEpochMs = nowEpochMs, onRealmTab = selectedTab == 1,
                                        onFinish = { skip -> viewModel.completeTutorial(skip) },
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                            .padding(bottom = if (fullBleed) innerPadding.calculateBottomPadding() else 0.dp)
                                            .padding(start = 12.dp, end = 12.dp, bottom = 84.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
            // part 121: a slow red glow round the screen while an enemy march is coming (Settings → Display)
        val edgeOn by com.example.notify.DisplayPrefs.attackEdge(androidx.compose.ui.platform.LocalContext.current).collectAsStateWithLifecycle()
        AttackEdgeGlow(active = edgeOn != false && AttackEdge.active(incoming, nowEpochMs))
    }
}

@Composable
private fun NavIcon(dest: NavDest, selected: Boolean, badge: Int) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (badge > 0) {
        BadgedBox(badge = { Badge { Text(if (badge > 99) "99+" else "$badge") } }) {
            Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(dest.labelRes))
    }
}
