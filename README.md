# Vanilla Railways (Forge 1.20.1)

Create-style railway logistics on vanilla rails: named stations, train schedules, OpenTTD-style semaphore signals (block, pre-signals, path signals),
junctions that route every train to its next station by themselves, Create-style curved and sloped track that
any minecart can ride, and its own trains: a coal-fired steam locomotive with tender, cargo wagons and passenger
coaches, plus trains you build yourself from blocks on Train Frames.

It works with anything that rides vanilla rails: vanilla minecarts and furnace minecarts, Little Logistics
locomotives and trains, Railcraft Reborn locomotives and linked trains, and other mods' minecart-based vehicles.

This branch is the **Minecraft 1.20.1 / Forge** version. The NeoForge 1.21.1 version is on the [`1.21.1` branch](../../tree/1.21.1).

## Blocks and items

Stations, signals and junctions are ordinary-looking vanilla rails with a small sign standing at one edge. Hold
the sign and right-click a plain rail to make one: the sign goes on the edge nearest to where you clicked. Sneak +
right-click with an empty hand takes the sign off again and leaves a plain rail.

Every sign is built of wood: its post, frame and hood are made of the wood it was crafted from, in any of the eleven
vanilla woods (oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, bamboo, crimson, warped). A Station Sign
takes the wood of the wooden sign it is crafted from; Signals and Junction Signs take the wood of their planks
(redstone torch + iron ingot + planks; compass + iron ingot + planks), and the other signal types keep the wood of the
signal they are made from. Craft any sign together with one plank to change its wood. Planks of other mods give
spruce, and so do signs from versions before 1.2.

- **Station Sign:** goes on a straight rail. Right-click the station rail to name it; the name shows on the plaque.
  A train whose next stop has this name stops on it, waits for the stop's conditions and leaves. A comparator reads
  0 with no train and 1-15 (cargo fill) while a train waits.
- **Station Board:** a framed chalkboard that shows the nearest station (within ten blocks), the trains on its line
  with where each is heading (trains coming to this station first, with their distance), and every station on the line.
  Boards side by side and stacked, facing the same way, join into one board up to three by three.
- **Junction Sign:** goes on the rail where three or four rails meet (T-junctions and crossings). For every passing
  train the rail sets itself towards the shortest route to that train's next station. Carts without a schedule go
  straight on, or turn when the junction is powered. The cars behind a locomotive always follow the way the first
  car took. The plate on the sign shows which way the junction is set, drawn as seen from where you stand, so it
  reads correctly from both sides.
- **Signals** go on a straight rail and look like old semaphore signals: a post at the rail's edge with an arm
  facing the trains it stops. Arm level = stop, arm lowered = clear. Look along the track in the direction of the
  trains it should stop when you place it; right-click a one-way signal to turn it around. A section is every rail up
  to the next signals, including branches through junctions. Comparator: 15 while the signal shows stop. The six
  types follow OpenTTD's signals. Post and arm are the signal's wood with iron fittings; an inlaid strip of another
  wood near the tip of the arm tells the types apart:
  - **Block Signal** (birch strip): a train may enter the section ahead only when no other train is in it. Add a
    second one to the same rail to guard both directions.
  - **Entry Pre-Signal** (bamboo strip): as a block signal, and also stop while every exit signal at the far end of its
    section shows stop. Put it in front of a station throat so trains wait outside while all platforms are full.
  - **Exit Pre-Signal** (cherry strip): a block signal that entry and combo signals behind it look at. Put one at the end of
    each platform.
  - **Combo Pre-Signal** (bamboo + cherry strips): an entry and an exit signal in one, for chains of pre-signals.
  - **Path Signal** (warped strip): a train reserves only the path it will take, up to the next signal facing it (or a dead
    end), so several trains can use one junction area at once as long as their paths do not cross. Reserved rails are
    given back as soon as the train has passed them. Trains may pass a path signal from behind.
  - **One-Way Path Signal** (warped strip + birch arrow): a path signal that can never be passed from behind.

  Crafting: Signal (Block Signal) + yellow dye = Entry, + pink dye = Exit, + both = Combo; Signal + redstone + lapis
  = Path Signal, + an arrow = One-Way Path Signal. Using a different signal on an existing signal rail swaps its type.
  Trains are never routed backwards through a one-way signal, and with schedules they prefer a free platform when
  the nearest one is taken (within 48 rails of extra travel).
- **Train Schedule:** use it in the air to edit the stops; use it on a cart or locomotive to give the whole train
  the schedule; sneak-use to copy a train's schedule onto the item. Station names may contain `*` as a wildcard.

## Trains

Vanilla Railways trains are made of cars one block long. Ready-made cars are one block wide and at most two blocks
high, so they fit any track a minecart fits; built cars can be up to three wide and three high (see below). The ready-made stock is modelled on the first steam railways of 1825-1830 (Locomotion No. 1,
Rocket and the Liverpool and Manchester Railway): wooden frames and wagons, iron-tyred spoked wheels, and a
locomotive whose inclined cylinders drive its large front wheels. Every wheel turns with the distance the train
travels, and the locomotive's connecting rods move with its driving wheels. The leading car moves with ordinary minecart rail physics, so every station, signal, junction
and curve works with it; every car behind it is placed exactly on the path the leader travelled. Cars cannot drift
apart, bunch up or derail on corners.

- **Steam Locomotive** (two cars: boiler and cab), with a copper boiler framed with iron. Craft it with an exposed,
  weathered or oxidized copper block for a boiler of that copper. Recipe: a blast furnace
  between two copper blocks, iron bars for the chimney, iron ingots and a minecart. Burns any furnace fuel from its firebox (sneak-use the cab) and from
  **Coal Tenders** in the train, which hoppers can fill. Without fuel it coasts to a stop.
  Extra locomotive fuels (for example from mods whose fuel doesn't burn in a vanilla furnace) come from data files
  `data/<namespace>/locomotive_fuels/*.json` (`{"values": [{"item": "...", "burn_time": 1200}, {"tag": "...", "burn_time": 1600}]}`)
  and from the item tag `vanillarailways:locomotive_fuels` (1600 ticks). TerraFirmaCraft's coals are included.
- **Passenger Coach** looks: craft it with a dye for cushions of that colour, with planks for panels of that wood,
  or with shears for bare wooden benches (the shears stay). Vehicles keep their look when picked up.
- **Cargo Wagon** (with a barrel standing in it): 27 slots, loaded and unloaded by hoppers. Counts as cargo for station conditions and comparators.
- **Passenger Coach**: one seat.
- **Coupler**: use on a car, then on a car of another train, to couple them (ends at most two rails apart). Sneak-use to
  uncouple. Stock placed right next to the end of another train couples by itself.
- **Train Frame** and **Train Controls**: put frames on plain straight rails and build on each frame in a T: one block
  on the frame, then up to two rows of three blocks above it (left, middle and right of the track). Put
  the controls on one of them facing the way to drive, and right-click the controls. A single plain rail between frames
  makes two coupled cars. Chests, barrels and other storage keep their items (reachable on the train and by hoppers);
  stairs and slabs are seats. A built car stands on a wooden underframe with four spoked wheels. Built trains need no fuel. Sneak-use a built train with an empty hand to take it apart:
  it stops centred on its rails and turns back into blocks.

**Naming.** Use a renamed name tag on any car to name the train; the name shows while driving and on Station Boards.

**Driving.** Right-click the locomotive cab or the Train Controls. W drives forwards and S backwards (pressing
against the way the train moves brakes it, then it sets off the other way); no key keeps the speed. A and D choose left or right at the next junction. Speed, fuel and the next junction are
shown above the hotbar. Driving pauses the train's schedule until the driver gets out.

**Automatic running.** A train with a schedule and an engine drives itself. It looks ahead along the track and brakes
in time for its next station, a signal that would hold it, another train, and the end of the line. Scheduled trains
keep the chunks around them and the track ahead loaded (config `rollingStock.loadChunks`), like Create trains,
also after the world is reloaded. A train that has finished its schedule, or a steam locomotive without fuel, lets
its chunks unload.

## The Railway Handbook

An in-game guide book made with [Patchouli](https://modrinth.com/mod/patchouli), which is a **required
dependency** (the CurseForge app installs it automatically). Craft it from a Book and any Vanilla Railways sign or
signal: the sign stays in the crafting grid, like the milk buckets in a cake. The book is never given on join.

It has a category for every part of the mod with its recipes, and a Tasks category: five short tasks (build a
station, give a train a schedule, see a junction route a train, and so on) whose goals are the mod's advancements
(criterion `vanillarailways:railway`). Each task unlocks the next one in the book, and finishing a task gives a small
reward (an advancement reward loot table under `vanillarailways:tutorials/`). The pre-signal and path signal pages
unlock once you have built a block signal.

The Kinds of Rail entry lists every rail type in the game, including types added by a modpack, with its smallest
curve radius, steepest climb, longest piece and top speed. The same numbers show in the tooltip of every rail item.
Trains That Run Themselves explains schedules that wait for full or empty cargo.

The recipe (`vanillarailways:railway_handbook`, type `vanillarailways:crafting_shapeless_keep_catalyst`, with
`"book"` naming the Patchouli book) and the catalyst tag `vanillarailways:guide_catalysts` are data files that
modpacks can change.

## Curved and sloped track

Build track like Create: hold rails (powered rails, or any rail type a modpack adds) and right-click the end of a track, then aim where the track
should arrive. A preview follows your crosshair, green with the length and rail cost, or red with the reason
(too sharp, too steep, too long, blocked, not enough rails). Right-click to build; the track arrives heading the way
you look, snapped to 8 directions (sneak flips it). Left-click (or sneak + right-click the air) cancels.

- Wide curves (smallest radius 7), 45-degree diagonals, S-bends and smooth slopes up to 1 block up per 2 across that
  ease in and level out. Pieces up to 32 blocks. These limits are in the config, and every kind of rail can have
  its own (see Custom rails below).
- Drawn with the texture of the rail they were laid with.
- Costs about one rail per block (free in creative; other rail types can cost more or less); breaking either end
  drops the rails.
- Every minecart rides them: vanilla carts (with riders), furnace carts, Little Logistics and Railcraft Reborn trains.
  Slopes speed carts up or slow them down, powered pieces push, each rail type's top speed applies, coupled cars
  keep their gap.
- Routing and signal sections work across curves. Station, signal and junction rails go on the normal rails between
  curves.
- Operators can also build pieces with `/vanillarailways curve <from> <dir> <to> <dir> [rail type]`, e.g.
  `/vanillarailways curve 0 64 0 s 14 64 14 w minecraft:powered_rail`.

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

### Custom rails

Modpacks can add new kinds of rail with a KubeJS startup script. Each one is a real rail block (with corners and
slopes like vanilla's, tagged `minecraft:rails`) that also works with curves, stations, signals and junctions. Every
setting is optional:

```js
// kubejs/startup_scripts/copper_rail.js
StartupEvents.registry('block', event => {
  event.create('copper_rail', 'vanillarailways:rail')
    .displayName('Copper Rail')
    .railTexture('kubejs:block/copper_rail')          // straight rail and curve pieces (default kubejs:block/copper_rail)
    .cornerTexture('kubejs:block/copper_rail_corner') // 90-degree corner (default: the rail texture + _corner)
    .curveTexture('kubejs:block/copper_rail')         // only if curves should look different
    .maxSpeed(0.25)        // top speed in blocks per tick, locomotives included (vanilla rail: 0.4)
    .acceleration(0)       // push every tick in the direction of travel, like an always-on powered rail
    .friction(1)           // speed is multiplied by this every tick (1 = no extra drag, 0.95 = sticky)
    .corners(true)         // may form vanilla-style corners
    .slopes(true)          // may go up and down blocks vanilla-style
    .curves(true)          // may be laid as curve pieces
    .curveMinRadius(12)    // tightest horizontal curve, in blocks (default: config, 7)
    .curveMaxSlope(0.25)   // steepest curve gradient, height per block (default: config, 0.5; 0 = level only)
    .curveMaxLength(32)    // longest curve piece (default: config, 32)
    .curveCost(0.5)        // rails a curve costs per block of length (1 = one per block)
})
```

The usual block-builder settings (hardness, sound, `displayName`, tags) work too. Put the textures in
`kubejs/assets/kubejs/textures/block/` (16x16, like vanilla's `rail.png` and `rail_corner.png`). Recipes are
ordinary KubeJS recipes:

```js
// kubejs/server_scripts/copper_rail_recipe.js: 6 copper + 1 stick make 32 copper rails
ServerEvents.recipes(event => {
  event.shaped('32x kubejs:copper_rail', ['C C', 'CSC', 'C C'], { C: 'minecraft:copper_ingot', S: 'minecraft:stick' })
})
```

A complete example with textures is in [`examples/kubejs`](examples/kubejs).

Server scripts can change any rail type's settings while the game runs, vanilla's own rails included (changes are
undone on `/reload` before the scripts run again):

```js
VanillaRailways.railType('minecraft:rail').curveMinRadius = 5       // tighter curves for plain rail
VanillaRailways.railType('kubejs:copper_rail').maxSpeed = 0.3
VanillaRailways.railTypes()                                          // ['minecraft:rail', 'minecraft:powered_rail', ...]
```

Other mods can do the same in Java: register a `RailType` with `RailTypes.register(...)` and make the block a
`CustomRailBlock`.

Recipes, loot tables and tags are ordinary data files, so KubeJS (or a datapack) can change them as usual. Entity
types in the tag `vanillarailways:ignored_carts` are ignored by stations, signals and junction routing.

## Configuration

`config/vanillarailways-common.toml`: departure speed of unpowered carts, routing and section size limits, signal
reservation time, train top speed, acceleration, braking, the longest built train and chunk loading, and more. Every value can also be overridden from scripts with `VanillaRailways.setSetting`.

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
