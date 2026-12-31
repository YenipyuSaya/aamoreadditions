# Powered drill and chainsaw contact mode

Spear-Core (lying_ice, MIT, https://github.com/lyingice/Spear-Core) was reviewed
as a reference; no runtime dependency. Right-click main-hand powered tool:
50 FE/t, no block breaking, forward contact within the player's live
entity-interaction reach. Walking and sprinting retain 80% via a transient
server-synced movement attribute. Release, depletion, or item switch removes it.

| Tool | Base damage | Closing-speed factor (blocks/sec) | Cap before enchantments | Recontact ticks (none / I / II / III) |
| --- | ---: | ---: | ---: | --- |
| Drill | 5 | 1.2 | 100 | 20 / 16 / 12 / 10 |
| Chainsaw | 3 | 0.3 | 20 | 8 / 6 / 4 / 2 |

Speed tier follows the consecutive installed AA speed augments: II requires I,
and III requires I and II. Ordinary damage still obeys vanilla hurt cooldown;
valid contacts count for laceration even when ordinary damage is rejected.
Drill: 3 marks within a refreshed 40-tick window, +5 laceration damage.
Chainsaw: 2 marks within a refreshed 60-tick window, +3 laceration damage.
The two mark types are independent.

Eight real AA upgrade slots, with original insertion/tier and persistence
rules, and a centered narrow gray upper housing joined to a full-width
inventory panel using the AA player-inventory atlas.
