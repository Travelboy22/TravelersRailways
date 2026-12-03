# Vanilla Railways (Forge 1.20.1)

Create-style railway logistics on vanilla rails: named stations, train schedules, OpenTTD-style semaphore signals (block, pre-signals, path signals),
junctions that route every train to its next station by themselves, and Create-style curved and sloped track that
any minecart can ride.

It works with anything that rides vanilla rails: vanilla minecarts and furnace minecarts, Little Logistics
locomotives and trains, Railcraft Reborn locomotives and linked trains, and other mods' minecart-based vehicles.

This branch is the **Minecraft 1.20.1 / Forge** version. The NeoForge 1.21.1 version is on the [`1.21.1` branch](../../tree/1.21.1).

## Blocks and items

Stations, signals and junctions are ordinary-looking vanilla rails with a small sign standing at one edge. Hold
the sign and right-click a plain rail to make one: the sign goes on the edge nearest to where you clicked. Sneak +
right-click with an empty hand takes the sign off again and leaves a plain rail.

- **Station Sign:** goes on a straight rail. Right-click the station rail to name it; the name shows on the plaque.
  A train whose next stop has this name stops on it, waits for the stop's conditions and leaves. A comparator reads
  0 with no train and 1-15 (cargo fill) while a train waits.
- **Junction Sign:** goes on the rail where three or four rails meet (T-junctions and crossings). For every passing
  train the rail sets itself towards the shortest route to that train's next station. Carts without a schedule go
  straight on, or turn when the junction is powered. The cars behind a locomotive always follow the way the first
  car took.
- **Signals** go on a straight rail and look like old semaphore signals: a post at the rail's edge with an arm
  facing the trains it stops. Arm level = stop, arm lowered = clear. Look along the track in the direction of the
  trains it should stop when you place it; right-click a one-way signal to turn it around. A section is every rail up
  to the next signals, including branches through junctions. Comparator: 15 while the signal shows stop. The six
  types follow OpenTTD's signals (the stripe on the arm tells them apart):
  - **Block Signal** (white stripe): a train may enter the section ahead only when no other train is in it. Add a
    second one to the same rail to guard both directions.
  - **Entry Pre-Signal** (yellow): as a block signal, and also stop while every exit signal at the far end of its
    section shows stop. Put it in front of a station throat so trains wait outside while all platforms are full.
  - **Exit Pre-Signal** (green): a block signal that entry and combo signals behind it look at. Put one at the end of
    each platform.
  - **Combo Pre-Signal** (yellow + green): an entry and an exit signal in one, for chains of pre-signals.
  - **Path Signal** (blue): a train reserves only the path it will take, up to the next signal facing it (or a dead
    end), so several trains can use one junction area at once as long as their paths do not cross. Reserved rails are
    given back as soon as the train has passed them. Trains may pass a path signal from behind.
  - **One-Way Path Signal** (blue + white): a path signal that can never be passed from behind.

  Crafting: Signal (Block Signal) + yellow dye = Entry, + green dye = Exit, + both = Combo; Signal + redstone + lapis
  = Path Signal, + an arrow = One-Way Path Signal. Using a different signal on an existing signal rail swaps its type.
  Trains are never routed backwards through a one-way signal, and with schedules they prefer a free platform when
  the nearest one is taken (within 48 rails of extra travel).
- **Train Schedule:** use it in the air to edit the stops; use it on a cart or locomotive to give the whole train
  the schedule; sneak-use to copy a train's schedule onto the item. Station names may contain `*` as a wildcard.

## Curved and sloped track

Build track like Create: hold rails (or powered rails) and right-click the end of a track, then aim where the track
should arrive. A preview follows your crosshair, green with the length and rail cost, or red with the reason
(too sharp, too steep, too long, blocked, not enough rails). Right-click to build; the track arrives heading the way
you look, snapped to 8 directions (sneak flips it). Sneak + right-click the air cancels.

- Wide curves (smallest radius 7), 45-degree diagonals, S-bends and smooth slopes up to 1 block up per 2 across that
  ease in and level out. Pieces up to 32 blocks; all limits are in the config and can be changed from KubeJS.
- Drawn with the vanilla rail texture (powered rail texture for powered pieces).
- Costs about one rail per block (free in creative); breaking either end drops the rails.
- Every minecart rides them: vanilla carts (with riders), furnace carts, Little Logistics and Railcraft Reborn trains.
  Slopes speed carts up or slow them down, powered pieces push, coupled cars keep their gap.
- Routing and signal sections work across curves. Station, signal and junction rails go on the normal rails between
  curves.
- Operators can also build pieces with `/vanillarailways curve <from> <dir> <to> <dir> [powered]`.

### Wait conditions

All conditions of a stop must be true before the train leaves (a stop without conditions is only passed through):
wait time, cargo full, cargo empty, cargo idle for N seconds, redstone on, redstone off, a train at another
station, no train at another station, and script conditions (KubeJS).

Cargo means every item and fluid storage of the train's cars, except locomotives and furnace carts (their
inventories hold fuel).

## Compatibility

The core uses the loader's rail hooks (`getRailDirection(..., cart)` and `onMinecartPass`), so every
`AbstractMinecart`-based entity is routed, stopped and released. Optional integrations, active only when the mod
is installed:

- **Little Logistics:** chained cars count as one train; locomotives are held with Little Logistics' own stall
  mechanism and drive off on their own.
- **Railcraft Reborn:** linked trains count as one train; locomotives are idled while held and resume by
  themselves.
- **KubeJS:** see below.

Not possible on vanilla rails: Create's large curves and diagonal track. Trains can't reverse, so build loops or
turning loops at the ends of lines.

## KubeJS

Binding `VanillaRailways` (server scripts):

```js
VanillaRailways.setSetting('departSpeed', 0.5)            // runtime override of a config value
VanillaRailways.setSchedule(cart, [
  { station: 'Mine*', conditions: [{ type: 'cargo_full' }] },
  { station: 'Smeltery', conditions: [{ type: 'cargo_empty' }, { type: 'time', seconds: 5 }] }
])
VanillaRailways.getCurrentStop(cart)                        // 'Mine*'
VanillaRailways.scheduleItem([...])                         // a Train Schedule item, e.g. for recipes or loot
VanillaRailways.getStations(level)                          // [{name, x, y, z, occupied}, ...]
```

Server events:

```js
VanillaRailwaysEvents.trainArrived(e => console.info(`${e.cars.size()} cars at ${e.station}`))
VanillaRailwaysEvents.trainDeparted(e => console.info(`leaving ${e.station} for ${e.nextStop}`))
VanillaRailwaysEvents.junctionRoute(e => { if (e.target == 'Depot') e.exit = 'west' })
VanillaRailwaysEvents.customCondition('is_day', e => { e.met = e.level.isDay() })  // condition type "Script", id is_day
```

Condition types for scripts: `time`, `cargo_full`, `cargo_empty`, `cargo_idle` (`ticks` or `seconds`),
`redstone_on`, `redstone_off`, `station_occupied`, `station_free` (`text`: station name), `custom` (`text`: id).

Recipes, loot tables and tags are ordinary data files, so KubeJS (or a datapack) can change them as usual. Entity
types in the tag `vanillarailways:ignored_carts` are ignored by stations, signals and junction routing.

## Configuration

`config/vanillarailways-common.toml`: departure speed of unpowered carts, routing and section size limits, signal
reservation time and more. Every value can also be overridden from scripts with `VanillaRailways.setSetting`.

## Building

You need Java 17 or newer to run Gradle; the mod is compiled for Java 17 (Gradle downloads a matching JDK
automatically if none is installed).

```sh
./gradlew build
```

The mod jar is written to `build/libs/`. `./gradlew runClient` starts a development client with the mod;
`./gradlew runClient -PwithCompatMods` also loads Little Logistics, Railcraft Reborn and KubeJS.

`./gradlew runGameTestServer` runs the automated tests (routing, re-routing after track changes, signal sections,
stopping and departing carts, signals, schedules, sign rails, curve shapes and limits, curve placement, carts
riding curves and slopes, data files).

## License

[MIT](LICENSE) © 2026 Travelboy22
