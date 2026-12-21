# S13 — Compasses, loot injection, unlock tables
**Read:** spec 08 (compasses), 02 (2.5), 11 (11.2.5 chest), 12.

## Tasks
- **Flag Compass**: per-player progress target (next flag after last captured), dimension rules (spins with hint when the target is in another dimension), client rendering of the needle via the target resolution service from S05.
- **Nether Flag Compass**: works only in the Nether, points to Flag 4; obtained from Flag 3's chest and rarely from bastion/fortress chests.
- Vanilla chest loot injection (~8% 🔧) via loot table modification for mineshaft, desert pyramid, jungle temple, ruined portal, buried treasure, village cartographer/cleric houses.
- Flag chest loot table template (per-player), guaranteed contents per spec 11.2.5, plus the dangerous-grade random roll.
- Spell unlock table (spec 02.5) implemented as loot-table and advancement-reward data so structure sessions only reference them. Orbs/pages items hooked.
- Replacement compass trade data (sold later by the Gnome Peddler, 30 emeralds).

## Acceptance
Compass behaviour verified across Overworld/Nether and after capturing flags; loot injection rates sane (sample 200 chests); unlock data valid.
