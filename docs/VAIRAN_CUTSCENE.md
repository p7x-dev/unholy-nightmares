# Vairan first meeting

One private 10-second scene runs the first time a player enters the Hall of Hours. The projection is the existing Hourkeeper model. The cutscene then hands control to the saved three-step Vairan dialogue.

| Time | Camera | Beat |
|---|---|---|
| 0–2 s | Wide, off-axis view of the projected figure | Let the room read before the first line. |
| 2–4 s | Begin a slow push and arc | “You found the door I left open.” |
| 4–6 s | Continue the arc, tightening the framing | “You came here looking for a way out.” |
| 6–8 s | Ease toward a close view | “You can ask. You can bargain. You can fight.” |
| 8–10 s | Hold on Vairan | “Tell me what you really want.” |

Esc and Space skip the scene. The server records completion only after playback finishes or the player skips; reconnecting during playback lets the scene run again. Disabling cutscenes bypasses playback and opens the dialogue immediately.

## First dream

Every Vairan dream starts with a 11-second private scene. The Hourkeeper projection appears in the dream room and makes a slow, close orbit. The existing dream monologue starts after the scene, so its first line does not overlap the reveal.

| Time | Beat |
|---|---|
| 0–2.75 s | Find the figure in the dark room. “You are back in the room between waking and sleep.” |
| 2.75–5.5 s | Move closer. “Vairan is already here.” |
| 5.5–8.25 s | Let the projection turn toward the player. “He has been watching what you choose.” |
| 8.25–11 s | Hold the frame. “Tonight, he wants to know why.” |

## First boss meetings

All cutscenes use a four-shot movie timeline: an establishing wide shot, the reveal, a close shot for the boss gesture, and a wide aftermath. Brief black cuts mark the transitions; title cards and subtitle timing are localized. Boss scenes add authored model animation stages, boss-specific reveal sounds and particle bursts. Each major boss gets its own camera path and lines; procedural and ancient-city bosses get a per-entity first-meeting scene. When a target model has authored clips, the scene stages its emergence/pulse/attack, holds its idle/guard pose, then plays its available attack or roar clip. They trigger once per player at the encounter:

| Encounter | Trigger | Scene beats |
|---|---|---|
| Kraken | The surfaced Kraken is first found near the encounter anchor | Retreating water, movement under the sea, the deep recognizing the player |
| Kraken Heart | The player opens the unlocked chest and the Heart appears | Heart reveal, focus on the exposed core, the encounter waking |
| Infernal Witness | The player awakens the Nether trial boss | Bells fall silent, furnace counts the player, the Witness waits |
| Starless Warden | The player awakens the End trial boss | Empty sky, sentinel movement, the sentinel expecting the player |
| Abyssal Bellkeeper | First entry to the belfry arena | One bell sounds, the keeper emerges, the seals become the objective |
| Kiln Lord | First approach to the Ash Court boss | Heat distortion, the lord rises, the arena ignites |
| Briar Matron | First approach to the Thorn Court boss | Roots tighten, eyes open, the forest's champion turns to face the player |
| Rime Hart | First approach to the Frost Court boss | Breath freezes, antlers appear through snow, the Hart lowers its head |
| Hollow Regent | First approach to the Echo Court boss | A note rings, the Regent emerges, sound falls under its control |
| Ettin, Behemophet and Apollyon | First approach on each Kraken wreck floor | Three separate scenes frame the deckbreaker, pressure warden and abyssal guardian |
| Procedural and ancient-city bosses | First approach to each boss or miniboss | Unique per-entity scene; completed bosses do not replay, and the next nearby boss can still receive its own scene |

Vairan's palace conversation opens in a dedicated choice panel after his first-meeting scene. The player can pursue three separate motive branches: learning Vairan's identity, returning home, or gaining power. Each branch asks a different follow-up and changes Vairan's later reflection. A questions branch lets the player ask about Vairan, the way home, or the bargain's cost. The impatient answer, “Are we settling this, or wasting time talking?” immediately starts the war route and grants “This Means War?”. Every return from the Veil grants “Coming Home” with a small A7X nod. Returning after victory also grants “A New End?”; the Overworld then spawns Daisy and gives the Closed Vessel and “Clossed Vessel”. Entering the underground shrine starts the epilogue and grants “Dear God”; after watching through its final frame, “Dear Player” is granted with the description “Thanks for playing.” “A New Beginning?” remains tied to sleeping through the first night with Daisy.
