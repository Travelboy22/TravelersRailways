# Traveler's Railways (Forge 1.20.1)

Create-style railway logistics on vanilla rails: named stations, train schedules, semaphore signals in the OpenTTD
style (block signals, pre-signals and path signals), junctions that send every train towards its next station by
themselves, curved and sloped track that any minecart can ride, and trains of its own: a coal-fired steam locomotive
with tender, cargo wagons and passenger coaches, plus trains you build yourself from blocks on Train Frames.

It works with anything that rides vanilla rails: vanilla minecarts and furnace minecarts, Little Logistics
locomotives and trains, Railcraft Reborn locomotives and linked trains, and other mods' minecart-based vehicles.

This branch is the **Minecraft 1.20.1 / Forge** version. The NeoForge 1.21.1 version is on the
[`1.21.1` branch](../../tree/1.21.1).

## Contents

- [Requirements](#requirements)
- [Blocks and items](#blocks-and-items)
- [Trains](#trains)
- [Curved and sloped track](#curved-and-sloped-track)
- [Schedules and wait conditions](#schedules-and-wait-conditions)
- [The Railway Handbook](#the-railway-handbook)
- [Compatibility](#compatibility)
- [For modpack makers](#for-modpack-makers)
- [Building from source](#building-from-source)
- [License and credit](#license-and-credit)

## Requirements

- Minecraft 1.20.1 with Forge 47.4 or newer.
- [Patchouli](https://modrinth.com/mod/patchouli) (required, for the Railway Handbook). The CurseForge app installs it
  automatically.
- Optional: KubeJS 2001 (with Rhino and Architectury), Little Logistics, Railcraft Reborn. Traveler's Railways runs the same
  without them.

## Blocks and items

Stations, signals and junctions are ordinary-looking vanilla rails with a small sign standing at one edge. Hold the
sign and right-click a plain rail to make one: the sign goes on the edge nearest to where you clicked. Sneak and
right-click with an empty hand to take the sign off again; a plain rail is left behind.

Every sign is built of wood: its post, frame and hood are made of the wood it was crafted from, in any of the eleven
vanilla woods (oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, bamboo, crimson, warped). A Station
Sign takes the wood of the wooden sign it is crafted from; Signals and Junction Signs take the wood of their planks,
and the other signal types keep the wood of the signal they are made from. Craft any sign together with one plank to
change its wood. Planks from other mods give spruce, and so do signs from versions before 1.2.

| Block or item | Recipe | What it does |
|---|---|---|
| Station Sign (2) | any wooden sign + iron ingot | Turns a straight rail into a station. Right-click the rail to name it. |
| Station Board (2) | planks around black dye (2 rows) | A chalkboard that lists the nearest station, its trains and the line. |
| Junction Sign (2) | compass + iron ingot + planks | Turns a rail where three or four rails meet into a junction that routes trains. |
| Signal (Block Signal) (2) | redstone torch + iron ingot + planks | Holds trains while the section ahead is taken. |
| Entry, Exit and Combo Pre-Signals | Signal + yellow dye, pink dye, or both | Pre-signals for station throats and platforms. |
| Path Signal | Signal + redstone + lapis lazuli | Reserves only the path a train takes. |
| One-Way Path Signal | Path Signal + arrow | A path signal that can't be passed from behind. |
| Train Schedule | paper + ink sac + rail | Holds a list of stops and wait conditions. |
| Coupler | chain + iron ingot + iron nugget | Couples and uncouples trains. |
| Steam Locomotive | copper blocks, blast furnace, iron bars, iron, minecart | Ready-made locomotive (boiler and cab). |
| Coal Tender | iron ingots around a minecart | Carries fuel. |
| Cargo Wagon | planks, chest, iron ingots, minecart | 27 slots of cargo. |
| Passenger Coach | planks, glass pane, wooden slabs, minecart | One seat. |
| Train Frame (2) | iron ingots over iron nuggets | One car of a built train. |
| Train Controls | lever, gold nuggets, redstone, iron, planks | Drives a built train. |
| Railway Handbook | book + any sign or signal (the sign stays) | The in-game guide. |

(2) means the recipe makes two. Every recipe is an ordinary data file and shows in the handbook and in recipe viewers.

- **Station Sign:** goes on a straight rail. Right-click the station rail to name it; the name shows on the plaque.
  A train whose next stop has this name stops on it, waits for the stop's conditions and leaves. A comparator reads
  0 with no train and 1 to 15 (cargo fill) while a train waits.
- **Station Board:** a framed chalkboard that shows the nearest station (within ten blocks), the trains on its line
  with where each is heading (trains coming to this station first, with their distance), and every station on the
  line. Boards placed side by side and stacked, facing the same way, join into one board of up to three by three;
  larger groups split into separate boards.
- **Junction Sign:** goes on the rail where three or four rails meet (T-junctions and crossings). For every passing
  train the rail sets itself towards the shortest route to that train's next station. Carts without a schedule go
  straight on, or turn when the junction is powered. The cars behind a locomotive always follow the way the first car
  took. The plate on the sign shows which way the junction is set, drawn as seen from where you stand. Placing it
  says how many ways lead out ("Only 2 rails lead here" means a rail beside it doesn't point into it). A rail laid
  next to a junction is turned to face it, unless it is already joined at both ends to other track. A Junction Sign
  can also go on the rail block where a switch's curve starts (see [Switches](#switches)).

  Building one, step by step: lay the main line; lay the branch so it meets the line at a T, its last rail right
  beside a rail of the line; use the Junction Sign on the rail of the line where they meet; give the trains
  schedules.
- **Signals** go on a straight rail and look like early semaphore signals: a post at the rail's edge with an arm
  facing the trains it stops. Arm level means stop, arm lowered means clear. Look along the track in the direction of
  the trains it should stop when you place it; right-click a one-way signal to turn it around. A section is every
  rail up to the next signals, including branches through junctions. A comparator reads 15 while the signal shows
  stop. While a train is in the section ahead, the signal gives out redstone into the block it stands on (strongly,
  as a lever on it would) and on the side of its post; not along the track. An inlaid strip of another wood near the tip of the arm tells the six types apart:
  - **Block Signal** (birch strip): a train may enter the section ahead only when no other train is in it. Add a
    second one to the same rail to guard both directions.
  - **Entry Pre-Signal** (bamboo strip): like a block signal, and also shows stop while every exit signal at the far
    end of its section shows stop. Put it in front of a station throat so trains wait outside while all platforms
    are full.
  - **Exit Pre-Signal** (cherry strip): a block signal that entry and combo signals behind it look at. Put one at the
    end of each platform.
  - **Combo Pre-Signal** (bamboo and cherry strips): an entry and an exit signal in one, for chains of pre-signals.
  - **Path Signal** (warped strip): a train reserves only the path it will take, up to the next signal facing it (or
    a dead end), so several trains can use one junction area at once as long as their paths don't cross. Reserved
    rails are given back as soon as the train has passed them. Trains may pass a path signal from behind.
  - **One-Way Path Signal** (warped strip and birch arrow): a path signal that can never be passed from behind.

  Using a different signal on an existing signal rail swaps its type. Trains are never routed backwards through a
  one-way signal, and scheduled trains prefer a free platform when the nearest one is taken (within 48 blocks of
  extra travel, config `routing.freeDetour`).
- **Train Schedule:** use it in the air to edit the stops; use it on a cart or locomotive to give the whole train the
  schedule; sneak-use it to copy a train's schedule onto the item. Station names may contain `*` as a wildcard.

## Trains

Traveler's Railways trains are made of cars one block long. Ready-made cars are one block wide and at most two blocks
high, so they fit any track a minecart fits; built cars can be up to three wide and three high. The ready-made stock
is modelled on the first steam railways of 1825 to 1830: wooden frames and wagons, iron-tyred spoked wheels, and a
locomotive whose inclined cylinders drive its large front wheels. Every wheel turns with the distance the train
travels, and the locomotive's connecting rods move with its driving wheels. The leading car moves with ordinary
minecart rail physics, so every station, signal, junction and curve works with it; every car behind it is placed
exactly on the path the leader travelled, so cars can't drift apart, bunch up or derail on corners.

- **Steam Locomotive** (two cars: boiler and cab), with a copper boiler framed with iron. Recipe: a blast furnace
  between two copper blocks, iron bars for the chimney, iron ingots and a minecart. Craft it with an exposed,
  weathered or oxidized copper block for a boiler of that copper (any item in the tags `travelersrailways:boiler/...`),
  or with a plain copper block to make it new again. It burns any furnace fuel from its firebox (sneak-use the cab)
  and from **Coal Tenders** in the train, which hoppers can fill. Without fuel it coasts to a stop.
- **Coal Tender:** holds fuel for the locomotive in front of it. Hoppers can fill it.
- **Cargo Wagon** (with a barrel standing in it): 27 slots, loaded and unloaded by hoppers. Counts as cargo for
  station conditions and comparators.
- **Passenger Coach:** one seat. Craft it with a dye for wool cushions of that colour, with planks for panels, roof
  and posts of that wood, or with shears for bare wooden benches (the shears stay). Vehicles keep their look when
  picked up.
- **Coupler:** use it on a car, then on a car of another train, to couple them (ends at most 2.6 blocks apart,
  config `rollingStock.couplerReach`). Sneak-use to uncouple. Stock placed right next to the end of another train
  couples by itself.
- **Train Frame** and **Train Controls:** put frames on plain straight rails and build on each frame in a T: one
  block on the frame, then up to two rows of three blocks above it (left, middle and right of the track). Put the
  controls on one of them facing the way to drive, and right-click the controls. A single plain rail between frames
  makes two coupled cars. Chests, barrels and other storage keep their items (reachable on the train and by hoppers);
  stairs and slabs are seats. Work blocks keep working: crafting tables, anvils, smithing tables, grindstones,
  stonecutters, looms and cartography tables open, furnaces keep cooking and glow while they burn, and cauldrons and
  composters can be used. A built car stands on a wooden underframe with four spoked wheels. Built trains need no
  fuel. Sneak-use a built train with an empty hand to take it apart: it stops centred on its rails and turns back
  into blocks. Where that can't be done (off the rails, on a curve, not on plain rail, or no room for the blocks),
  sneak-use it again within a few seconds to pack it up into items instead: every block, the contents of its
  storage and its Train Frames drop where it stands. Blocks in the tag `travelersrailways:not_train_movable` are
  never picked up.

**Rails under trains.** The rail under any car of a Traveler's Railways train can't be broken, and neither can the
end block of a curve piece while anything rides that piece, so a train is never left hanging in the air.

**Naming.** Use a renamed name tag on any car to name the train. The name shows while driving and on Station Boards.

**Driving.** Right-click the locomotive cab or the Train Controls. W drives forwards and S backwards (pressing against
the way the train moves brakes it first); with no key pressed the train keeps its speed. A and D choose left or right
at the next junction. Speed, fuel and the next junction show above the hotbar. Driving pauses the train's schedule
until the driver gets out.

**Automatic running.** A train with a schedule and an engine drives itself. It looks ahead along the track and brakes
in time for its next station, a signal that would hold it, another train and the end of the line, and speeds up
again once the way is clear. Scheduled trains keep the chunks around them and the track ahead loaded (config
`rollingStock.loadChunks`), also after the world is reloaded. A train that has finished its schedule, or a steam
locomotive without fuel, lets its chunks unload.

## Curved and sloped track

Build track the way Create does: hold rails (any rail type, including ones a modpack adds) and right-click the end
of a track, then aim where the track should arrive. A preview follows your crosshair, green with the length and rail
cost, or red with the reason (too sharp, too steep, too long, blocked, not enough rails). Right-click to build; the
track arrives heading the way you look, snapped to eight directions (sneak flips it). Left-click, or sneak and
right-click the air, to cancel.

- Wide curves, 45 degree diagonals, S-bends and smooth slopes up to 1 block up per 2 across that ease in and level
  out. Each kind of rail has its own limits: plain rail curves down to a radius of 7 (see the
  Kinds of Rail entry in the handbook or the rail's tooltip). A modpack's own rails can have other limits.
- Drawn with the texture of the rail they were laid with.
- Costs about one rail per block (free in creative); breaking either end drops the rails that are left.
- Every piece is made of as many sections as the rails it cost. Left-click the track to break out one section: it
  drops one rail and leaves a gap that trains stop before. Right-click the gap holding that kind of rail to put the
  section back. Breaking the last section removes the piece. A section a train is on can't be broken. The section
  you point at is outlined; sneak and left-click to break the whole curve at once, with any curve built on from it.
  A curve can carry on from another curve (a branch, or a curve from a cut or diagonal end) only once;
  after that, lay a rail block before curving again.
- To turn a curve off somewhere else, break out a section where the new track should leave it, then sneak and
  right-click the gap holding that kind of rail. An end block goes in the gap and the piece becomes two that meet
  there. Break away the half you don't want and lay a new curve from the end block.
- A straight, level run along north/south or east/west, with solid ground under every block, is laid as ordinary
  rail blocks instead of a curve piece, one per block. Each can be broken, replaced or turned into a station,
  signal or junction on its own. Over a gap or on a slope it stays a curve piece. Pick-block on a curve end
  gives its rail.
- Every minecart rides them: vanilla carts (with riders), furnace carts, Little Logistics and Railcraft Reborn trains.
  Slopes speed carts up or slow them down, powered pieces push, each rail type's top speed applies, and coupled cars
  keep their gap.
- Routing and signal sections work across curves. Station, signal and junction rails go on the normal rails between
  curves.

### Switches

Where track splits gradually, as on a real railway, the end block where the branch leaves is a **switch**:

- **Off a line of rails:** hold rails, sneak-right-click a rail in the middle of a straight line, and aim where the
  branch goes. The curve leaves along the line and bends away; the line carries straight on beside it. Plain rails can
  be laid straight on from a curve's end block through the curve's first blocks, so the line can also be laid after.
- **Off a curve (a wye):** hold rails and sneak-right-click a curve where the branch should leave. The curve is split
  there into two pieces that keep exactly the shape it had, and new track starts from that point along the curve, the
  way you look. Aim where it goes and right-click.
- A switch routes trains by itself, like a junction: each scheduled train goes towards its next stop; carts without a
  schedule go straight on, and take the branch while the switch's block is powered. Trains coming off a leg join the
  trunk. Drivers pick with A and D.
- Use a Junction Sign on a switch's rail end block (for a branch off a curve, on the ground where it splits) to show
  which way it is set; sneak-right-click there with an empty hand to take it off. Signal sections run through switches and their curves; put signals on the plain rails around them.
- Operators can build pieces with `/travelersrailways curve <from> <dir> <to> <dir> [rail type]`, for example
  `/travelersrailways curve 0 64 0 s 14 64 14 w minecraft:powered_rail`.

## Schedules and wait conditions

A schedule is a list of stops. All conditions of a stop must be true before the train leaves; a stop without
conditions is only passed through. The conditions are: wait time, cargo full, cargo empty, cargo idle for a time,
redstone on, redstone off, a train at another station, no train at another station, and script conditions (KubeJS).

Cargo means every item and fluid storage of the train's cars, except locomotives and furnace carts (their
inventories hold fuel).

## The Railway Handbook

An in-game guide book made with Patchouli. Craft it from a Book and any Traveler's Railways sign or signal: the sign
stays in the crafting grid, like the milk buckets in a cake. The book is never given on join.

It has a category for every part of the mod with its recipes, and a Tasks category: short tasks (build a station,
give a train a schedule, see a junction route a train, and so on) whose goals are the mod's advancements. Each task
unlocks the next one, and finishing a task gives a small reward. The pre-signal and path signal pages unlock once you
have built a block signal. The Kinds of Rail entry lists every rail type in the game, including types a modpack adds,
with its smallest curve radius, steepest climb, longest piece and top speed.

## Compatibility

The core uses the loader's rail hooks (`getRailDirection(..., cart)` and `onMinecartPass`), so every
`AbstractMinecart`-based entity is routed, stopped and released. Optional integrations, active only when the other
mod is installed:

- **Little Logistics:** chained cars count as one train; locomotives are held with Little Logistics' own stall
  mechanism and drive off on their own.
- **Railcraft Reborn:** linked trains count as one train; locomotives are idled while held and resume by themselves.
  Its turnout and wye tracks are junctions for routing, signal sections and look-ahead: a train with a schedule has
  the switch thrown its way just before it gets there (a switch with a Switch Lever, Motor or Router beside it is left
  to Railcraft).
- **TerraFirmaCraft:** its coals burn in the steam locomotive, and its plank woods give their own sign woods.
- **KubeJS:** see [For modpack makers](#for-modpack-makers).

Not possible on vanilla rails: Create's large curves. Scheduled trains only run forwards, so build loops or turning
loops at the ends of lines.

## For modpack makers

Everything below can be changed without touching the jar.

### Config: `config/travelersrailways-common.toml`

Gameplay values, the same for every player. The script key is the name to use with `TravelersRailways.setSetting`.

| Option | Default (range) | Script key | What it does |
|---|---|---|---|
| `trains.departSpeed` | 0.4 (0.0 to 2.0) | `departSpeed` | Speed (blocks per tick) given to unpowered carts when they leave a station or signal. Locomotives use their own power. |
| `trains.departGraceTicks` | 40 (1 to 1200) | `departGraceTicks` | After leaving a station, a train ignores that same station rail for this many ticks after its last car was seen on it. |
| `routing.maxEdgeLength` | 8192 (16 to 1000000) | `maxEdgeLength` | Longest stretch of rail (in blocks) followed between two junctions. |
| `routing.maxRouteJunctions` | 2048 (1 to 1000000) | `maxRouteJunctions` | Most junctions looked at when searching a route. |
| `routing.junctionPenalty` | 4 (0 to 10000) | `junctionPenalty` | Extra cost (in blocks) for every junction on a route, so simpler routes win ties. |
| `routing.trainMemoryTicks` | 12000 (20 to 1000000) | `trainMemoryTicks` | How long a junction remembers which way a train went, so the following cars take the same way. |
| `routing.freeDetour` | 48 (0 to 100000) | `junctionFreeDetour` | How much longer (in blocks) a free way to a matching station may be before a train waits for the shortest way instead. 0 always takes the shortest way. |
| `stations.boardRange` | 10 (1 to 32) | `stationBoardRange` | How far (in blocks) a Station Board looks for the station it belongs to. |
| `stations.boardRefreshTicks` | 40 (5 to 1200) | `stationBoardRefreshTicks` | Ticks between updates of what a Station Board shows. |
| `signals.maxSectionSize` | 4096 (1 to 1000000) | `maxSectionSize` | Most rail blocks in one signal section. |
| `signals.reservationTicks` | 60 (1 to 1200) | `reservationTicks` | How long a section stays reserved for a train that was just let through a signal (until its cars are inside). |
| `signals.signalUpdateInterval` | 10 (1 to 200) | `signalUpdateInterval` | Ticks between updates of a signal's red/green look and comparator output. |
| `curves.minRadius` | 7.0 (1.0 to 1000.0) | `curveMinRadius` | Smallest radius (in blocks) of a curve piece. |
| `curves.maxSlope` | 0.5 (0.05 to 1.0) | `curveMaxSlope` | Steepest gradient on a curve piece (blocks up per block across). Vanilla slopes are 1.0. |
| `curves.maxLength` | 32 (2 to 256) | `curveMaxLength` | Longest single curve piece, in blocks. |
| `rollingStock.topSpeed` | 0.4 (0.05 to 2.0) | `trainTopSpeed` | Top speed of Traveler's Railways trains (steam locomotives and built trains), in blocks per tick. The rail's own top speed also applies (vanilla rail: 0.4). |
| `rollingStock.acceleration` | 0.005 (0.0005 to 0.1) | `trainAcceleration` | How fast built trains (with Train Controls) speed up, in blocks per tick per tick. |
| `rollingStock.steamAcceleration` | 0.004 (0.0005 to 0.1) | `steamAcceleration` | How fast steam locomotives speed up, in blocks per tick per tick. |
| `rollingStock.braking` | 0.01 (0.001 to 0.2) | `trainBraking` | How fast trains slow down when braking, in blocks per tick per tick. |
| `rollingStock.maxBuiltLength` | 32 (1 to 256) | `trainMaxLength` | Most Train Frames (cars) in one built train. |
| `rollingStock.loadChunks` | true |  | Keep the chunks around running trains loaded, so scheduled trains keep going when no player is near. |
| `rollingStock.couplerReach` | 2.6 (1.0 to 8.0) | `couplerReach` | Furthest gap (in blocks, between the nearest ends) that the Coupler joins two trains across. |
| `rollingStock.wideCars` | true |  | Let built cars be a T of up to seven blocks (one on the frame, two rows of three above). Off: one block wide and two high. |
| `rollingStock.workBlocks` | true |  | Let work blocks on built trains work: crafting tables, anvils and other screens, furnaces that keep cooking, cauldrons and composters. |
| `rollingStock.trainNaming` | true |  | Let players name trains with name tags. |

### Config: `config/travelersrailways-client.toml`

Visuals, for each player on their own computer.

| Option | Default (range) | What it does |
|---|---|---|
| `trains.wheelDetailDistance` | 12.0 (0.0 to 256.0) | Within this distance (blocks) train wheels are drawn with full depth; further away with a lighter model. |
| `trains.wheelHideDistance` | 48.0 (0.0 to 512.0) | Beyond this distance (blocks) wheels and connecting rods are not drawn at all. |
| `trains.smoke` | true | Steam locomotives puff smoke from their chimney while running. |

### Tags

| Tag | Type | Default contents | What it does |
|---|---|---|---|
| `travelersrailways:guide_catalysts` | item | every sign and signal | Items that craft the Railway Handbook with a book (the item stays in the grid). |
| `travelersrailways:locomotive_fuels` | item | empty | Extra locomotive fuels; each burns 1600 ticks. |
| `travelersrailways:boiler/copper` | item | copper block, cut copper (and waxed) | Crafted with a locomotive: a new copper boiler. |
| `travelersrailways:boiler/exposed_copper` | item | exposed copper blocks | Crafted with a locomotive: an exposed copper boiler. |
| `travelersrailways:boiler/weathered_copper` | item | weathered copper blocks | Crafted with a locomotive: a weathered copper boiler. |
| `travelersrailways:boiler/oxidized_copper` | item | oxidized copper blocks | Crafted with a locomotive: an oxidized copper boiler. |
| `travelersrailways:cushion_removers` | item | shears, `#forge:shears` | Crafted with a coach: bare wooden benches (the item stays). |
| `travelersrailways:not_train_movable` | block | beds, portals, piston parts | Blocks a Train Frame never picks up. |
| `travelersrailways:ignored_carts` | entity type | empty | Carts that stations, signals and junction routing ignore. |

Item tags live in `data/<namespace>/tags/items/`, block tags in `data/<namespace>/tags/blocks/`.

### Data files

- **Locomotive fuels:** `data/<namespace>/locomotive_fuels/*.json` adds fuels with their own burn time, for example
  fuels from mods that don't burn in a vanilla furnace. Every file in every namespace is read. TerraFirmaCraft's coals
  are included by default.

  ```json
  { "values": [
      { "item": "tfc:ore/bituminous_coal", "burn_time": 1600 },
      { "tag": "c:coal_coke", "burn_time": 3200 }
  ] }
  ```
- **Recipes:** every recipe is a data file under `data/travelersrailways/recipes/`. Four recipe types are the mod's
  own:

  | Type | Fields | Used for |
  |---|---|---|
  | `travelersrailways:crafting_wood_sign` | shapeless: `ingredients`, `result` | Signs and signals; the wood comes from the planks or sign in the grid. |
  | `travelersrailways:crafting_shapeless_keep_catalyst` | `ingredients`, `catalyst`, `book` | The handbook; the catalyst stays in the grid. |
  | `travelersrailways:crafting_special_sign_rewood` | none | Any sign + one plank changes its wood. |
  | `travelersrailways:crafting_special_stock_restyle` | none | Coach cushions and panels, locomotive copper. |
- **Advancements and rewards:** the tutorial advancements are under `data/travelersrailways/advancements/tutorials/` and their
  reward loot tables under `data/travelersrailways/loot_tables/tutorials/`.

### KubeJS

KubeJS is optional. With KubeJS 2001 installed, Traveler's Railways adds recipe schemas, a binding, events, a
block type and an item type. Changes made from server scripts are undone on `/reload`, before the scripts run again.

**Recipe schemas** (`event.recipes.travelersrailways.<type>`):

```js
ServerEvents.recipes(event => {
  // a sign recipe: the wood comes from the oak sign
  event.recipes.travelersrailways.crafting_wood_sign('2x travelersrailways:station_sign',
    ['minecraft:oak_sign', 'minecraft:copper_ingot'])
  // a book recipe that leaves the catalyst in the grid
  event.recipes.travelersrailways.crafting_shapeless_keep_catalyst('travelersrailways:railway_handbook',
    ['minecraft:book', 'minecraft:rail'], 'minecraft:rail')
  // the special recipes take no arguments
  event.recipes.travelersrailways.crafting_special_sign_rewood()
  event.recipes.travelersrailways.crafting_special_stock_restyle()
})
```

**Binding** `TravelersRailways` (server scripts):

| Method | What it does |
|---|---|
| `setSetting(key, value)`, `getSetting(key)`, `resetSetting(key)`, `resetSettings()`, `getSettingKeys()` | Override config values while the game runs (keys in the config table above). |
| `railType(id)`, `railTypes()` | Read or change a rail type's curve limits and speeds. |
| `setSchedule(cart, stops)`, `clearSchedule(cart)`, `getSchedule(cart)`, `hasSchedule(cart)` | Give a train a schedule, or read it. |
| `getCurrentStop(cart)`, `getCurrentStopIndex(cart)`, `setCurrentStopIndex(cart, i)` | The stop the train is heading for. |
| `scheduleItem(stops)` | A Train Schedule item, for recipes or loot. |
| `getTrainCars(cart)`, `getTrainId(cart)`, `getTrainName(cart)`, `setTrainName(cart, name)`, `getTrainSpeed(cart)` | Trains. |
| `getStations(level)`, `getStationName(level, pos)`, `setStationName(level, pos, name)` | Stations. |
| `findRoute(level, junction, enteredFrom, station)`, `rebuildNetwork(level)` | Routing. |

```js
TravelersRailways.setSetting('trainTopSpeed', 0.6)
TravelersRailways.setSchedule(cart, [
  { station: 'Mine*', conditions: [{ type: 'cargo_full' }] },
  { station: 'Smeltery', conditions: [{ type: 'cargo_empty' }, { type: 'time', seconds: 5 }] }
])
TravelersRailways.railType('minecraft:rail').curveMinRadius = 5
```

Condition types: `time`, `cargo_full`, `cargo_empty`, `cargo_idle` (`ticks` or `seconds`), `redstone_on`,
`redstone_off`, `station_occupied`, `station_free` (`text`: station name), `custom` (`text`: id).

**Events** (`TravelersRailwaysEvents`, server scripts):

| Event | Can change | When |
|---|---|---|
| `trainArrived` | | A scheduled train stopped at a station (`station`, `pos`, `cart`, `cars`, `nextStop`). |
| `trainDeparted` | | A scheduled train left a station. |
| `junctionRoute` | `exit` | A cart reached a junction (`target`, `exits`, `enteredFrom`). |
| `customCondition(id)` | `met` | A train waits on a script condition with this id. |
| `trainAssembling` | cancel | Train Frames are about to become a built train (`controls`, `player`, `cars`). |
| `trainCoupling` | cancel | Two trains are about to be coupled (`first`, `second`, `firstCars`, `secondCars`). |
| `trainNaming` | `name`, cancel | A player names a train with a name tag (`car`, `player`, `name`). |

```js
TravelersRailwaysEvents.trainArrived(e => console.info(`${e.cars.size()} cars at ${e.station}`))
TravelersRailwaysEvents.junctionRoute(e => { if (e.target == 'Depot') e.exit = 'west' })
TravelersRailwaysEvents.customCondition('is_day', e => { e.met = e.level.isDay() })
TravelersRailwaysEvents.trainAssembling(e => { if (e.cars > 8) e.cancel() })
TravelersRailwaysEvents.trainCoupling(e => { if (e.firstCars.size() + e.secondCars.size() > 12) e.cancel() })
TravelersRailwaysEvents.trainNaming(e => e.setName(e.name.toUpperCase()))
```

**New vehicles** (item type `travelersrailways:rolling_stock`, startup scripts): see
[Your own locomotives, tenders, wagons and coaches](#your-own-locomotives-tenders-wagons-and-coaches).

**New kinds of rail** (block type `travelersrailways:rail`, startup scripts). Each one is a real rail block, tagged
`minecraft:rails`, with corners and slopes like vanilla's, that also works with curves, stations, signals and
junctions. Every setting is optional:

```js
// kubejs/startup_scripts/copper_rail.js
StartupEvents.registry('block', event => {
  event.create('copper_rail', 'travelersrailways:rail')
    .displayName('Copper Rail')
    .railTexture('kubejs:block/copper_rail')          // straight rail and curve pieces
    .cornerTexture('kubejs:block/copper_rail_corner') // 90 degree corner (default: rail texture + _corner)
    .curveTexture('kubejs:block/copper_rail')         // only if curves should look different
    .maxSpeed(0.25)        // top speed in blocks per tick (vanilla rail: 0.4)
    .acceleration(0)       // push every tick, like an always-on powered rail
    .friction(1)           // speed multiplier every tick (1 = no extra drag)
    .corners(true)         // may form vanilla-style corners
    .slopes(true)          // may go up and down blocks
    .curves(true)          // may be laid as curve pieces
    .curveMinRadius(12)    // tightest curve, in blocks
    .curveMaxSlope(0.25)   // steepest curve gradient (0 = level only)
    .curveMaxLength(32)    // longest curve piece
    .curveCost(0.5)        // rails per block of curve
})
```

Put the textures in `kubejs/assets/kubejs/textures/block/` (16x16, like vanilla's `rail.png` and `rail_corner.png`).
A complete example with textures and a recipe is in [`examples/kubejs`](examples/kubejs).

### Your own locomotives, tenders, wagons and coaches

A modpack can add vehicles of its own. Each one works like one of the four standard vehicles it is based on: it
places, couples, carries cargo, seats passengers or burns fuel in the same way. It has its own item, name and look,
and a locomotive can have its own top speed and pull. Define one in either of two ways.

**KubeJS** (item type `travelersrailways:rolling_stock`, startup scripts):

```js
StartupEvents.registry('item', event => {
  event.create('gilded_engine', 'travelersrailways:rolling_stock')
    .base('steam_locomotive')            // steam_locomotive, coal_tender, cargo_wagon or passenger_coach
    .displayName('Gilded Engine')
    .models('kubejs:train/gilded_engine_front', 'kubejs:train/gilded_engine_cab') // front, then cab
    .topSpeed(0.5)                        // blocks per tick (default: rollingStock.topSpeed)
    .acceleration(0.006)                  // blocks per tick per tick (default: rollingStock.steamAcceleration)
    .description('Shown with Shift held') // default: the standard vehicle's
  event.create('jungle_coach', 'travelersrailways:rolling_stock')
    .base('passenger_coach')
    .displayName('Jungle Coach')
    .model('kubejs:train/jungle_coach')
    .benches(true)                        // draw the standard benches and cushions inside (default true)
})
```

Its item looks like the standard vehicle unless you give it a look of your own (`.texture(...)`, `.parentModel(...)`,
or your own `assets/kubejs/models/item/<name>.json`). Recipes are made as usual in server scripts.

**Without KubeJS:** a JSON file in `config/travelersrailways/rolling_stock/` (one vehicle, or an array of them), read
when the game starts:

```json
{
  "id": "mypack:jungle_coach",
  "base": "passenger_coach",
  "name": "Jungle Coach",
  "description": "A coach with stripped jungle log sides.",
  "models": ["mypack:train/jungle_coach"],
  "top_speed": 0.5,
  "acceleration": 0.006,
  "benches": true
}
```

`top_speed` and `acceleration` are for locomotives, `benches` for coaches; `name` is used when the language files
have no `item.mypack.jungle_coach`. The models, and the item model `assets/mypack/models/item/jungle_coach.json`
(for example `{"parent": "travelersrailways:item/passenger_coach"}`), go in a resource pack that the pack loads.

**Models.** Each car's body is a block model (`kubejs:train/jungle_coach` is the file
`assets/kubejs/models/train/jungle_coach.json`). A locomotive has two cars: give the front's model, then the cab's.
The wheels, connecting rods, the fire in the firebox and the coach benches are drawn as usual. To change only the
textures, take a standard model as the parent and replace some of its textures:

```json
{ "parent": "travelersrailways:train/passenger_coach",
  "textures": { "coach": "minecraft:block/stripped_jungle_log", "frame": "minecraft:block/jungle_planks" } }
```

| Standard model | Its textures |
|---|---|
| `travelersrailways:train/steam_locomotive_front` | `boiler`, `chimney`, `frame`, `iron`, `brass`, `leather` |
| `travelersrailways:train/steam_locomotive_cab` | `copper`, `frame`, `deck`, `post`, `iron`, `brass`, `leather` |
| `travelersrailways:train/coal_tender` | `oak`, `coal`, `barrel`, `barrel_top`, `frame`, `deck`, `iron`, `brass`, `leather` |
| `travelersrailways:train/cargo_wagon` | `wagon`, `wagon_in`, `barrel`, `barrel_top`, `barrel_bottom`, `frame`, `deck`, `iron`, `leather` |
| `travelersrailways:train/passenger_coach` | `coach`, `roof`, `frame`, `deck`, `post`, `iron`, `brass`, `leather` |

Or build a whole new body in Blockbench (16 pixels long, standing on the rail at y = 0; see the standard models). The
restyle recipes (copper stage, cushion colour) still work on your vehicles; your model decides the rest. A vehicle
whose definition is removed later turns back into the standard one in worlds that have it.

### The Station Board's look

The board's face, frame and chalk tray are the textures in one model file, which a resource pack (or KubeJS's
`assets` folder) can replace: `assets/travelersrailways/models/block/station_board_textures.json`.

```json
{ "parent": "minecraft:block/block",
  "textures": { "board": "minecraft:block/stripped_birch_log", "frame": "minecraft:block/spruce_planks",
                "chalk": "minecraft:block/iron_block", "particle": "minecraft:block/spruce_planks" } }
```

The writing's colours and size are in `assets/travelersrailways/station_board_style.json` (every entry optional;
`size` scales all the writing, 0.5 to 2), so dark writing can go on a light board:

```json
{ "title": "#5A2E0E", "heading": "#3F4A4F", "text": "#2B2118", "coming": "#2F6B1E", "stops": "#3B2F25", "size": 1.0 }
```

`title` is the station's name, `heading` the "Trains" and "Stations" lines, `text` everything else, `coming` trains
stopping at this station, `stops` each train's next stops and their timers. The texture of the board's own slate is
`assets/travelersrailways/textures/block/station_board.png`; the item's chalk marks are
`assets/travelersrailways/textures/item/station_board_written.png`.

### Java API

Other mods can use `dev.travelboy.travelersrailways.api`: `TravelersRailwaysAPI` (the same methods as the binding),
`RailEvents.register(listener)` (the same events as KubeJS), `RailTypes.register(...)` with a `CustomRailBlock` for new
rails. `dev.travelboy.travelersrailways.train.Trains.register(adapter)` makes another mod's linked carts count as one
train, as the Little Logistics and Railcraft Reborn adapters do.

## Building from source

You need Java 17 or newer to run Gradle; the mod is compiled for Java 17. Gradle downloads a matching JDK
automatically if none is installed.

```sh
./gradlew build
```

The mod jar is written to `build/libs/`. `./gradlew runClient` starts a development client with the mod; `./gradlew runClient -PwithCompatMods` also loads Little Logistics, Railcraft Reborn and KubeJS.
`./gradlew runGameTestServer` runs the automated tests (routing, signals, schedules, sign rails, curves, carts riding
curves and slopes, trains, coupling, data files).

### Branches

- `1.21.1`: Minecraft 1.21.1, NeoForge.
- `1.20.1`: Minecraft 1.20.1, Forge.

Both branches carry the same features. Fixes go to both.

## License and credit

Made by Travelboy22. Released under the [MIT License](LICENSE).
