# 01 — Platform and architecture

- Verify the real toolchain first (Fabric Loader / Fabric API / Loom / Java / mappings for 26.4) from official sources. Never assume versions.
- **Server-authoritative:** all gameplay (casting validation, damage, blocks, mobs, loot) on the logical server. Client only does voice capture, VFX, SFX, UI, camera shake. Must work in singleplayer, LAN and dedicated server. A dedicated server needs no native libraries.
- Namespace `mage_arena`. Packages: `core` (spell API, mana, levels, attachments), `voice` (client), `fx` (particles, sound, render), `items`, `mobs`, `world` (structures, placement), `npc`, `quest`, `config`, `datagen`.
- Persistent player data via Fabric Data Attachments: mana, learned spells + levels, armor rank cache, flag progress, wizard rank, relic sockets. Cooldown timers are runtime only.
- i18n: every player-facing string is a translation key. Ship `en_us` (required). `ar_eg` is deferred (backlog item in S26); existing `ar_eg` keys stay, new strings need only `en_us`. Voice commands are English only (no Arabic voice commands).
- Performance rules: per-cast particle budget (🔧 300 at spell level I, 600 at III), distance LOD, hard cap on temporary blocks per cast, no per-tick world scans, structure generation must not hitch the server.
- Accessibility config: `reduceMotion` (disables screen shake and strong flashes).
- Shaders / Iris / Sodium: not now. Keep rendering compatible-by-design (do not replace core shaders) so a later phase can add support.
