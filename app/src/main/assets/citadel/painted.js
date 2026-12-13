/*
 * Crownfall painted citadel (part 85: the city map).
 *
 * One painted map (assets/painted/city.jpg, 2048x2048, drawn at 3072x3072): the obsidian citadel in
 * the middle with a pad for every building, and six districts outside the walls with 4 plots each
 * (Gold Mines north, Quarries west, Sawmills east, Field Camp south-west, Farms south, Drill Yard
 * south-east). Building pictures are placed on the pads and swap as they level up (4 stages);
 * buildings without pictures yet use a tap zone. Speaks the same API as the old 3D diorama:
 *   window.CrownfallDiorama.updateState / zoomIn / zoomOut / recenter / showHarvestPopup
 *   window.CrownfallBridge.onBuildingAction(key, INFO|UPGRADE|SPEEDUP|RECRUIT|REPORTS|HEAL|RESEARCH|FORGE) / onHarvestTapped / onDioramaReady
 */
(function () {
  "use strict";

  var ASSET = "https://citadel.crownfall.local/assets/painted/";
  var MAP = 2048;          // pixels in city.jpg
  var SC = 1.5;            // world pixels per map pixel
  var W = MAP * SC, H = MAP * SC;
  var TOWN = 2048;         // zoom reference: the old town painting's width

  // Pads in map pixels (centre of each paved platform), from the layout the map was painted on.
  // Part 226: the true 2:1 isometric citadel (Gemini layout over a pad guide in our exact angle, realistic repaint;
  // buildings sit square): keep terrace under the waterfall, three walled terraces stepping down to the south gate.
  var PADS = {
    KEEP: [1280, 400],                                                 // the high terrace under the mountain
    ALLIANCE_HALL: [1130, 625],                                        // the terrace below it
    ACADEMY: [630, 1050], EMBASSY: [1345, 1070],                       // upper courtyard, either wing
    ARCHERY: [870, 1125], STOREHOUSE: [1180, 1125],                    // upper courtyard, by the grand stairs
    MAGE_SPIRE: [450, 1245], SIEGE: [610, 1335],                       // lower courtyard, west
    FORGE: [1440, 1340], WATCHTOWER: [1565, 1265],                     // lower courtyard, east
    BARRACKS: [830, 1440], STABLES: [1225, 1440],                      // either side of the gate road
    MINT: [[470, 290], [660, 300], [420, 410], [600, 420]],
    QUARRY: [[230, 790], [420, 800], [130, 910], [310, 930]],
    LUMBER: [[1690, 930], [1890, 960], [1700, 1080], [1880, 1100]],
    HOSPITAL: [[230, 1700], [430, 1710], [140, 1800], [330, 1820]],
    FARM: [[840, 1860], [1250, 1820], [1520, 1965], [1210, 1990]],
    DRILL: [[1690, 1650], [1960, 1660], [1760, 1785], [1925, 1795]],
    SANCTUM: [[955, 850]]   // the third terrace, inside the walls
  };
  var GROUND = 30;         // map px from a pad's centre down to where a building stands

  // `x, y` (filled in below) is the ground point under the building (bottom-centre of its picture);
  // `w` is the picture width per stage, in world pixels.
  var BUILDINGS = {
    // Painted by Gemini to match the map (part 87): the obsidian castle, 4 levels, on the raised terrace.
    KEEP: { label: "Castle", sprites: ["castle_1.webp", "castle_2.webp", "castle_3.webp", "castle_4.webp"], w: [422, 422, 422, 422], flames: [], ground: 80 },
    ALLIANCE_HALL: { label: "Hall of War", sprites: ["hall_1.webp", "hall_2.webp", "hall_3.webp", "hall_4.webp"], w: [264, 264, 264, 263], ground: 50 },
    BARRACKS: { label: "Barracks", sprites: ["barracks_1.webp", "barracks_2.webp", "barracks_3.webp", "barracks_4.webp"], w: [302, 301, 301, 301], ground: 55 },
    ARCHERY: { label: "Archery Range", sprites: ["archery_1.webp", "archery_2.webp", "archery_3.webp", "archery_4.webp"], w: [302, 301, 301, 301], ground: 59 },
    SIEGE: { label: "Siege Workshop", sprites: ["siege_1.webp", "siege_2.webp", "siege_3.webp", "siege_4.webp"], w: [302, 301, 301, 301], ground: 57 },
    STABLES: { label: "Stables", sprites: ["stables_1.webp", "stables_2.webp", "stables_3.webp", "stables_4.webp"], w: [302, 301, 302, 302], ground: 57 },
    FARM: { label: "Farm", sprites: ["farm_1.webp", "farm_2.webp", "farm_3.webp", "farm_4.webp"], w: [242, 242, 241, 241], resource: "FOOD", ground: 45 },
    LUMBER: { label: "Sawmill", sprites: ["lumber_1.webp", "lumber_2.webp", "lumber_3.webp", "lumber_4.webp"], w: [242, 241, 241, 241], resource: "TIMBER", ground: 48 },
    QUARRY: { label: "Quarry", sprites: ["quarry_1.webp", "quarry_2.webp", "quarry_3.webp", "quarry_4.webp"], w: [241, 242, 242, 245], resource: "STONE", ground: 48 },
    // Painted by Gemini to match the map (part 85): Hall, Academy, Embassy, Mage Spire, Drill Grounds, Barracks, Archery, Siege, Stables, Forge, Storehouse, Field Hospital, Farm, Sawmill, Quarry, Gold Mine, Watchtower.
    DRILL: { label: "Drill Grounds", sprites: ["drill_1.webp", "drill_2.webp", "drill_3.webp", "drill_4.webp"], w: [242, 242, 242, 242], ground: 48 },
    ACADEMY: { label: "Academy", sprites: ["academy_1.webp", "academy_2.webp", "academy_3.webp", "academy_4.webp"], w: [302, 302, 302, 304], ground: 54 },
    WATCHTOWER: { label: "Watchtower", sprites: ["watchtower_1.webp", "watchtower_2.webp", "watchtower_3.webp", "watchtower_4.webp"], w: [302, 303, 303, 310], ground: 52 },
    HOSPITAL: { label: "Field Hospital", sprites: ["hospital_1.webp", "hospital_2.webp", "hospital_3.webp", "hospital_4.webp"], w: [241, 241, 241, 241], ground: 47 },
    // The south gatehouse painted into the map: a tap area.
    WALL: { label: "City Wall", at: [1022, 1670], box: [900, 1470, 245, 210] },
    FORGE: { label: "Blacksmith Forge", sprites: ["forge_1.webp", "forge_2.webp", "forge_3.webp", "forge_4.webp"], w: [302, 301, 301, 301], ground: 60 },
    STOREHOUSE: { label: "Storehouse", sprites: ["storehouse_1.webp", "storehouse_2.webp", "storehouse_3.webp", "storehouse_4.webp"], w: [302, 302, 301, 302], ground: 55 },
    MAGE_SPIRE: { label: "Mage Spire", sprites: ["spire_1.webp", "spire_2.webp", "spire_3.webp", "spire_4.webp"], w: [302, 302, 301, 305], ground: 54 },
    EMBASSY: { label: "Embassy", sprites: ["embassy_1.webp", "embassy_2.webp", "embassy_3.webp", "embassy_4.webp"], w: [302, 302, 303, 302], ground: 56 },
    MINT: { label: "Gold Mine", sprites: ["mint_1.webp", "mint_2.webp", "mint_3.webp", "mint_4.webp"], w: [242, 242, 242, 242], resource: "GOLD", ground: 48 },
    // Part 135: the Command Sanctum on the central plaza; built like a plot (an empty pad until level 1).
    SANCTUM: { label: "Command Sanctum", sprites: ["sanctum_1.webp", "sanctum_2.webp", "sanctum_3.webp", "sanctum_4.webp"], w: [347, 346, 347, 347],
               ground: 48, plot: { kind: "SANCTUM", n: 1 } }
  };

  // Extra plots 2-4 (part 75) share their first building's pictures.
  var PLOT_NAMES = { MINT: "Gold Mine", LUMBER: "Sawmill", FARM: "Farm", QUARRY: "Quarry", HOSPITAL: "Field Hospital", DRILL: "Drill Grounds" };
  var PLOT_UNLOCK = [0, 0, 10, 15, 20];
  Object.keys(PLOT_NAMES).forEach(function (kind) {
    var src = BUILDINGS[kind];
    for (var n = 2; n <= 4; n++) {
      BUILDINGS[kind + n] = { label: PLOT_NAMES[kind] + " " + n, sprites: src.sprites, w: src.w, ground: src.ground, plot: { kind: kind, n: n } };
    }
  });

  // Place everything: map pixels -> world pixels.
  function padOf(key) {
    var b = BUILDINGS[key];
    if (b.plot) return PADS[b.plot.kind][b.plot.n - 1];
    var p = PADS[key];
    return p && typeof p[0] === "number" ? p : p ? p[0] : null;
  }
  Object.keys(BUILDINGS).forEach(function (key) {
    var b = BUILDINGS[key], p = padOf(key);
    if (b.at) p = b.at;
    b.x = p[0] * SC;
    b.y = (p[1] + (b.at ? 0 : (b.ground || GROUND))) * SC;
    if (b.box) b.box = b.box.map(function (v) { return v * SC; });
  });

  // District banners, map pixels.
  var DISTRICTS = [["Gold Mines", 540, 200], ["Quarries", 270, 700], ["Sawmills", 1790, 840],
                   ["Field Camp", 290, 1610], ["Farmlands", 1050, 1780], ["Drill Yard", 1830, 1560]];
  var KEYS = Object.keys(BUILDINGS);
  var DOT = { FOOD: "#e8b04a", TIMBER: "#6fae5c", STONE: "#b8b6ae", GOLD: "#ffd95c" };

  var viewport = document.getElementById("viewport");
  var world = document.getElementById("world");
  var bg = document.getElementById("bg");
  var spriteLayer = document.getElementById("sprites");
  var fxLayer = document.getElementById("fx");
  var labelLayer = document.getElementById("labels");
  var loader = document.getElementById("loader");

  world.style.width = W + "px";
  world.style.height = H + "px";
  bg.style.width = W + "px";
  bg.style.height = H + "px";
  var edgefade = document.getElementById("edgefade");
  if (edgefade) { edgefade.style.width = W + "px"; edgefade.style.height = H + "px"; }


  // ------------------------------------------------------------------ bridge

  var dragged = false;
  function tapBuilding(key) {
    if (dragged) return;
    var b = BUILDINGS[key];
    if (b && b.plot && !plotBuilt(key)) { tapEmptyPlot(key); return; }
    if (menuKey === key) { hideMenu(); return; }
    showMenu(key);
  }
  function sendAction(key, action) {
    var bridge = window.CrownfallBridge;
    if (bridge && typeof bridge.onBuildingAction === "function") {
      bridge.onBuildingAction(String(key), String(action));
    } else if (bridge && typeof bridge.onBuildingTapped === "function") {
      bridge.onBuildingTapped(String(key));   // older app: just open the panel
    }
  }

  // ------------------------------------------------------------------ action bubbles
  // Tapping a building pops bubbles above it: Info, Upgrade, Speed Up, and Recruit for troop buildings.

  var ICONS = {
    // rolled parchment with a red wax seal
    INFO: '<svg viewBox="0 0 40 40"><path d="M9 6h20a3 3 0 0 1 3 3v22a3 3 0 0 1-3 3H11a3 3 0 0 1-3-3V9" fill="#efe0b8" stroke="#8a6a35" stroke-width="1.5"/>' +
          '<path d="M13 12h14M13 16h14M13 20h10" stroke="#9a7c4a" stroke-width="1.6"/><circle cx="26" cy="27" r="5" fill="#b3261e" stroke="#6e1410" stroke-width="1.2"/>' +
          '<path d="M24 25l4 4M28 25l-4 4" stroke="#e8a59c" stroke-width="1"/></svg>',
    // war hammer
    UPGRADE: '<svg viewBox="0 0 40 40"><rect x="17.5" y="15" width="5" height="21" rx="1.5" fill="#8a5a2b" stroke="#4a2e12" stroke-width="1"/>' +
             '<rect x="8" y="6" width="24" height="11" rx="2" fill="#c8ccd2" stroke="#5c6168" stroke-width="1.4"/><rect x="8" y="6" width="24" height="4" fill="#eef0f3"/></svg>',
    // lightning bolt
    SPEEDUP: '<svg viewBox="0 0 40 40"><path d="M23 3L9 22h9l-3 15 16-21h-9z" fill="#ffd34d" stroke="#8a5a00" stroke-width="1.5" stroke-linejoin="round"/></svg>',
    // three soldiers
    RECRUIT: '<svg viewBox="0 0 40 40"><g stroke="#2b1a0b" stroke-width="1">' +
             '<circle cx="11" cy="16" r="4" fill="#e7b98f"/><path d="M5 34c0-7 3-11 6-11s6 4 6 11z" fill="#5f6f8c"/><path d="M6 13h10l-1.5-4h-7z" fill="#3a2a18"/>' +
             '<circle cx="29" cy="16" r="4" fill="#e7b98f"/><path d="M23 34c0-7 3-11 6-11s6 4 6 11z" fill="#5f6f8c"/><path d="M24 13h10l-1.5-4h-7z" fill="#3a2a18"/>' +
             '<circle cx="20" cy="14" r="4.6" fill="#f0c49a"/><path d="M13 36c0-8 3.5-12 7-12s7 4 7 12z" fill="#2f5aa8"/><path d="M14 11h12l-2-5h-8z" fill="#2a1d10"/></g></svg>'
  };
  ICONS.REPORTS = '<svg viewBox="0 0 40 40"><g transform="rotate(-35 20 20)">' +
    '<rect x="3" y="16" width="12" height="8" rx="1.5" fill="#8a5a2b" stroke="#3a210c" stroke-width="1.2"/>' +
    '<rect x="14" y="14.5" width="12" height="11" rx="1.5" fill="#c99a3d" stroke="#3a210c" stroke-width="1.2"/>' +
    '<rect x="25" y="13" width="11" height="14" rx="2" fill="#e6c25a" stroke="#3a210c" stroke-width="1.2"/>' +
    '<ellipse cx="36" cy="20" rx="1.8" ry="6" fill="#9fd7ff" stroke="#3a210c" stroke-width="1"/></g></svg>';
  ICONS.RESEARCH = '<svg viewBox="0 0 40 40"><path d="M6 9c5-2 10-2 14 1v24c-4-3-9-3-14-1z" fill="#6b2a2a" stroke="#2b0f0f" stroke-width="1.2"/>' +
    '<path d="M34 9c-5-2-10-2-14 1v24c4-3 9-3 14-1z" fill="#7d3232" stroke="#2b0f0f" stroke-width="1.2"/>' +
    '<path d="M8 11c4-1.5 8-1.5 11 .8v20c-3-2-7-2.3-11-1z" fill="#f2e3bf"/><path d="M32 11c-4-1.5-8-1.5-11 .8v20c3-2 7-2.3 11-1z" fill="#efdcb0"/>' +
    '<path d="M11 16h6M11 20h6M23 16h6M23 20h6" stroke="#9a7c4a" stroke-width="1.2"/><circle cx="31" cy="7" r="3.5" fill="#ffd34d" stroke="#8a5a00"/></svg>';
  ICONS.HEAL = '<svg viewBox="0 0 40 40"><path d="M6 30 L20 8 L34 30 Z" fill="#e8dcc0" stroke="#5a3a1a" stroke-width="1.4" stroke-linejoin="round"/>' +
    '<path d="M20 8 L20 30" stroke="#5a3a1a" stroke-width="1"/><path d="M15 30 L20 20 L25 30 Z" fill="#6b4422"/>' +
    '<rect x="25" y="5" width="12" height="12" rx="2.5" fill="#fff" stroke="#8a1c1c" stroke-width="1"/>' +
    '<path d="M31 7.5v7M27.5 11h7" stroke="#d22a2a" stroke-width="2.6" stroke-linecap="round"/></svg>';
  // an anvil and hammer (the Blacksmith Forge opens the Armory)
  ICONS.FORGE = '<svg viewBox="0 0 40 40"><path d="M6 17h24c0 4-3 6-7 6h-2v4h5v5H10v-5h5v-4h-2c-4 0-7-2-7-6z" fill="#6f7680" stroke="#25292e" stroke-width="1.3" stroke-linejoin="round"/>' +
    '<path d="M30 17h5c-1 2.5-3 3.5-5 3.5z" fill="#565c64" stroke="#25292e" stroke-width="1.1"/>' +
    '<g transform="rotate(-35 24 9)"><rect x="17" y="5" width="13" height="6" rx="1.2" fill="#9aa2ab" stroke="#25292e" stroke-width="1.2"/>' +
    '<rect x="22.3" y="11" width="2.6" height="11" rx="1" fill="#8a5a2b" stroke="#3a210c" stroke-width="1"/></g>' +
    '<circle cx="11" cy="12" r="1.4" fill="#ffb347"/><circle cx="8" cy="9" r="1" fill="#ffd34d"/></svg>';
  // a knight's helm (Keep: Heroes)
  ICONS.HEROES = '<svg viewBox="0 0 40 40"><path d="M9 30V17c0-7 5-12 11-12s11 5 11 12v13l-4 3H13z" fill="#b8c0c9" stroke="#2b3036" stroke-width="1.4" stroke-linejoin="round"/>' +
    '<path d="M12 19h16v4H12z" fill="#2b3036"/><path d="M20 5v25" stroke="#7d868f" stroke-width="1.4"/>' +
    '<path d="M20 5c3-4 8-4 10-1-3 0-6 1-8 4z" fill="#c0392b" stroke="#6b1a12" stroke-width="1"/></svg>';
  // a small castle with a swirl of colour (Keep: Decorate, part 142)
  ICONS.DECORATE = '<svg viewBox="0 0 40 40"><path d="M9 33V18h4v-4h4v4h6v-4h4v4h4v15z" fill="#d9c79a" stroke="#4a3a1a" stroke-width="1.4" stroke-linejoin="round"/>' +
    '<path d="M17 33v-7a3 3 0 016 0v7z" fill="#4a3a1a"/><path d="M20 4l7 6H13z" fill="#7a4ab8" stroke="#3a1e5a" stroke-width="1.2"/>' +
    '<circle cx="31" cy="9" r="3" fill="#e0603a"/><circle cx="35" cy="15" r="2" fill="#3fbf7f"/><circle cx="8" cy="10" r="2.2" fill="#5ab4e0"/></svg>';
  // a gold crown on a crimson shield (Keep: Admin, part 143)
  ICONS.ADMIN = '<svg viewBox="0 0 40 40"><path d="M8 7h24v13c0 8-6 12-12 14C14 32 8 28 8 20z" fill="#7a1a1a" stroke="#3a0a0a" stroke-width="1.4"/>' +
    '<path d="M12 22l2-9 4 5 2-7 2 7 4-5 2 9z" fill="#f2c14e" stroke="#6a4a0a" stroke-width="1.2" stroke-linejoin="round"/><path d="M12 24h16" stroke="#f2c14e" stroke-width="2"/></svg>';
  ICONS.EMBASSY = '<svg viewBox="0 0 40 40"><path d="M5 16l8-5 7 4 7-4 8 5-6 9-9 6-9-6z" fill="#e7b98f" stroke="#5a3a1a" stroke-width="1.3" stroke-linejoin="round"/>' +
    '<path d="M13 11l7 8 7-8" fill="none" stroke="#5a3a1a" stroke-width="1.2"/><path d="M4 15l4 9M36 15l-4 9" stroke="#2f5aa8" stroke-width="3.5" stroke-linecap="round"/></svg>';
  ICONS.HELP = ICONS.EMBASSY;
  ICONS.SANCTUM = '<svg viewBox="0 0 40 40"><path d="M8 30l3-14 6 6 3-12 3 12 6-6 3 14z" fill="#ffd54f" stroke="#6b4a10" stroke-width="1.4" stroke-linejoin="round"/>' +
    '<circle cx="20" cy="9" r="3" fill="#b388ff" stroke="#3a2470" stroke-width="1.2"/></svg>';
  // a war banner (Drill Grounds: Troop Details)
  ICONS.TROOPS = '<svg viewBox="0 0 40 40"><rect x="9" y="4" width="3" height="33" rx="1" fill="#7a5a34" stroke="#2a1c10"/>' +
    '<path d="M12 6c7-2 12 2 22 0v15c-10 2-15-2-22 0z" fill="#b42222" stroke="#3a0808" stroke-width="1.2"/>' +
    '<path d="M18 9l9 9M27 9l-9 9" stroke="#f0cf6a" stroke-width="2.4" stroke-linecap="round"/><circle cx="10.5" cy="4" r="2.2" fill="#e8c25a"/></svg>';
  // two helmeted soldiers and a green plus (Embassy: reinforcements)
  ICONS.EMBASSY = '<svg viewBox="0 0 40 40">' +
    '<g transform="translate(-3 3)"><path d="M10 28c0-6 3-9 7-9s7 3 7 9z" fill="#2f5aa8" stroke="#16264a" stroke-width="1.1"/>' +
    '<path d="M10 17c0-5 3-8 7-8s7 3 7 8v3H10z" fill="#c9d1da" stroke="#2b3036" stroke-width="1.2" stroke-linejoin="round"/>' +
    '<path d="M12 17h10v2H12z" fill="#2b3036"/><path d="M17 9c0-3 3-5 6-4-2 1-3 2-4 5z" fill="#3a74d0" stroke="#16264a" stroke-width=".8"/></g>' +
    '<g transform="translate(9 0)"><path d="M10 28c0-6 3-9 7-9s7 3 7 9z" fill="#3a6cc4" stroke="#16264a" stroke-width="1.1"/>' +
    '<path d="M10 17c0-5 3-8 7-8s7 3 7 8v3H10z" fill="#dde3ea" stroke="#2b3036" stroke-width="1.2" stroke-linejoin="round"/>' +
    '<path d="M12 17h10v2H12z" fill="#2b3036"/><path d="M17 9c0-3 3-5 6-4-2 1-3 2-4 5z" fill="#4f8ae6" stroke="#16264a" stroke-width=".8"/></g>' +
    '<path d="M29 24v12M23 30h12" stroke="#1f6b2a" stroke-width="6" stroke-linecap="round"/>' +
    '<path d="M29 24v12M23 30h12" stroke="#43c95a" stroke-width="3.6" stroke-linecap="round"/></svg>';
  // a treasure chest (alliance chests)
  ICONS.CHESTS = '<svg viewBox="0 0 40 40"><path d="M6 17c0-6 6-9 14-9s14 3 14 9z" fill="#a0612b" stroke="#3a210c" stroke-width="1.3"/>' +
    '<rect x="6" y="17" width="28" height="15" rx="2" fill="#8a5a2b" stroke="#3a210c" stroke-width="1.3"/>' +
    '<path d="M6 21h28" stroke="#e6c25a" stroke-width="2"/><rect x="17" y="18" width="6" height="7" rx="1" fill="#ffd34d" stroke="#8a5a00"/></svg>';
  // spikes (Wall: traps)
  ICONS.TRAPS = '<svg viewBox="0 0 40 40"><path d="M4 33h32" stroke="#3a2a18" stroke-width="3"/>' +
    '<path d="M7 33l4-20 4 20M15 33l5-25 5 25M25 33l4-20 4 20" fill="#9aa2ab" stroke="#25292e" stroke-width="1.3" stroke-linejoin="round"/></svg>';
  // part 229: balance scales (Exchange) and a packed crate (Quartermaster Crates)
  ICONS.EXCHANGE = '<svg viewBox="0 0 40 40"><path d="M20 6v26M12 34h16" stroke="#5a3a1a" stroke-width="2.4" stroke-linecap="round"/>' +
    '<path d="M7 12h26" stroke="#c9a43a" stroke-width="2.4" stroke-linecap="round"/><circle cx="20" cy="7" r="2.6" fill="#ffd54f" stroke="#6b4a10"/>' +
    '<path d="M7 12l-5 10h10z M33 12l-5 10h10z" fill="none" stroke="#6b4a10" stroke-width="1.2"/>' +
    '<path d="M1.5 22a5.5 3 0 0 0 11 0z M27.5 22a5.5 3 0 0 0 11 0z" fill="#ffd54f" stroke="#6b4a10" stroke-width="1.2"/></svg>';
  ICONS.CRATES = '<svg viewBox="0 0 40 40"><path d="M5 13l15-7 15 7-15 7z" fill="#c8924a" stroke="#4a2c10" stroke-width="1.3" stroke-linejoin="round"/>' +
    '<path d="M5 13v15l15 8V20z" fill="#a0612b" stroke="#4a2c10" stroke-width="1.3" stroke-linejoin="round"/>' +
    '<path d="M35 13v15l-15 8V20z" fill="#8a4f20" stroke="#4a2c10" stroke-width="1.3" stroke-linejoin="round"/>' +
    '<path d="M12 9.5l15 7v6" fill="none" stroke="#e8d28a" stroke-width="2"/></svg>';
  ICONS.ASKHELP_BUILD = ICONS.ASKHELP_BUILD2 = ICONS.ASKHELP_RESEARCH = ICONS.HELP;   // issue #198
  var lastData = {};
  var stateSeen = false;   // the first update only sets things up; bursts play on later changes
  var menuKey = null;
  var menuAnchor = null, menuEl = null;

  function menuButtons(key) {
    var d = lastData[key] || {};
    var list = [{ action: "INFO", label: "Info", cls: "blue" }];
    list.push({ action: "UPGRADE", label: d.isUpgrading ? "Upgrading" : "Upgrade", cls: d.canUpgrade && !d.isUpgrading ? "green" : "", off: !!d.isUpgrading });
    var busy = d.isUpgrading || d.isTraining || d.isResearching || d.isHealing;
    if (busy) list.push({ action: "SPEEDUP", label: "Speed Up", cls: "" });   // only while a timer runs here
    if (typeof d.taskAction === "string" && d.taskAction.indexOf("ASKHELP") === 0)   // issue #198: ask the alliance from the menu too
      list.push({ action: d.taskAction, label: "Ask Help", cls: "green" });
    if (d.trains) list.push({ action: "RECRUIT", label: d.isTraining ? "Training" : "Recruit", cls: "red" });
    if (d.scouts) list.push({ action: "REPORTS", label: "Reports", cls: "" });
    if (d.heals) list.push({ action: "HEAL", label: d.isHealing ? "Healing" : "Heal", cls: "red" });
    if (d.researches) list.push({ action: "RESEARCH", label: d.isResearching ? "Researching" : "Research", cls: "" });
    if (d.forges) list.push({ action: "FORGE", label: "Forge", cls: "red" });
    if (d.heroes) list.push({ action: "HEROES", label: "Heroes", cls: "" });
    if (d.heroes) list.push({ action: "DECORATE", label: "Decorate", cls: "" });   // part 142: the castle only
    if (d.admin) list.push({ action: "ADMIN", label: "Admin", cls: "red" });   // part 143: admin castles only
    if (d.embassy) list.push({ action: "EMBASSY", label: "Reinforce", cls: "" });
    if (d.embassyHelp) list.push({ action: "HELP", label: d.helps > 0 ? "Help (" + d.helps + ")" : "Help", cls: d.helps > 0 ? "green" : "" });
    if (d.allianceHall) list.push({ action: "HELP", label: d.helps > 0 ? "Help (" + d.helps + ")" : "Help", cls: d.helps > 0 ? "green" : "" });
    if (d.chests > 0) list.push({ action: "CHESTS", label: "Gifts (" + d.chests + ")", cls: "green" });
    if (d.traps) list.push({ action: "TRAPS", label: "Traps", cls: "red" });
    if (d.storehouse) list.push({ action: "EXCHANGE", label: "Exchange", cls: "green" });   // part 229: Storehouse Exchange
    if (d.storehouse) list.push({ action: "CRATES", label: "Crates", cls: "" });
    if (/^DRILL\d?$/.test(key)) list.push({ action: "TROOPS", label: "Troops", cls: "" });
    if (d.sanctum) list.push({ action: "SANCTUM", label: "Skills", cls: "green" });   // part 135
    return list;
  }

  function renderMenu() {
    if (!menuEl || !menuKey) return;
    var key = menuKey;
    menuEl.innerHTML = "";
    var list = menuButtons(key), mid = (list.length - 1) / 2;
    list.forEach(function (bt, i) { bt.dip = Math.round((mid - Math.abs(i - mid)) * 14); });   // gentle arc, lowest in the middle
    list.forEach(function (bt) {
      var el = document.createElement("div");
      el.className = "action-btn " + (bt.cls || "") + (bt.off ? " off" : "");
      el.dataset.action = bt.action;
      var badge = bt.action === "UPGRADE" && !bt.off ? '<div class="badge up">&#8679;</div>'
                : bt.action === "RECRUIT" ? '<div class="badge plus">+</div>' : '';
      el.innerHTML = '<div class="orb">' + ICONS[bt.action] + badge + '</div><div class="cap">' + bt.label + '</div>';
      el.style.marginTop = bt.dip + "px";
      el.addEventListener("click", function (ev) {
        ev.stopPropagation();
        if (dragged || bt.off) return;
        hideMenu();
        sendAction(key, bt.action);
      });
      menuEl.appendChild(el);
    });
    placeTutorial();
  }

  function showMenu(key) {
    var b = BUILDINGS[key], n = nodes[key];
    if (!b || !n) return;
    if (!menuAnchor) {
      menuAnchor = document.createElement("div");
      menuAnchor.className = "anchor";
      labelLayer.appendChild(menuAnchor);
      menuEl = document.createElement("div");
      menuEl.className = "action-menu";
      menuAnchor.appendChild(menuEl);
      scaledEls.push({ el: menuEl, base: "translate(-50%, 0)", origin: "50% 0" });
    }
    if (menuKey && nodes[menuKey]) (nodes[menuKey].sprite || nodes[menuKey].hit).classList.remove("selected");
    menuKey = key;
    // the bubbles open just below the building, over its name label
    menuAnchor.style.left = b.x + "px";
    menuAnchor.style.top = (b.y - 6) + "px";
    menuAnchor.style.display = "block";
    (n.sprite || n.hit).classList.add("selected");
    KEYS.forEach(function (k) { if (nodes[k] && nodes[k].pill) nodes[k].pill.classList.toggle("menu-open", k === key); });
    renderMenu();
    applyCam();
    keepInView(key);
  }

  function hideMenu() {
    if (menuKey && nodes[menuKey]) (nodes[menuKey].sprite || nodes[menuKey].hit).classList.remove("selected");
    menuKey = null;
    KEYS.forEach(function (k) { if (nodes[k] && nodes[k].pill) nodes[k].pill.classList.remove("menu-open"); });
    if (menuAnchor) menuAnchor.style.display = "none";
    placeTutorial();
  }
  function tapHarvest(res) {
    if (dragged) return;
    if (window.CrownfallBridge && typeof window.CrownfallBridge.onHarvestTapped === "function") {
      window.CrownfallBridge.onHarvestTapped(String(res));
    }
  }

  // ------------------------------------------------------------------ buildings

  var nodes = {};
  var scaledEls = []; // labels that keep a constant on-screen size

  function anchorAt(x, y) {
    var a = document.createElement("div");
    a.className = "anchor";
    a.style.left = x + "px";
    a.style.top = y + "px";
    labelLayer.appendChild(a);
    return a;
  }

  // Issue #178: building pictures are rectangles with see-through corners that overlap their
  // neighbours (Academy / Archery Range / Mage Spire). A tap goes to the building whose painted
  // pixels are under the finger; if none, to the one whose base is closest.
  var alphaCache = {};
  function alphaOf(img) {
    var src = img.currentSrc || img.src;
    if (!src || !img.naturalWidth) return null;
    if (alphaCache[src] !== undefined) return alphaCache[src];
    var a = null;
    try {
      var w = Math.min(160, img.naturalWidth), h = Math.max(1, Math.round(w * img.naturalHeight / img.naturalWidth));
      var c = document.createElement("canvas");
      c.width = w; c.height = h;
      var g = c.getContext("2d");
      g.drawImage(img, 0, 0, w, h);
      var d = g.getImageData(0, 0, w, h).data, m = new Uint8Array(w * h);
      for (var i = 0; i < m.length; i++) m[i] = d[i * 4 + 3];
      a = { w: w, h: h, m: m };
    } catch (e) { a = null; }
    alphaCache[src] = a;
    return a;
  }
  function solidAt(n, r, x, y) {
    var a = alphaOf(n.img);
    if (!a) return true;   // can't read the picture: count the whole box
    var u = Math.floor((x - r.left) / r.width * a.w), v = Math.floor((y - r.top) / r.height * a.h);
    // a little slack: any solid pixel within 1 cell counts
    for (var dy = -1; dy <= 1; dy++) for (var dx = -1; dx <= 1; dx++) {
      var uu = u + dx, vv = v + dy;
      if (uu >= 0 && vv >= 0 && uu < a.w && vv < a.h && a.m[vv * a.w + uu] > 40) return true;
    }
    return false;
  }
  function pickAt(x, y) {
    var solid = null, near = null, nearD = Infinity;
    KEYS.forEach(function (k) {
      var n = nodes[k];
      if (!n || !n.sprite || n.sprite.style.display === "none") return;
      var r = n.sprite.getBoundingClientRect();
      if (!r.width || x < r.left || x > r.right || y < r.top || y > r.bottom) return;
      var by = r.bottom;   // the building's base on screen
      if (solidAt(n, r, x, y)) {
        if (!solid || by > solid.by) solid = { k: k, by: by };   // the one in front wins
      } else {
        var d = Math.hypot(x - (r.left + r.width / 2), y - by);
        if (d < nearD) { nearD = d; near = k; }
      }
    });
    return solid ? solid.k : near;
  }

  KEYS.forEach(function (key) {
    var b = BUILDINGS[key];
    var node = { key: key, stage: 0, sprite: null, img: null, hit: null };

    if (b.sprites) {
      var sp = document.createElement("div");
      sp.className = "sprite" + (b.tint ? " " + b.tint : "");
      var img = document.createElement("img");
      img.alt = "";
      img.draggable = false;
      sp.appendChild(img);
      sp.addEventListener("click", function (ev) { ev.stopPropagation(); tapBuilding(pickAt(ev.clientX, ev.clientY) || key); });
      spriteLayer.appendChild(sp);
      node.sprite = sp;
      node.img = img;
    } else {
      var hit = document.createElement("div");
      hit.className = "hit";
      var hb = b.box || [b.x - b.r, b.y - b.r * 1.3, b.r * 2, b.r * 1.6];
      hit.style.left = hb[0] + "px";
      hit.style.top = hb[1] + "px";
      hit.style.width = hb[2] + "px";
      hit.style.height = hb[3] + "px";
      if (b.box) hit.style.borderRadius = "18px";
      hit.addEventListener("click", function (ev) { ev.stopPropagation(); tapBuilding(key); });
      spriteLayer.appendChild(hit);
      node.hit = hit;
    }

    // name pill under the building
    var pa = anchorAt(b.x, b.y + 4);
    var pill = document.createElement("div");
    pill.className = "building-pill";
    var nm = document.createElement("span"); nm.className = "pill-name"; nm.textContent = b.label;
    var lv = document.createElement("span"); lv.className = "pill-level"; lv.textContent = "Lv.1";
    var up = document.createElement("span"); up.className = "pill-up-arrow"; up.textContent = "↑"; up.style.display = "none";
    var bd = document.createElement("span"); bd.className = "pill-build-icon"; bd.textContent = "⚒"; bd.style.display = "none";
    pill.appendChild(nm); pill.appendChild(lv); pill.appendChild(up); pill.appendChild(bd);
    pill.addEventListener("click", function (ev) { ev.stopPropagation(); tapBuilding(key); });
    pa.appendChild(pill);
    scaledEls.push({ el: pill, base: "translate(-50%, 0)", origin: "50% 0" });
    node.pill = pill; node.levelSpan = lv; node.upSpan = up; node.buildSpan = bd;

    // floating task bubble over the building ("Healing… 337" with a countdown)
    var topY = b.box ? b.box[1] : b.y - (b.w ? b.w[0] * 0.78 : 140);
    var ta = anchorAt(b.x, topY);
    var task = document.createElement("div");
    task.className = "task-bubble";
    task.style.display = "none";
    task.innerHTML = '<div class="task-icon"></div><div class="task-body"><div class="task-text"></div><div class="task-time"></div></div>';
    task.addEventListener("click", function (ev) {
      ev.stopPropagation();
      var d = lastData[key] || {};
      if (!dragged && d.taskAction) sendAction(key, d.taskAction);
    });
    ta.appendChild(task);
    scaledEls.push({ el: task, base: "translate(-50%, -100%)", origin: "50% 100%" });
    node.task = task;
    node.taskIcon = task.querySelector(".task-icon");
    node.taskText = task.querySelector(".task-text");
    node.taskTime = task.querySelector(".task-time");

    // resources bank themselves now, so no ready-to-collect bubbles
    if (b.plot) {
      var pa2 = anchorAt(b.x, b.y - 10);
      var pad = document.createElement("div");
      pad.className = "plot-pad locked";
      pad.innerHTML = '<div class="seal"></div><div class="cap"></div>';
      pad.addEventListener("click", function (ev) { ev.stopPropagation(); tapBuilding(key); });
      pa2.appendChild(pad);
      scaledEls.push({ el: pad, base: "translate(-50%, -100%)", origin: "50% 100%" });
      node.pad = pad;
      node.padSeal = pad.querySelector(".seal");
      node.padCap = pad.querySelector(".cap");
      if (node.sprite) node.sprite.style.display = "none";
      pill.style.display = "none";
    }
    nodes[key] = node;
  });

  // ------------------------------------------------------------------ the Drill Yard flag
  // A war banner on the parade ground between the Drill Grounds: tap it for Troop Details.
  (function () {
    var FX = 1830 * SC, FY = 1715 * SC, FW = 140, FH = 291;   // world px: centre of the stone base, size (art 300x624)
    var el = document.createElement("div");
    el.className = "sprite drill-flag";
    el.style.left = (FX - FW / 2) + "px";
    el.style.top = (FY - FH) + "px";
    el.style.width = FW + "px";
    el.style.height = FH + "px";
    el.innerHTML = '<img alt="" draggable="false" src="' + ASSET + 'drill_flag.webp">';
    el.addEventListener("click", function (ev) { ev.stopPropagation(); if (!dragged) { hideMenu(); sendAction("DRILL", "TROOPS"); } });
    spriteLayer.appendChild(el);
    var fa = anchorAt(FX, FY + 6);
    var pill = document.createElement("div");
    pill.className = "building-pill";
    pill.innerHTML = '<span class="pill-name">Troop Details</span>';
    pill.addEventListener("click", function (ev) { ev.stopPropagation(); if (!dragged) { hideMenu(); sendAction("DRILL", "TROOPS"); } });
    fa.appendChild(pill);
    scaledEls.push({ el: pill, base: "translate(-50%, 0)", origin: "50% 0" });
  })();

  // ------------------------------------------------------------------ the Statue of Oath (part 220)
  // Outside the main gate, by the road: tap it for the Strategy Center, the guide to how the game works.
  (function () {
    var SX = 1160 * SC, SY = 1705 * SC, SW = 120, SH = 240;   // world px: centre of the base, size
    function open(ev) {
      ev.stopPropagation();
      if (dragged) return;
      hideMenu();
      var br = window.CrownfallBridge;
      if (br && typeof br.onStatueTapped === "function") br.onStatueTapped();
    }
    var el = document.createElement("div");
    el.className = "sprite oath-statue";
    el.style.left = (SX - SW / 2) + "px";
    el.style.top = (SY - SH) + "px";
    el.style.width = SW + "px";
    el.style.height = SH + "px";
    // painted art when it ships (painted/statue.webp); until then the drawn statue
    var img = new Image();
    img.onload = function () { el.innerHTML = ""; img.draggable = false; img.alt = ""; el.appendChild(img); };
    img.src = ASSET + "statue.webp";
    el.innerHTML = '<svg viewBox="0 0 120 240" xmlns="http://www.w3.org/2000/svg"><defs><linearGradient id="oS" x1="0" x2="1"><stop offset="0" stop-color="#6b6660"/><stop offset=".55" stop-color="#3b3834"/><stop offset="1" stop-color="#1f1d1b"/></linearGradient><linearGradient id="oG" x1="0" x2="1"><stop offset="0" stop-color="#ffe9a8"/><stop offset=".5" stop-color="#d9a640"/><stop offset="1" stop-color="#7a5418"/></linearGradient><radialGradient id="oR"><stop offset="0" stop-color="#ffd36a"/><stop offset=".45" stop-color="#ff8a1e" stop-opacity=".85"/><stop offset="1" stop-color="#ff5a00" stop-opacity="0"/></radialGradient></defs><path d="M10 212 L60 187 L110 212 L60 237Z" fill="#2a2725"/><path d="M10 212 L60 237 L60 240 L10 215Z" fill="#191716"/><path d="M110 212 L60 237 L60 240 L110 215Z" fill="#100f0e"/><path d="M22 200 L60 181 L98 200 L60 219Z" fill="#4a4641"/><path d="M22 200 L60 219 L60 226 L22 207Z" fill="#2e2b28"/><path d="M98 200 L60 219 L60 226 L98 207Z" fill="#1d1b19"/><path d="M36 198 L36 150 L60 140 L84 150 L84 198 L60 210Z" fill="url(#oS)"/><path d="M36 150 L60 140 L84 150 L60 160Z" fill="#7d776f"/><circle cx="60" cy="180" r="13" fill="url(#oR)"/><path d="M60 170 L66 180 L60 190 L54 180Z" fill="#ffcf5a"/><path d="M44 150 C44 120 50 98 60 92 C70 98 76 120 76 150 Z" fill="url(#oS)"/><path d="M50 150 C52 128 55 108 60 100 C61 120 60 138 58 150Z" fill="#57524c" opacity=".7"/><circle cx="60" cy="84" r="9" fill="#5a5550"/><path d="M51 82 C53 74 67 74 69 82 L66 80 L60 76 L54 80Z" fill="url(#oG)"/><path d="M69 100 L80 60" stroke="#4a4642" stroke-width="5" stroke-linecap="round"/><path d="M79 62 L92 8 L95 9 L84 63Z" fill="url(#oG)"/><path d="M74 62 L90 66" stroke="url(#oG)" stroke-width="4" stroke-linecap="round"/><circle cx="93" cy="10" r="10" fill="url(#oR)" opacity=".8"/></svg>';
    el.addEventListener("click", open);
    spriteLayer.appendChild(el);
    var sa = anchorAt(SX, SY + 6);
    var pill = document.createElement("div");
    pill.className = "building-pill";
    pill.innerHTML = '<span class="pill-name">Statue of Oath</span>';
    pill.addEventListener("click", open);
    sa.appendChild(pill);
    scaledEls.push({ el: pill, base: "translate(-50%, 0)", origin: "50% 0" });
  })();

  // ------------------------------------------------------------------ living citadel (part 221)
  // Effects worked out from the painting itself (tools/art/city_fx.py): lava that flows and glows, a shimmering
  // river, flickering torches and braziers with rising sparks, smoke from the craters, drifting ash and slow cloud
  // shadows. One canvas over the painting, below the buildings, at a third of the map's size (glows are soft);
  // 30 frames a second, paused while the app is in the background.
  (function () {
    var R = 1024;                          // canvas pixels across (the map is W world px)
    var K = R / MAP;                       // canvas px per map px
    var cv = document.createElement("canvas");
    cv.width = R; cv.height = R;
    cv.style.cssText = "position:absolute;left:0;top:0;pointer-events:none;width:" + W + "px;height:" + H + "px";
    world.insertBefore(cv, spriteLayer);
    var ctx = cv.getContext("2d");
    var lavaImg = null, waterImg = null, fires = [], smokeSrc = [];
    var flow = document.createElement("canvas"); flow.width = 512; flow.height = 512;
    var fctx = flow.getContext("2d");
    function load(name, cb) { var i = new Image(); i.onload = function () { cb(i); }; i.src = ASSET + name; }
    load("fx_lava.webp", function (i) { lavaImg = i; });
    load("fx_water.webp", function (i) { waterImg = i; });
    try {
      fetch(ASSET + "fx.json").then(function (r) { return r.json(); }).then(function (d) {
        var sx = MAP / (d.size ? d.size[0] : MAP);
        fires = (d.fires || []).map(function (f, i) {
          return { x: f[0] * sx, y: f[1] * sx, r: Math.min(46, 10 + Math.sqrt(f[2]) * 1.1), ph: i * 1.7 };
        });
        smokeSrc = (d.smoke || []).map(function (p) { return { x: p[0] * sx, y: p[1] * sx }; });
      }).catch(function () {});
    } catch (e) {}

    // particles: sparks from fires, smoke puffs, drifting ash
    var sparks = [], puffs = [], ash = [];
    for (var i = 0; i < 46; i++) ash.push({ x: Math.random() * MAP * 0.5, y: Math.random() * MAP * 0.35, s: 0.6 + Math.random() * 1.4, ph: Math.random() * 6.3 });
    var clouds = [];
    for (var c = 0; c < 4; c++) clouds.push({ x: Math.random() * MAP, y: Math.random() * MAP, r: 380 + Math.random() * 300, v: 6 + Math.random() * 6 });

    function stripes(t, angle, spacing, speed, color, width) {
      // bands of light moving across the 512 flow canvas
      fctx.save();
      fctx.translate(256, 256); fctx.rotate(angle); fctx.translate(-512, -512);
      var off = (t * speed) % spacing;
      for (var x = -spacing; x < 1024 + spacing; x += spacing) {
        var g = fctx.createLinearGradient(x + off, 0, x + off + width, 0);
        g.addColorStop(0, "rgba(0,0,0,0)"); g.addColorStop(0.5, color); g.addColorStop(1, "rgba(0,0,0,0)");
        fctx.fillStyle = g; fctx.fillRect(x + off, 0, width, 1024);
      }
      fctx.restore();
    }
    function masked(mask, t, angle, spacing, speed, color, width, alpha, op) {
      fctx.globalCompositeOperation = "source-over";
      fctx.clearRect(0, 0, 512, 512);
      stripes(t, angle, spacing, speed, color, width);
      fctx.globalCompositeOperation = "destination-in";
      fctx.drawImage(mask, 0, 0, 512, 512);
      ctx.globalCompositeOperation = op; ctx.globalAlpha = alpha;
      ctx.drawImage(flow, 0, 0, R, R);
    }

    var last = 0, start = performance.now();
    function frame(now) {
      requestAnimationFrame(frame);
      if (document.hidden || now - last < 33) return;
      var dt = Math.min(0.1, (now - (last || now)) / 1000); last = now;
      var t = (now - start) / 1000;
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      ctx.globalCompositeOperation = "source-over"; ctx.globalAlpha = 1;
      ctx.clearRect(0, 0, R, R);

      // cloud shadows drifting across the valley
      clouds.forEach(function (cl) {
        cl.x += cl.v * dt; cl.y += cl.v * 0.35 * dt;
        if (cl.x - cl.r > MAP) { cl.x = -cl.r; cl.y = Math.random() * MAP; }
        if (cl.y - cl.r > MAP) cl.y = -cl.r;
        var g = ctx.createRadialGradient(cl.x * K, cl.y * K, 0, cl.x * K, cl.y * K, cl.r * K);
        g.addColorStop(0, "rgba(8,10,16,0.16)"); g.addColorStop(1, "rgba(8,10,16,0)");
        ctx.fillStyle = g; ctx.fillRect((cl.x - cl.r) * K, (cl.y - cl.r) * K, cl.r * 2 * K, cl.r * 2 * K);
      });

      // lava: a slow pulse plus bright bands flowing down the channels
      if (lavaImg) {
        ctx.globalCompositeOperation = "lighter";
        ctx.globalAlpha = 0.18 + 0.1 * Math.sin(t * 1.3);
        ctx.drawImage(lavaImg, 0, 0, R, R);
        masked(lavaImg, t, 0.55, 90, 22, "rgba(255,190,80,0.95)", 46, 0.55, "lighter");
      }
      // water: soft glints sliding along the river
      // (part 244: brighter, with a second set of ripples crossing the first so the water visibly moves)
      if (waterImg) {
        masked(waterImg, t, -0.9, 60, 16, "rgba(220,240,255,0.95)", 22, 0.5 + 0.08 * Math.sin(t * 0.9), "lighter");
        masked(waterImg, t, 0.5, 38, -9, "rgba(190,225,255,0.9)", 12, 0.26, "lighter");
      }

      // torches and braziers: flickering glow, sparks rising
      ctx.globalCompositeOperation = "lighter";
      fires.forEach(function (f) {
        var fl = 0.75 + 0.15 * Math.sin(t * 9 + f.ph) + 0.1 * Math.sin(t * 23 + f.ph * 2.3);
        var rr = Math.min(f.r, 30) * 2.1 * fl * K;
        var g = ctx.createRadialGradient(f.x * K, f.y * K, 0, f.x * K, f.y * K, rr);
        g.addColorStop(0, "rgba(255,170,70,0.42)"); g.addColorStop(0.4, "rgba(255,110,30,0.18)"); g.addColorStop(1, "rgba(255,80,0,0)");
        ctx.globalAlpha = 1; ctx.fillStyle = g; ctx.fillRect(f.x * K - rr, f.y * K - rr, rr * 2, rr * 2);
        if (Math.random() < dt * 1.6 && sparks.length < 160) sparks.push({ x: f.x, y: f.y - 6, vx: (Math.random() - 0.5) * 14, vy: -30 - Math.random() * 30, life: 1.2 + Math.random() });
      });
      for (var i = sparks.length - 1; i >= 0; i--) {
        var p = sparks[i]; p.life -= dt; if (p.life <= 0) { sparks.splice(i, 1); continue; }
        p.x += p.vx * dt + Math.sin(t * 3 + i) * 0.3; p.y += p.vy * dt;
        ctx.globalAlpha = Math.min(1, p.life); ctx.fillStyle = "#ffcf6a";
        ctx.fillRect(p.x * K, p.y * K, 1.4, 1.4);
      }

      // smoke rising from the craters
      ctx.globalCompositeOperation = "source-over";
      smokeSrc.forEach(function (sm) {
        if (Math.random() < dt * 1.8 && puffs.length < 60) puffs.push({ x: sm.x + (Math.random() - 0.5) * 20, y: sm.y, r: 14, life: 7 + Math.random() * 3, max: 10 });
      });
      for (var j = puffs.length - 1; j >= 0; j--) {
        var q = puffs[j]; q.life -= dt; if (q.life <= 0) { puffs.splice(j, 1); continue; }
        q.y -= 14 * dt; q.x += 6 * dt; q.r += 7 * dt;
        var a = Math.min(1, q.life / 3) * 0.22;
        var g2 = ctx.createRadialGradient(q.x * K, q.y * K, 0, q.x * K, q.y * K, q.r * K);
        g2.addColorStop(0, "rgba(40,36,34," + a + ")"); g2.addColorStop(1, "rgba(40,36,34,0)");
        ctx.globalAlpha = 1; ctx.fillStyle = g2; ctx.fillRect((q.x - q.r) * K, (q.y - q.r) * K, q.r * 2 * K, q.r * 2 * K);
      }

      // ash and embers drifting over the volcanic north
      ctx.globalCompositeOperation = "lighter";
      ash.forEach(function (e) {
        e.x += 8 * dt * e.s; e.y -= 5 * dt * e.s;
        if (e.x > MAP * 0.5) e.x = 0; if (e.y < 0) e.y = MAP * 0.35;
        ctx.globalAlpha = 0.35 + 0.35 * Math.sin(t * 2 + e.ph);
        ctx.fillStyle = "#ff9a40"; ctx.fillRect(e.x * K, e.y * K, e.s * 1.2, e.s * 1.2);
      });
      ctx.globalAlpha = 1; ctx.globalCompositeOperation = "source-over";
    }
    requestAnimationFrame(frame);
  })();

  // ------------------------------------------------------------------ townsfolk (part 223)
  // part 228: hidden once zoomed out past the opening view (they're a few px tall there, and the strips shimmered)
  var walkerLayer = null;
  function walkMinZ() { var s = screenSize(); return Math.max(s.w / TOWN, s.h / TOWN) * 0.95; }
  // People walking the city's roads, stairs and bridges. Each walker is a 12-frame stride strip (walkers/*_front:
  // walking toward the viewer, to the left; *_back: away from the viewer, to the left), mirrored for the right.
  // They stroll a route one way, rest a moment, and stroll back. Under the buildings, over the ground.
  (function () {
    // name: strips walkers/<name>_front|back.webp (12 frames); cell px per face; height on the map (map px); pace (map px/s)
    var KINDS = {
      villager: { front: [46, 96], back: [46, 96], h: 44, v: [14, 22] },
      soldier: { front: [84, 110], back: [88, 110], h: 50, v: [12, 18] },
      knight: { front: [121, 130], back: [117, 130], h: 64, v: [26, 36] },
      merchant: { front: [108, 110], back: [102, 110], h: 50, v: [10, 15] }
    };
    var FRAMES = 12;
    // part 228: each cell sits in a GUT-px transparent gutter (half each side), so a zoomed-out (mip-mapped) strip
    // never bleeds a sliver of the next frame into this one
    var GUT = 24;
    // Routes in map px (city.jpg), along roads, stairs, bridges and wall walks; who walks each.
    var ROUTES = [
      { kinds: ["knight", "villager", "merchant"], pts: [[1025, 1665], [1020, 1780], [1015, 1900], [1010, 2030]] },     // out of the gate
      { kinds: ["knight", "villager"], pts: [[1025, 1660], [1025, 1540], [1025, 1430], [1022, 1345]] },    // through the gate
      { kinds: ["villager", "soldier"], pts: [[1000, 1350], [850, 1370], [700, 1365], [560, 1300]] },      // lower court, west
      { kinds: ["villager", "merchant"], pts: [[1045, 1350], [1190, 1370], [1340, 1365], [1480, 1300]] },  // lower court, east
      { kinds: ["villager"], pts: [[1022, 1335], [1022, 1250], [1022, 1170]] },                            // the grand stairs
      { kinds: ["villager", "soldier", "merchant"], pts: [[620, 1110], [800, 1160], [1022, 1170], [1240, 1160], [1420, 1110]] }, // upper courtyard
      { kinds: ["knight", "merchant"], pts: [[940, 1668], [800, 1640], [660, 1610], [510, 1580]] },        // to the field camp
      { kinds: ["knight"], pts: [[1480, 520], [1600, 560], [1740, 615], [1860, 670]] },                     // the bridge over the river
      { kinds: ["villager", "knight"], pts: [[90, 1400], [130, 1250], [110, 1100]] },                       // west road
      { kinds: ["villager", "soldier"], pts: [[850, 850], [960, 870], [1070, 850]] },                      // across the sanctum terrace
      { kinds: ["soldier", "villager"], pts: [[1171, 1030], [1125, 985], [1083, 936]] },                                 // stairs up to the keep
      { kinds: ["soldier"], pts: [[170, 1175], [520, 1360], [870, 1530]] },                                // wall walk, west
      { kinds: ["soldier"], pts: [[1460, 1460], [1650, 1330], [1820, 1205]] }                              // wall walk, east
    ];
    var layer = document.createElement("div");
    layer.style.cssText = "position:absolute;left:0;top:0;pointer-events:none;transition:opacity .25s";
    walkerLayer = layer;
    world.insertBefore(layer, spriteLayer);
    function len(r) { var t = 0; for (var i = 1; i < r.length; i++) t += Math.hypot(r[i][0] - r[i - 1][0], r[i][1] - r[i - 1][1]); return t; }
    function at(r, d) {
      for (var i = 1; i < r.length; i++) {
        var sl = Math.hypot(r[i][0] - r[i - 1][0], r[i][1] - r[i - 1][1]);
        if (d <= sl || i === r.length - 1) {
          var f = sl ? Math.min(1, d / sl) : 0;
          return { x: r[i - 1][0] + (r[i][0] - r[i - 1][0]) * f, y: r[i - 1][1] + (r[i][1] - r[i - 1][1]) * f,
                   dx: r[i][0] - r[i - 1][0], dy: r[i][1] - r[i - 1][1] };
        }
        d -= sl;
      }
      return { x: r[0][0], y: r[0][1], dx: 1, dy: 0 };
    }
    // a little variety for the villagers without odd colours: lighter and darker cloth, a dusty look
    var LOOKS = ["", "brightness(1.15)", "brightness(0.8) saturate(0.7)", "sepia(0.35) brightness(1.05)",
                 "saturate(1.3) brightness(0.92)", "hue-rotate(-12deg) saturate(1.2)"];
    var walkers = [], n = 0;
    ROUTES.forEach(function (route) {
      var L = len(route.pts);
      route.kinds.forEach(function (kname) {
        var kind = KINDS[kname];
        var el = document.createElement("div");
        // part 228: no will-change (a layer per walker was rasterised at one scale and smeared when the city zoomed)
        el.style.cssText = "position:absolute;left:0;top:0;background-repeat:no-repeat;" +
          "filter:" + (kname === "villager" ? LOOKS[n % LOOKS.length] : "") + " drop-shadow(0 2px 2px rgba(0,0,0,.45))";
        layer.appendChild(el);
        n++;
        walkers.push({ el: el, r: route.pts, L: L, d: Math.random() * L, dir: Math.random() < 0.5 ? 1 : -1,
                       v: kind.v[0] + Math.random() * (kind.v[1] - kind.v[0]), rest: 0, ph: Math.random() * FRAMES,
                       name: kname, kind: kind, face: "", w: 0 });
      });
    });
    var last = 0;
    function frame(now) {
      requestAnimationFrame(frame);
      if (document.hidden || now - last < 33) return;
      if (cam.z < walkMinZ()) { last = now; return; }   // part 228: too small to see when zoomed far out
      var dt = Math.min(0.1, (now - (last || now)) / 1000); last = now;
      walkers.forEach(function (w) {
        if (w.rest > 0) { w.rest -= dt; return; }
        w.d += w.dir * w.v * dt;
        if (w.d > w.L || w.d < 0) { w.d = Math.max(0, Math.min(w.L, w.d)); w.dir = -w.dir; w.rest = 1 + Math.random() * 4; }
        var p = at(w.r, w.d), dx = p.dx * w.dir, dy = p.dy * w.dir;
        var face = (dy > 0 ? "front" : "back");
        if (face !== w.face) {
          w.face = face;
          var cell = w.kind[face];
          w.w = w.kind.h * cell[0] / cell[1];
          w.el.style.width = (w.w * SC) + "px";
          w.el.style.height = (w.kind.h * SC) + "px";
          w.k = (cell[0] + GUT) / cell[0];   // strip stride per cell, in cell widths
          w.el.style.backgroundSize = (w.w * SC * FRAMES * w.k) + "px 100%";
          w.el.style.backgroundImage = "url(" + ASSET + "walkers/" + w.name + "_" + face + ".webp)";
        }
        w.ph += dt * 12 * (w.v / ((w.kind.v[0] + w.kind.v[1]) / 2));
        var f = Math.floor(w.ph) % FRAMES;
        w.el.style.backgroundPosition = (-(f * w.k + (w.k - 1) / 2) * w.w * SC) + "px 0";
        var flip = dx > 0 ? " scaleX(-1)" : "";
        w.el.style.transform = "translate(" + ((p.x - w.w / 2) * SC) + "px," + ((p.y - w.kind.h) * SC) + "px)" + flip;
      });
    }
    requestAnimationFrame(frame);
  })();

  // ------------------------------------------------------------------ the city on fire
  // After a lost castle battle the city burns (fire_until, part 59): flames and smoke over the Keep.
  var fireEl = null, lastBurning = false;
  function setBurning(on) {
    lastBurning = on;
    if (!on) { if (fireEl) { fireEl.parentNode.removeChild(fireEl); fireEl = null; } return; }
    if (fireEl) return;
    // over the whole fortress (the Keep's picture plus the painted citadel around it), map-anchored
    var k = BUILDINGS.KEEP;
    var w = 830, h = w * 9 / 16 * 1.5;              // world px: the clip plus room above it for the smoke
    fireEl = document.createElement("div");
    fireEl.className = "city-fire";
    fireEl.style.left = (k.x + 20 - w / 2) + "px";
    fireEl.style.top = (k.y - 30 - h) + "px";       // flames stand on the front terraces
    fireEl.style.width = w + "px";
    fireEl.style.height = h + "px";
    // smoke first, then the flames (screen-blended so the clip's black drops out) on top of it
    fireEl.innerHTML = '<img class="cf-smoke s1" alt="" src="' + ASSET + 'castle_smoke.webp"><img class="cf-smoke s2" alt="" src="' + ASSET + 'castle_smoke.webp">' +
      '<video class="flames" src="' + ASSET + 'castle_fire.mp4" autoplay loop muted playsinline></video>';
    fxLayer.appendChild(fireEl);
    var v = fireEl.querySelector("video");
    if (v && v.play) { var p = v.play(); if (p && p.catch) p.catch(function () {}); }
  }

  // ------------------------------------------------------------------ estate plots

  var LOCK_SVG = '<svg viewBox="0 0 40 40"><path d="M13 18v-5a7 7 0 0 1 14 0v5" fill="none" stroke="#c9c2b4" stroke-width="3.2"/>' +
    '<rect x="9" y="17" width="22" height="17" rx="3" fill="#b89458" stroke="#4a2e12" stroke-width="1.5"/>' +
    '<circle cx="20" cy="24.5" r="2.6" fill="#3b2508"/><path d="M20 26v4" stroke="#3b2508" stroke-width="2.2"/></svg>';

  function plotBuilt(key) {
    var d = lastData[key] || {};
    return (Number(d.level) || 0) >= 1 || Boolean(d.isUpgrading);
  }

  function setPad(key, d) {
    var pad = (nodes[key] || {}).pad;
    if (!pad) return;
    var seal = pad.querySelector(".seal"), cap = pad.querySelector(".cap");
    var locked = Boolean(d.locked);
    pad.classList.toggle("locked", locked);
    pad.classList.toggle("open", !locked && Boolean(d.canUpgrade));
    pad.classList.toggle("poor", !locked && !d.canUpgrade);
    var icon = locked ? "LOCK" : "UPGRADE";
    if (seal.dataset.icon !== icon) { seal.innerHTML = locked ? LOCK_SVG : ICONS.UPGRADE; seal.dataset.icon = icon; }
    cap.innerHTML = locked ? "Castle <b>" + (Number(d.unlockAt) || "?") + "</b>" : "Build <b>" + BUILDINGS[key].label + "</b>";
  }

  function toast(x, y, text) {
    var a = anchorAt(x, y);
    var t = document.createElement("div");
    t.className = "toast";
    t.textContent = text;
    t.style.transformOrigin = "50% 100%";
    t.style.transform = "translate(-50%, -100%) scale(" + (1 / cam.z).toFixed(4) + ")";
    a.appendChild(t);
    setTimeout(function () { if (a.parentNode) a.parentNode.removeChild(a); }, 1900);
  }

  function tapEmptyPlot(key) {
    var b = BUILDINGS[key], d = lastData[key] || {};
    hideMenu();
    if (d.locked || !lastData[key]) {
      toast(b.x, b.y - 70, b.label + " opens at Castle Lv " + (d.unlockAt || PLOT_UNLOCK[b.plot.n]));
      return;
    }
    if (!d.canUpgrade && d.blocker) toast(b.x, b.y - 70, d.blocker);
    sendAction(key, d.canUpgrade ? "UPGRADE" : "INFO");
  }

  // Part 244: the quarry cranes work. Each quarry painting has a stone block hanging from its crane; the block was
  // cut out (tools/art/quarry_crane.py) so it can be hoisted and lowered. Two small pictures sit over the painting:
  // the ground with the block painted out, and the block itself, which rides up the rope and back down.
  // [x, y, w, h] of that patch as fractions of the painting, per stage.
  var CRANES = {
    "quarry_1.webp": [0.3233, 0.4064, 0.1100, 0.1921],
    "quarry_2.webp": [0.3245, 0.4138, 0.1098, 0.1921],
    "quarry_3.webp": [0.3245, 0.5294, 0.1098, 0.1529],
    "quarry_4.webp": [0.3262, 0.5337, 0.1093, 0.1548]
  };
  var craneCount = 0;
  function setCrane(n, spriteName) {
    (n.craneEls || []).forEach(function (el) { if (el.parentNode) el.parentNode.removeChild(el); });
    n.craneEls = [];
    var c = CRANES[spriteName];
    if (!c || !n.sprite) return;
    if (n.craneDelay === undefined) n.craneDelay = -(craneCount++ * 1.9);   // each quarry at its own point of the lift
    ["cranebg", "crane"].forEach(function (kind) {
      var el = document.createElement("div");
      el.className = kind === "crane" ? "crane-load" : "crane-ground";
      el.style.cssText = "left:" + (c[0] * 100) + "%;top:" + (c[1] * 100) + "%;width:" + (c[2] * 100) + "%;height:" + (c[3] * 100) + "%;" +
        "background-image:url('" + ASSET + spriteName.replace("quarry_", "quarry_" + kind + "_") + "')";
      if (kind === "crane") el.style.animationDelay = n.craneDelay + "s";
      n.sprite.appendChild(el);
      n.craneEls.push(el);
    });
  }

  // The two big cranes painted into the quarry district hoist their loads too: [x, y, w, h] in map pixels and the
  // lift as a share of the patch's height (from tools/art/quarry_crane.py).
  [["crate", 180, 960, 47, 58, 0.31, 9.5, 0], ["hook", 254, 684, 36, 47, 0.426, 11, -4]].forEach(function (c) {
    ["_bg", ""].forEach(function (kind) {
      var el = document.createElement("div");
      el.className = kind ? "crane-ground" : "crane-load";
      el.style.cssText = "left:" + (c[1] * SC) + "px;top:" + (c[2] * SC) + "px;width:" + (c[3] * SC) + "px;height:" + (c[4] * SC) + "px;" +
        "background-image:url('" + ASSET + "crane_" + c[0] + kind + ".webp')";
      if (!kind) {
        el.style.setProperty("--lift", (-c[5] * 100) + "%");
        el.style.animationDuration = c[6] + "s";
        el.style.animationDelay = c[7] + "s";
      }
      world.insertBefore(el, spriteLayer);
    });
  });

  function setStage(key, stage) {
    var b = BUILDINGS[key], n = nodes[key];
    if (!b.sprites || n.stage === stage) return;
    var idx = Math.max(0, Math.min(b.sprites.length - 1, stage - 1));
    var w = b.w[idx];
    n.img.onload = function () {
      var h = w * (n.img.naturalHeight / n.img.naturalWidth);
      n.sprite.style.left = (b.x - w / 2) + "px";
      n.sprite.style.top = (b.y - h) + "px";
      n.sprite.style.width = w + "px";
      n.peakY = b.y - h;
      (n.smokeEls || []).forEach(function (el) { if (el.parentNode) el.parentNode.removeChild(el); });
      n.smokeEls = [];
      var sm = b.smoke && b.smoke[idx];
      if (sm) sm.forEach(function (f, si) {
        for (var k = 0; k < 3; k++) {
          n.smokeEls.push(fx("smoke chimney", b.x - w / 2 + f[0] * w - 12, b.y - h + f[1] * h - 14,
            { "animation-delay": (-(k * 2.3 + si * 0.8)) + "s" }));
        }
      });
      setCrane(n, b.sprites[idx]);
      if (n.buildFx) { setConstruction(key, false); setConstruction(key, true); }   // resize scaffolding to the new picture
    };
    n.img.src = ASSET + b.sprites[idx];
    n.stage = stage;
  }

  function stageFor(level) {
    var l = Math.max(1, Number(level) || 1);
    if (l >= 15) return 4;
    if (l >= 10) return 3;
    if (l >= 5) return 2;
    return 1;
  }

  KEYS.forEach(function (k) { setStage(k, 1); });
  KEYS.forEach(function (k) { var b = BUILDINGS[k]; if (b.plot) setPad(k, { locked: true, unlockAt: PLOT_UNLOCK[b.plot.n] }); });

  // ------------------------------------------------------------------ construction
  // While a building upgrades: animated scaffolding with billowing dust; when it finishes, a dust burst.

  // The scaffold animation: a 512x288 clip whose scaffold spans 19%..79% across and stands on 92% down.
  function scaffoldBox(key, b, n) {
    var w = parseFloat(n.sprite && n.sprite.style.width) || (b.r || 80) * 2;
    var cx = b.x, base = b.y, sw = w * 1.08;
    if (b.scaffold) { cx = b.scaffold[0]; base = b.scaffold[1]; sw = b.scaffold[2]; }
    var fw = sw / 0.6, fh = fw * 288 / 512;
    return { left: cx - fw * 0.49, top: base + sw * 0.04 - fh * 0.924, w: fw, h: fh };
  }

  function placeBox(el, box) {
    el.style.left = box.left + "px";
    el.style.top = box.top + "px";
    el.style.width = box.w + "px";
    el.style.height = box.h + "px";
  }

  function setConstruction(key, on) {
    var b = BUILDINGS[key], n = nodes[key];
    if (!n) return;
    if (!on) {
      (n.buildFx || []).forEach(function (el) { if (el.parentNode) el.parentNode.removeChild(el); });
      n.buildFx = null;
      return;
    }
    if (n.buildFx) return;
    var sc = document.createElement("img");
    sc.className = "scaffold";
    sc.alt = "";
    sc.src = ASSET + "scaffold_loop.webp";
    placeBox(sc, scaffoldBox(key, b, n));
    fxLayer.appendChild(sc);
    n.buildFx = [sc];
  }

  // Upgrade finished: the scaffold shakes apart in a burst of dust and the new building shows through.
  function playBuildBurst(key) {
    var b = BUILDINGS[key], n = nodes[key];
    if (!n) return;
    var box = scaffoldBox(key, b, n);
    setConstruction(key, false);
    var burst = document.createElement("img");
    burst.className = "scaffold";
    burst.alt = "";
    burst.src = ASSET + "scaffold_burst.webp?t=" + Date.now();   // fresh copy so the clip plays from the start
    placeBox(burst, box);
    fxLayer.appendChild(burst);
    setTimeout(function () { burst.classList.add("fade-out"); }, 1700);
    setTimeout(function () { if (burst.parentNode) burst.parentNode.removeChild(burst); }, 2450);
  }


  // ------------------------------------------------------------------ ambient life

  function fx(cls, x, y, style) {
    var d = document.createElement("div");
    d.className = cls;
    d.style.left = x + "px";
    d.style.top = y + "px";
    if (style) Object.keys(style).forEach(function (k) { d.style.setProperty(k, style[k]); });
    fxLayer.appendChild(d);
    return d;
  }

  // map effects, placed in map pixels
  function fxm(cls, x, y, style) { return fx(cls, x * SC, y * SC, style); }

  // (lava, torches, crater smoke and river shimmer come from fx.json, worked out from city.jpg by tools/art/city_fx.py)
  // a flock of birds crossing now and then
  for (var b2 = 0; b2 < 5; b2++) {
    fx("bird", -60 - b2 * 22, 1500 + b2 * 12, { "animation-duration": "30s", "animation-delay": (-(b2 * 0.6)) + "s" });
  }

  // (district banners removed: the buildings speak for themselves)

  // flickering fire on the keep's summit braziers (shown at its final stage)
  var keepFlames = [];
  function updateKeepFlames(stage) {
    keepFlames.forEach(function (f) { if (f.parentNode) f.parentNode.removeChild(f); });
    keepFlames = [];
    if (stage < 4) return;
    var b = BUILDINGS.KEEP, n = nodes.KEEP;
    var w = b.w[3];
    var ratio = n.img.naturalWidth ? n.img.naturalHeight / n.img.naturalWidth : 0.99;
    var h = w * ratio;
    b.flames.forEach(function (f, i) {
      keepFlames.push(fx("flame-glow", b.x - w / 2 + f[0] * w - 8, b.y - h + f[1] * h - 8, { "animation-delay": (i * 0.07) + "s" }));
    });
  }

  // ------------------------------------------------------------------ camera (pan / pinch / zoom)

  var cam = { z: 1, tx: 0, ty: 0 };
  var minZ = 1, maxZ = 3;
  var target = null; // smooth zoom target
  var DEFAULT_FOCUS = { x: 1024 * SC, y: 1010 * SC };

  function screenSize() { return { w: viewport.clientWidth || window.innerWidth, h: viewport.clientHeight || window.innerHeight }; }

  // The app's bars cover the top and bottom of the screen (resources, chat, buttons), so the map may
  // scroll this far past its edges (screen px) to bring every building into the clear part.
  var EDGE = { top: 170, bottom: 280, left: 40, right: 90 };   // part 222: more room past the chat bar and buttons
  function clampCam() {
    var s = screenSize();
    var ww = W * cam.z, hh = H * cam.z;
    cam.tx = Math.min(EDGE.left, Math.max(s.w - ww - EDGE.right, cam.tx));
    // Part 245: a building at the very bottom of the map (the lowest farms) has less map under it than its bubbles
    // are tall, so while its bubbles are open the map may scroll that much further to lift them clear of the bars.
    var under = 0;
    if (menuKey && BUILDINGS[menuKey]) under = Math.max(0, 120 - (H - BUILDINGS[menuKey].y) * cam.z);
    cam.ty = Math.min(EDGE.top, Math.max(s.h - hh - EDGE.bottom - under, cam.ty));
  }

  // Slide a tapped building (and its bubbles underneath) into the clear part of the screen.
  var pan = null;
  function keepInView(key) {
    var b = BUILDINGS[key], n = nodes[key];
    if (!b || !n) return;
    var s = screenSize();
    var top = cam.ty + (n.peakY != null ? n.peakY : b.y - 200) * cam.z;
    var bottom = cam.ty + b.y * cam.z + 120;          // the bubbles hang ~120 px below the ground point
    var x = cam.tx + b.x * cam.z;
    var dy = 0, dx = 0;
    if (bottom > s.h - EDGE.bottom) dy = (s.h - EDGE.bottom) - bottom;
    else if (top < EDGE.top) dy = EDGE.top - top;
    var half = Math.min(170, s.w / 2 - 10);           // half the bubble row
    if (x < half) dx = half - x;
    else if (x > s.w - half - EDGE.right / 2) dx = (s.w - half - EDGE.right / 2) - x;
    if (dx || dy) pan = { tx: cam.tx + dx, ty: cam.ty + dy };
  }

  // Part 232: #world is one GPU layer (will-change: transform), and Chrome keeps such a layer drawn at the zoom it was
  // first drawn at. Zoomed far out, that over-sharp drawing of the whole city didn't fit in the WebView's tile memory,
  // so tiles were dropped and redrawn while you panned and buildings twinkled in and out. Once the zoom settles, drop
  // the hint for a frame so the city is redrawn at the zoom you're actually at.
  var rasterZ = 0, rasterTimer = 0;
  function rerasterSoon() {
    if (Math.abs(cam.z - rasterZ) < 0.02 * Math.max(cam.z, rasterZ)) return;
    clearTimeout(rasterTimer);
    rasterTimer = setTimeout(function () {
      rasterZ = cam.z;
      world.style.willChange = "auto";
      requestAnimationFrame(function () { requestAnimationFrame(function () { world.style.willChange = "transform"; }); });
    }, 220);
  }

  function applyCam() {
    clampCam();
    world.style.transform = "translate(" + cam.tx.toFixed(2) + "px," + cam.ty.toFixed(2) + "px) scale(" + cam.z.toFixed(4) + ")";
    if (walkerLayer) walkerLayer.style.opacity = cam.z < walkMinZ() ? "0" : "1";
    rerasterSoon();
    var inv = 1 / cam.z;
    for (var i = 0; i < scaledEls.length; i++) {
      var s = scaledEls[i];
      s.el.style.transformOrigin = s.origin;
      s.el.style.transform = s.base + " scale(" + inv.toFixed(4) + ")";
    }
  }

  function zoomAround(newZ, sx, sy) {
    newZ = Math.max(minZ, Math.min(maxZ, newZ));
    var wx = (sx - cam.tx) / cam.z, wy = (sy - cam.ty) / cam.z;
    cam.z = newZ;
    cam.tx = sx - wx * cam.z;
    cam.ty = sy - wy * cam.z;
    applyCam();
  }

  function focusOn(x, y, z) {
    var s = screenSize();
    cam.z = z;
    cam.tx = s.w / 2 - x * z;
    cam.ty = s.h / 2 - y * z;
    applyCam();
  }

  function resetLimits() {
    var s = screenSize();
    minZ = Math.max(s.w / W, s.h / H);
    maxZ = Math.max(s.w / TOWN, s.h / TOWN) * 4;   // same close-up as before the estate grew
  }

  function recenter() {
    resetLimits();
    var s = screenSize();
    focusOn(DEFAULT_FOCUS.x, DEFAULT_FOCUS.y, Math.max(s.w / TOWN, s.h / TOWN) * 1.25);   // opens on the town
  }

  var pointers = {};
  var lastPinch = null;
  var vel = { x: 0, y: 0 };
  var downAt = null;

  viewport.addEventListener("pointerdown", function (ev) {
    pointers[ev.pointerId] = { x: ev.clientX, y: ev.clientY };
    if (Object.keys(pointers).length === 1) {
      downAt = { x: ev.clientX, y: ev.clientY };
      dragged = false;
      vel.x = vel.y = 0;
    }
    target = null;
    pan = null;
  });

  viewport.addEventListener("pointermove", function (ev) {
    var p = pointers[ev.pointerId];
    if (!p) return;
    var ids = Object.keys(pointers);
    if (ids.length === 1) {
      var dx = ev.clientX - p.x, dy = ev.clientY - p.y;
      if (downAt && Math.abs(ev.clientX - downAt.x) + Math.abs(ev.clientY - downAt.y) > 8) dragged = true;
      cam.tx += dx;
      cam.ty += dy;
      vel.x = dx; vel.y = dy;
      applyCam();
    } else if (ids.length >= 2) {
      dragged = true;
      p.x = ev.clientX; p.y = ev.clientY;
      var a = pointers[ids[0]], b = pointers[ids[1]];
      var dist = Math.hypot(a.x - b.x, a.y - b.y);
      var mx = (a.x + b.x) / 2, my = (a.y + b.y) / 2;
      if (lastPinch) {
        cam.tx += mx - lastPinch.mx;
        cam.ty += my - lastPinch.my;
        zoomAround(cam.z * (dist / lastPinch.dist), mx, my);
      }
      lastPinch = { dist: dist, mx: mx, my: my };
      return;
    }
    p.x = ev.clientX; p.y = ev.clientY;
  });

  function endPointer(ev) {
    delete pointers[ev.pointerId];
    if (Object.keys(pointers).length < 2) lastPinch = null;
    // keep `dragged` set until the click that follows a drag has been ignored
    if (dragged) setTimeout(function () { dragged = false; }, 60);
  }
  viewport.addEventListener("pointerup", endPointer);
  viewport.addEventListener("click", function () { if (!dragged) hideMenu(); });
  viewport.addEventListener("pointercancel", endPointer);
  viewport.addEventListener("wheel", function (ev) {
    ev.preventDefault();
    zoomAround(cam.z * (ev.deltaY < 0 ? 1.12 : 0.89), ev.clientX, ev.clientY);
  }, { passive: false });

  function tick() {
    if (!Object.keys(pointers).length) {
      if (Math.abs(vel.x) + Math.abs(vel.y) > 0.2) {
        cam.tx += vel.x; cam.ty += vel.y;
        vel.x *= 0.9; vel.y *= 0.9;
        applyCam();
      }
      if (pan) {
        cam.tx += (pan.tx - cam.tx) * 0.22; cam.ty += (pan.ty - cam.ty) * 0.22;
        applyCam();
        if (Math.abs(pan.tx - cam.tx) + Math.abs(pan.ty - cam.ty) < 0.5) pan = null;
      }
      if (target) {
        var s = screenSize();
        var nz = cam.z + (target.z - cam.z) * 0.2;
        zoomAround(nz, s.w / 2, s.h / 2);
        if (Math.abs(target.z - cam.z) < 0.001) target = null;
      }
    }
    requestAnimationFrame(tick);
  }

  window.addEventListener("resize", function () { resetLimits(); applyCam(); });


  // ------------------------------------------------------------------ first-time tutorial (part 126)
  // A bouncing finger and a pulsing ring on the building to tap; once its menu is open, on the bubble to press.
  var tut = null, tutAnchor = null, tutBubbleFinger = null;
  (function () {
    var css = document.createElement("style");
    css.textContent =
      ".tut-wrap{position:absolute;left:0;top:0;pointer-events:none;z-index:50}" +
      ".tut-ring{position:absolute;left:-70px;top:-70px;width:140px;height:140px;border-radius:50%;border:5px solid #ffd76a;" +
      "box-shadow:0 0 22px 6px rgba(255,215,106,.7);animation:tutPulse 1.1s ease-in-out infinite}" +
      ".tut-finger{position:absolute;left:-22px;top:-150px;font-size:46px;line-height:1;filter:drop-shadow(0 3px 4px rgba(0,0,0,.8));" +
      "animation:tutBob .8s ease-in-out infinite}" +
      ".action-btn .tut-finger{left:50%;top:-58px;margin-left:-22px;font-size:40px}" +
      ".action-btn.tut-target .orb{box-shadow:0 0 0 4px #ffd76a,0 0 18px 6px rgba(255,215,106,.8)}" +
      "@keyframes tutPulse{0%,100%{transform:scale(.85);opacity:.95}50%{transform:scale(1.08);opacity:.55}}" +
      "@keyframes tutBob{0%,100%{transform:translateY(0)}50%{transform:translateY(14px)}}";
    document.head.appendChild(css);
  })();

  function clearTutorialMarks() {
    if (tutAnchor) tutAnchor.style.display = "none";
    if (tutBubbleFinger && tutBubbleFinger.parentNode) tutBubbleFinger.parentNode.removeChild(tutBubbleFinger);
    tutBubbleFinger = null;
    if (menuEl) Array.prototype.forEach.call(menuEl.querySelectorAll(".tut-target"), function (e) { e.classList.remove("tut-target"); });
  }

  function placeTutorial() {
    clearTutorialMarks();
    if (!tut || !BUILDINGS[tut.key]) return;
    if (menuKey === tut.key && menuEl) {   // menu open: point at the bubble
      var btn = menuEl.querySelector('.action-btn[data-action="' + tut.action + '"]');
      if (btn) {
        btn.classList.add("tut-target");
        tutBubbleFinger = document.createElement("div");
        tutBubbleFinger.className = "tut-finger";
        tutBubbleFinger.textContent = "\uD83D\uDC47";
        btn.appendChild(tutBubbleFinger);
        return;
      }
    }
    if (menuKey) return;   // another building's menu is open: wait
    var b = BUILDINGS[tut.key];
    if (!tutAnchor) {
      tutAnchor = document.createElement("div");
      tutAnchor.className = "anchor tut-wrap";
      tutAnchor.innerHTML = '<div class="tut-ring"></div><div class="tut-finger">\uD83D\uDC47</div>';
      labelLayer.appendChild(tutAnchor);
      scaledEls.push({ el: tutAnchor, base: "translate(0, 0)", origin: "0 0" });
    }
    tutAnchor.style.left = b.x + "px";
    tutAnchor.style.top = (b.y - 60) + "px";
    tutAnchor.style.display = "block";
    applyCam();
  }

  function tutorialPoint(key, action) {
    tut = key ? { key: String(key), action: String(action || "UPGRADE") } : null;
    placeTutorial();
    if (tut && BUILDINGS[tut.key]) {   // glide the camera so the building sits mid-screen
      var b = BUILDINGS[tut.key], sz = screenSize();
      pan = { tx: sz.w / 2 - b.x * cam.z, ty: sz.h * 0.42 - b.y * cam.z };
    }
  }

  // ------------------------------------------------------------------ Kotlin API

  window.CrownfallDiorama = {
    updateState: function (state) {
      if (!state || typeof state !== "object") return;
      var selected = typeof state.selectedBuilding === "string" ? state.selectedBuilding : "";
      var bmap = state.buildings || {};
      setBurning(Boolean(state.burning));
      KEYS.forEach(function (key) {
        var n = nodes[key], data = bmap[key];
        if (!n || !data) return;
        lastData[key] = data;
        if (BUILDINGS[key].plot) {
          var built = plotBuilt(key);
          if (n.sprite) n.sprite.style.display = built ? "" : "none";
          n.pill.style.display = built ? "" : "none";
          n.pad.style.display = built ? "none" : "";
          if (!built) { setPad(key, data); if (n.task) n.task.style.display = "none"; return; }
        }
        var isSel = selected === key || menuKey === key;
        var upg = Boolean(data.isUpgrading);
        var can = Boolean(data.canUpgrade);
        n.pill.classList.toggle("selected", isSel);
        n.pill.classList.toggle("upgrading", upg);
        n.pill.classList.toggle("upgradeable", !upg && can);
        if (upg && typeof data.countdown === "string" && data.countdown.length) {
          n.levelSpan.textContent = data.countdown;
          n.buildSpan.style.display = "inline";
          n.upSpan.style.display = "none";
        } else {
          n.levelSpan.textContent = "Lv." + (Number(data.level) || 1);
          n.buildSpan.style.display = "none";
          n.upSpan.style.display = can ? "inline-flex" : "none";
        }
        if (n.wasUpgrading && !upg && stateSeen) playBuildBurst(key);
        n.wasUpgrading = upg;
        if (upg && n.sprite && !n.img.complete) {
          n.img.addEventListener("load", function () { setConstruction(key, Boolean((lastData[key] || {}).isUpgrading)); }, { once: true });
        } else {
          setConstruction(key, upg);
        }
        if (n.sprite) {
          n.sprite.classList.toggle("selected", isSel);
          n.sprite.classList.toggle("upgrading", upg);
          var st = stageFor(data.level);
          if (st !== n.stage) {
            setStage(key, st);
            if (key === "KEEP") { if (n.img.complete) updateKeepFlames(st); else n.img.addEventListener("load", function () { updateKeepFlames(st); }, { once: true }); }
          }
        }
        if (n.hit) n.hit.classList.toggle("selected", isSel);
        if (n.task) {
          var showTask = typeof data.task === "string" && data.task.length > 0 && menuKey !== key;
          n.task.style.display = showTask ? "flex" : "none";
          if (showTask) {
            if (n.taskIcon.dataset.icon !== data.taskIcon) { n.taskIcon.innerHTML = ICONS[data.taskIcon] || ""; n.taskIcon.dataset.icon = data.taskIcon || ""; }
            n.taskText.textContent = data.task;
            n.taskTime.textContent = data.taskCountdown || "";
          }
        }
        if (n.bubble) {
          var pending = Number(data.pendingAmount) || 0;
          if (pending >= 10 && typeof data.pendingFormatted === "string") {
            n.bubbleText.textContent = "+" + data.pendingFormatted;
            n.bubble.style.display = "inline-flex";
          } else {
            n.bubble.style.display = "none";
          }
        }
      });
      if (menuKey) renderMenu();
      stateSeen = true;
    },
    hideMenu: function () { hideMenu(); },
    // a requirement's Go (upgrade / research pages): glide to the building and open its bubbles
    showBuilding: function (key) {
      key = String(key || "");
      if (!BUILDINGS[key] || !nodes[key]) return;
      vel.x = vel.y = 0; target = null;
      showMenu(key);
      var b = BUILDINGS[key], sz = screenSize();
      pan = { tx: sz.w / 2 - b.x * cam.z, ty: sz.h * 0.42 - b.y * cam.z };
    },
    tutorialPoint: function (key, action) { tutorialPoint(key, action); },
    zoomIn: function () { target = { z: Math.min(maxZ, cam.z * 1.25) }; },
    zoomOut: function () { target = { z: Math.max(minZ, cam.z * 0.8) }; },
    recenter: function () { vel.x = vel.y = 0; target = null; recenter(); },
    showHarvestPopup: function (resourceKey, text) {
      var key = null;
      KEYS.forEach(function (k) { if (BUILDINGS[k].resource === resourceKey) key = k; });
      if (!key) return;
      var b = BUILDINGS[key];
      var a = anchorAt(b.x, b.y);
      var pop = document.createElement("div");
      pop.className = "harvest-popup";
      pop.textContent = String(text || "+0");
      pop.style.transformOrigin = "50% 100%";
      pop.style.transform = "translate(-50%, -100%) scale(" + (1 / cam.z).toFixed(4) + ")";
      a.appendChild(pop);
      setTimeout(function () { if (a.parentNode) a.parentNode.removeChild(a); }, 1300);
    }
  };

  function ready() {
    resetLimits();
    recenter();
    loader.style.opacity = "0";
    setTimeout(function () { loader.style.display = "none"; }, 450);
    requestAnimationFrame(tick);
    if (window.CrownfallBridge && typeof window.CrownfallBridge.onDioramaReady === "function") {
      window.CrownfallBridge.onDioramaReady();
    }
  }
  if (bg.complete && bg.naturalWidth) ready();
  else {
    bg.addEventListener("load", ready);
    bg.addEventListener("error", ready);
  }
})();
