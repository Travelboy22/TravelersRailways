# Traveler's Railways 1.6.28 (Minecraft 1.21.1 NeoForge and 1.20.1 Forge)

## New in 1.6.28

- **New: switches.** Where a curve leaves a line of rails along the way the line runs (hold rails, sneak-right-click a rail in the middle of the line, aim where the branch goes), the line now carries straight on beside the curve, and the rail where the curve starts is a switch: it sends each train with a schedule towards its next stop, like a junction. Carts without a schedule go straight on, and take the curve while the switch is powered. Before, every cart was taken onto the curve. Plain rails can now be laid straight on from a curve's end block through the curve's first blocks, so the line can be laid before or after the curve.
- **Changed (existing worlds)**: a curve already built from a rail in the middle of a line is now a switch. Carts without a schedule go straight on there unless the switch is powered; before, every cart was taken onto the curve. Power the rail where the curve starts (or give the train a schedule) to send carts round it as before.
- **New: branches off a curve (wyes).** Hold rails and sneak-right-click a curve where a branch should leave: the curve is split there into two pieces that keep exactly the shape it had, and new track starts from that point, carrying on along the curve the way you look. The point where it splits is a switch, as above. Only one branch leaves from one spot: a new branch can't start on the rails right next to a split. Signal sections, routing and trains looking ahead for signals and stations all run through switches.
- **Changed**: only one curve on a curve. A curve can carry on from another curve where they meet with no rail block (a branch, a cut end, a diagonal end) only once; after that, lay a rail block before curving again. A curve's own end block is a rail, so a new curve can always start there.
- **Changed**: sneak and left-click a curve to break it whole together with any curve built on from it (a branch, or a curve carried on from a cut or diagonal end). A plain left-click still breaks one section.
- **New**: a Junction Sign can go on the rail block where a switch's curve starts, or on the spot where a branch leaves a curve (use it on the ground right there). Its plate shows the way the switch was last set. Sneak-right-click with an empty hand to take it off.
- **New**: signals give out redstone while a train is in the section ahead: into the block they stand on (strongly, as a lever on it would) and on the side of their post. Rails beside them along the track are not powered.
- **New**: Railcraft Reborn's turnout and wye tracks are junctions for Traveler's Railways: routing, signal sections and trains looking ahead see all their ways, and a train with a schedule has the switch thrown its way just before it gets there. A switch with a Switch Lever, Motor or Router beside it is left to Railcraft.
- **Changed: junctions are easier to build.** A rail laid next to a junction is turned to point into it (unless it is already joined at both ends to other track), and placing a Junction Sign says how many ways lead out, or that only 2 rails lead there. The handbook has a new step-by-step entry, Building a Junction, with pictures, and one on Switches on Curves.
- **Fixed**: where a branch leaves a curve or a line, the two tracks no longer flicker over each other; the branch lies just on top.
- **Fixed**: holding rails, a left-click on a curve dug the ground under it when a broken-out section of another piece lay at that spot. A left-click now always breaks the track still there; right-click with rails still mends a gap.

## New in 1.6.27

- **New**: EMI and JEI show the two special crafting recipes: changing a station sign's, signal's or junction sign's wood with a plank, and restyling a Steam Locomotive (copper boiler) or Passenger Coach (cushion dye, panel wood, shears to take the cushions off). Each is listed as worked examples, with an info page on the signs and on the locomotive and coach. With both viewers installed, EMI shows them once.

## New in 1.6.26

- **New**: modpack makers can add their own locomotives, tenders, wagons and coaches. Each works like the standard vehicle it is based on, with its own item, name and models (a model can take a standard one as its parent and swap its textures); a locomotive can have its own top speed and pull. Define them in a KubeJS startup script (item type `travelersrailways:rolling_stock`) or, without KubeJS, in JSON files in `config/travelersrailways/rolling_stock/`. See the README and `examples/`.
- **New**: the Station Board's look can be changed by a resource pack or KubeJS's assets folder: its face, frame and chalk tray textures are in one model file (`models/block/station_board_textures.json`), and the writing's colours and size in `station_board_style.json`.

## New in 1.6.25

- **New**: the Station Board shows a timer for each of a train's next stops, under the train: how long until it gets to each station on its schedule, counting down every second ("now" while it stands at a stop). A train times each leg and each wait on its runs, so the timers settle once it has been round once; until then they are a guess from the distance. The board's writing is smaller, to fit.

## New in 1.6.24

- **Fixed**: minecarts going round a loop of curves spun a whole turn at one spot each lap. Between ticks the game blends a cart's facing with a plain average, and on the client a cart's facing wraps from 360 back to 0 degrees as it goes round; on a curve (where the cart is turned by its own facing, not the rail) that frame showed it spinning. Carts now turn the short way round between ticks.

## New in 1.6.23

- **Fixed**: a furnace minecart (and the other vanilla minecarts) could flip round where curves meet. Over a rail block the game turns a cart by the rail, not by the way it is going; a curve's end blocks and joints are rail blocks, so a cart riding through one could be drawn half a turn round, or square to a diagonal track. A cart on a curve's end block or joint is now turned by its own heading, and a cart's facing never jumps round.

## New in 1.6.22

- **Fixed**: breaking one section out of a curve broke every cart on the whole curve. Now only carts on that section break; carts elsewhere on the curve stay on it and stop half a cart short of the gap, as at the end of a line.

## New in 1.6.21

- **Fixed**: carts on a curve now keep a cart length behind the cart in front, as on ordinary rails, instead of
  sliding into it. In a crowded train (a furnace cart pushing a long line of minecarts) the carts used to press into
  one spot where the curve met the rails; with Railcraft installed, its rule against crammed carts then blew them
  up, scattering the train and leaving a crater. Now a blocked cart stops and passes its push on to the cart ahead.

## New in 1.6.20

- **Fixed**: in a crowded train of minecarts (a furnace cart pushing a line of them, say), carts fell off where
  plain rails meet a curve, piling up on the ground. A cart nudged slowly, or partly sideways, off a curve's end
  block onto the curve wasn't taken onto it. Any motion onto the curve now counts, however slow, and a cart left
  lying on a curve's track off any rail is put back on the curve.
- **Fixed**: carts on a curve spun round each time they were bumped into going backwards for a moment. A cart on a
  curve is now turned by the track, not by which way it happens to be going, as on ordinary rails.

## New in 1.6.19

- **Fixed**: a furnace minecart on a curve crept along by itself, couldn't be pushed, and ignored coal. It now runs
  as it does on rails: feed it coal and it drives off away from you at furnace-cart speed while the fuel lasts,
  then slows to a stop; without fuel it stands still, and it can be pushed like any cart.
- **Fixed**: carts on a curve didn't bump into anything: they passed through other carts and didn't push players or
  mobs. They now push and are pushed as on rails, so a cart rolling into another one on a curve sets it going.

## New in 1.6.18

- **Fixed**: a minecart put down on a curve appeared where a rail block would have held it and then slid over onto
  the track. It now appears on the track straight away.
- **Fixed**: about half the minecarts put down on a curve stood sideways across it. Every kind of cart now faces
  along the track (vanilla carts and those built on them, Railcraft locomotives, Little Logistics). Carts already
  standing sideways on a curve straighten out when their area loads.
- **Fixed**: holding a minecart, the end block of a curve (a real rail block) didn't take it: the click went to the
  curve next to it. A rail block takes a cart as any rail does.
- **Fixed**: where a curve runs through a joint (two pieces meeting), a minecart couldn't be put down at all.

## New in 1.6.17

- **New**: minecarts and vehicles can be put down anywhere along a curve, not only on its end blocks. Right-click
  the curve holding a minecart (of any kind), a Traveler's Railways locomotive, tender, wagon or coach, or another
  mod's cart: it goes down where you aim, facing the way you look along the track, and rides the curve from there.
  A locomotive put down on a curve drives on round it like any other.

## New in 1.6.16

- **Fixed**: carrying on from a curve that ends diagonally, the preview marked the start as a whole square block,
  as if the new track started from a rail on the block grid. A diagonal end (like a cut end) is now marked where it
  really is: a bar across the track at the end, turned the way the track goes. So is a new curve's end that will
  be diagonal.

## New in 1.6.15

- **Fixed**: aiming at the last rail block of a curve outlined the curve section next to it instead, and a click
  went to that section. Aiming at a rail block now means that rail block.
- **Fixed**: a curve ending diagonally couldn't be carried on from: its end has no rail block to right-click. Holding
  rails, right-click the last bit of track before a diagonal end (or a cut end) to carry on from it, as from the end
  of a plain rail. Sneak-right-clicking anywhere on that curve does the same.

## New in 1.6.14

Minecarts on curves, done properly. Worlds from 1.6.13 load as they are; old curve joints update themselves.

- **Fixed**: riding a minecart on a curve, holding W or S did nothing: the cart stood still. The movement keys now
  push a cart along a curve as they do on ordinary rails, up to a walking pace.
- **Fixed**: near a joint inside a curve or the cut end of a split curve, a minecart could be drawn half off the
  track, as if about to fall off. Those spots were invisible rail blocks, and the game drew passing carts snapped
  to them. They are now Curve Joints, which are not rails: carts are drawn on the curve all the way along.
  Joints in existing worlds turn into Curve Joints by themselves when their chunk loads.
- **Changed**: the end block of a curve with no track beyond it is the end of the line: a minecart rolling out
  that way stops on it instead of running off onto the ground.

## New in 1.6.13

- **Fixed**: a minecart going backwards along a curve (pushed back the way it came, say) dropped off the track at
  each joint between two pieces, such as the joints left by splitting a curve and joining it up again. Going
  forwards it rode on; now it does both ways.
- **Fixed**: at a dead end with no rail block to roll on to (the cut end of a split curve, or a diagonal joint
  with nothing after it), a minecart was pushed off the track onto the ground. It now stops on the end of the
  track, and can be pushed back.

## New in 1.6.12

- **Fixed**: with rails in hand, a right-click while the green (or red) curve preview showed could also put a plain
  rail down as a block wherever the crosshair was, for instance when joining two cut ends again or laying a curve
  with the crosshair a little off. While a preview shows, the right-click is the preview's and nothing else: it
  builds the previewed curve or join (or says why it can't). For a moment after a curve click, a held right-click
  doesn't put rails down either. Rails can still be put down anywhere else, gaps in curves included.

## New in 1.6.11

- **Fixed**: laying a curve to the end of existing track (a curve's loose end, or the open end of a straight line
  of rails) and aiming a little off it built the curve to a new end block right beside it, which looked like a
  stray rail. Aiming near an existing end now ends the curve on it.
- **Fixed**: a curve could be laid to end where another curve's track already runs, putting a rail on top of it.
  That's refused now ("Can't end at ...").
- **Fixed**: a curve's sleepers didn't line up with the rail blocks at its ends. The rail texture on a curve is now
  stretched a hair so it holds a whole number of sleepers, and meets the end blocks' own rails evenly at both ends.

## New in 1.6.10

- **Changed**: curve track can be broken with a train on it, and the train breaks with it instead of being left
  hanging in the air where the track was. That goes for breaking a section or a whole curve, breaking a curve's
  end block, and explosions. A built train drops its blocks, the contents of its chests and its Train Frames; a
  locomotive, tender, wagon or coach drops as its item with its contents; passengers get off. Nothing is lost.
  Before, the curve couldn't be broken while a train was on it. Plain rails under a train are still protected.

## New in 1.6.9

- **Fixed**: a left-click didn't put away the offer to join two cut curve ends ("Right-click to join the two
  ends"). It does now, and the offer stays away until you look somewhere else; looking back at the gap offers
  it again. Left-click still cancels a curve you have started, and the join offer doesn't pop up straight after.
- **Fixed**: the green join preview had the outline of the ground block drawn under it as well; now only the
  preview shows.
- **Fixed**: the invisible block at a curve's cut end (and at a joint inside a curve) could be aimed at, showing a
  floating outline, and broken by accident. The crosshair now goes straight through to the track or the ground.

## New in 1.6.8

Curve clicks that do what you aim at, and messages that fit on the screen. Worlds from 1.6.7 load as they are.

- **Fixed**: holding rails, a click on the ground right beside or under a curve (or a curve's cut end, which has
  no block to see) counted as putting a rail on that ground block: it outlined the ground block and said "A
  curve runs through there". It now counts as a click on the curve, and the curve is outlined.
- **Changed**: sneak-right-clicking anywhere on a half of a split curve carries on from (or joins up) its cut
  end. A plain right-click on a curve with rails says to sneak instead of "A curve runs through there".
- **Changed**: joining the two halves of a split curve is clear to see. Aim at the gap between them holding
  rails (or, having started from one end, aim anywhere near the other) and the joining piece shows in green with
  "Right-click to join the two ends". Cut ends are marked where they really are, not as a whole block, and a
  curve that would point the wrong way isn't drawn as a tangle of lines.
- **Changed**: every message shown above the hotbar is short enough to fit on the screen.

## New in 1.6.7

The two halves of a split curve can be joined again. Worlds from 1.6.6 load as they are.

- **New**: once a curve has been split at a gap (sneak-right-click with rails), its two halves end facing each
  other across the gap. Hold rails and right-click the gap to join them again: the new piece follows the line
  the old track took, and trains run through from end to end once more. It costs rails like any other piece.
- **New**: when laying a new curve, aiming close to the end of a split curve picks that end, so you can also
  join the halves (or run a new curve into either one) by sneak-right-clicking one end and right-clicking the
  other.

## New in 1.6.6

Building on from a curve now leaves the curve exactly as it is. Worlds from 1.6.5 load as they are.

- **Changed**: to build on from a curve, break out a section, then hold rails, sneak and right-click the end of
  the track at the gap. The curve keeps exactly the shape it had: each side simply stops where the gap starts.
  New track starts from that exact spot and carries straight on, as from the end of a plain rail. Before, both
  sides were rebuilt to end in the middle of a block, which bent them out of shape.
- **New**: a curve end made this way has no rail block of its own. To carry on from it later, hold rails, sneak
  and right-click the last bit of track before it.
- **Fixed**: holding rails, sneak-right-clicking a curve anywhere but the one section beside the gap tried to put
  a rail down under it ("A curve runs through there"). Now a click anywhere on a curve with a gap builds on from
  the nearest gap, and on an unbroken curve it says how to build on from it.
- **Removed**: putting a rail down in a gap no longer rebuilds the curve to run into it (added in 1.6.5; it bent
  the curve too). The gap's blocks are still free, so the rail goes down as a plain rail.

## New in 1.6.5

Shorter tooltips, and gaps in curves you can build into. Worlds from 1.6.4 load as they are.

- **Changed**: item tooltips show just the name and "Hold Shift for details". Hold Shift for the full
  description: what a rail can do on curves, what a signal or sign is for, how to use a locomotive, coupler or
  Train Frame. A coach's panels and cushions and a schedule's stops still show without Shift.
- **Changed**: a rail put down in a gap in a curve joins the curve. The track is rebuilt to run into the new
  rail (from both sides, if they can reach it), and you carry on from it with plain rails or a new curve.
  Before, the gap still counted as part of the curve and the rail was refused ("A curve runs through there").
- **Changed**: broken-out sections leave their blocks free, so blocks can go in a gap.
- **Changed**: sneak-right-clicking a gap to build on from it works anywhere on a curve now. New track ends
  are looked for inside the gap first, so no more of the curve is lost, and a short stub near a curve's end
  with no room for an end is taken up and its rails given back. No more "break out another section".
- **Fixed**: holding rails, right-clicking beside a curve to start a new curve from a rail end, or to finish
  one, could also show "A curve runs through there".

## New in 1.6.4

Curves handle more like rail blocks. Worlds from 1.6.3 load as they are.

- **Changed**: breaking a curve section takes time, like breaking a rail block. Hold left-click: cracks show on
  the section, and it breaks as fast as a rail would with what you're holding. Creative still breaks at once.
  Sneak and hold left-click to break the whole curve.
- **Changed**: to build on from a curve, break out a section, then hold rails, sneak and right-click the end
  of the track at the gap (or the gap itself). Each side of the gap gets an end block of its own, and new
  track starts from the end you clicked, just as from the end of a plain rail. Before, this put one end block
  in the gap joining both sides, and you then had to break one side away.
- **Fixed**: that sneak-right-click could put a plain rail down inside the curve instead.
- **Fixed**: blocks, plain rails included, could be placed where a curve runs, clipping into it. Nothing can
  be placed in a block a curve passes through now ("A curve runs through there").

## New in 1.6.3

A multiplayer fix. Worlds from 1.6.2 load as they are.

- **Fixed**: on a server, a passenger who logged out while riding took their coach or car with them: it
  vanished from the middle of the train for everyone else until they logged back in. A passenger who logs out
  now gets off first, so the car stays in its train, and they come back standing beside the track.

## New in 1.6.2

Building on the curve sections from 1.6.1. Worlds from 1.6.1 load as they are.

- **Outline**: the curve section you point at is outlined, as blocks are, so you can see which one a click will
  break or mend. Sneaking outlines the whole piece.
- **Break a whole curve**: sneak and left-click a curve to break the whole piece at once, dropping the rails still in it.
- **Cut and branch off**: sneak and right-click a broken-out section holding that kind of rail. An end block goes in
  the gap and the piece becomes two that meet there. Break away the half you don't want and lay a new curve from
  the end block, in any direction. No rails are made or lost: if the two halves need more than the old piece, the
  rest come from your hand (any still missing are left as gaps beside the new end), and any left over drop.
- **Fixed**: a click on a curve could break the section next to the one under the crosshair (from 1.6.1). And with
  rails in hand, a gap now wins over the section beside it when the crosshair is on the gap.
- **Fixed**: the 1.20.1 Forge build was missing the 1.6.1 messages (laying straight rails, rails under trains,
  packing trains up, mending), which showed as raw text.
- The handbook's Curve Ends entry has a new page on cutting curves.

## New in 1.6.1

Fixes and requests from players. Worlds from 1.6.0 load as they are.

### Fixed

- **Trains stuck on curves**: a train that stopped on a curve piece and then turned round (pressing back, or a
  script) could never move again. The car at the other end became the leader but did not ride the piece, so the
  train thought it was off the rails. The new leader now takes over the ride, and the old one gives it up. This
  also affected trains using Railcraft Reborn alongside.
- **Sideways wheels**: built trains assembled facing north or south drew their wheels and underframe across the
  track. They now run along it, whichever way the train was built. The blocks on the cars are unchanged.

### Built trains that lost their rails

- **Rails under trains can't be broken.** The rail under any car of a Traveler's Railways train, and the end block
  of a curve piece while anything rides it, refuse to break ("A train is standing on this rail").
- **Pack a train up into items**: if a built train can't be taken apart where it stands (off the rails, on a
  curve, not on plain rail, or no room for its blocks), the message now offers to pack it up. Sneak and right-click
  it again within five seconds: every block on it, the contents of its storage and its Train Frames drop as items.
  Java: `TrainAssembly.packUp(level, train, cars, player)`.

### Track

- **Straight runs are plain rails**: laying track with rails in hand along a straight, level line (north/south or
  east/west) with solid ground under every block now places ordinary rail blocks, one per block, instead of one
  long piece. Stations, signals and junctions can go on any of them. Over a gap or on a slope it is still a curve
  piece.
- **Curves in sections**: every curve piece is made of as many sections as the rails it cost. Left-click the track
  to break out one section (one rail drops, trains treat the gap as the end of the line); right-click the gap with
  that kind of rail to put it back. Breaking the last section removes the piece; breaking an end block drops only
  the rails still in the piece. Gaps are saved with the piece (`gaps` in the end block's data).
- The handbook's Laying Curves, Curve Ends and Building a Train entries explain all of this.

## New in 1.6.0: the mod is renamed

**This version does not load old worlds' railway blocks and items.** The mod was called Vanilla Railways up to 1.5.0. It is now **Traveler's Railways**, and its mod id changed from `vanillarailways` to `travelersrailways`. Worlds made with an older version lose every block, item and train of this mod when they are opened with 1.6.0. Start a new world, or remove the railway parts before updating.

What changed for modpack makers (only the names; nothing else changed):

- Every id: blocks, items, the train entity, block entities, recipes, tags, advancements and loot tables now use the namespace `travelersrailways:` instead of `vanillarailways:` (for example `travelersrailways:station_sign`, `travelersrailways:train_car`, `#travelersrailways:guide_catalysts`).
- Data packs: put files under `data/travelersrailways/` (for example `data/travelersrailways/locomotive_fuels/`), and resource packs under `assets/travelersrailways/`.
- Config files: `config/travelersrailways-common.toml` and `config/travelersrailways-client.toml`. Copy your values over from the old `vanillarailways-*.toml` files.
- Commands: `/travelersrailways curve ...`.
- KubeJS: the binding is `TravelersRailways`, the event group is `TravelersRailwaysEvents`, recipe schemas are `event.recipes.travelersrailways.<type>`, and the custom rail block type is `travelersrailways:rail`.
- Java API: the package is `dev.travelboy.travelersrailways.api`, and `VanillaRailwaysAPI` is now `TravelersRailwaysAPI`.
- The Railway Handbook is `travelersrailways:railway_handbook`.

## New in 1.5

### For modpack makers

- **New config options** in `travelersrailways-common.toml`: `routing.freeDetour` (48), `stations.boardRange` (10), `stations.boardRefreshTicks` (40), `rollingStock.couplerReach` (2.6), and the switches `rollingStock.wideCars`, `rollingStock.workBlocks` and `rollingStock.trainNaming` (all true). Off, `wideCars` limits built cars to one block wide and two high.
- **New client config** `travelersrailways-client.toml`: `trains.wheelDetailDistance` (12), `trains.wheelHideDistance` (48) and `trains.smoke` (true).
- **New script settings** for `TravelersRailways.setSetting`: `junctionFreeDetour`, `stationBoardRange`, `stationBoardRefreshTicks` and `couplerReach`.
- **New item tags**: `travelersrailways:boiler/copper`, `boiler/exposed_copper`, `boiler/weathered_copper` and `boiler/oxidized_copper` (blocks that restyle a locomotive's boiler), and `travelersrailways:cushion_removers` (shears and the loader's shears tag; takes the cushions off a coach). These replace hard-coded item lists.
- **KubeJS recipe schemas**: `event.recipes.travelersrailways.crafting_wood_sign(result, ingredients)`, `crafting_shapeless_keep_catalyst(book, ingredients, catalyst)`, `crafting_special_sign_rewood()` and `crafting_special_stock_restyle()`.
- **KubeJS events**: `TravelersRailwaysEvents.trainAssembling` (cancel to stop Train Frames becoming a train; `controls`, `player`, `cars`), `trainCoupling` (cancel to refuse; `first`, `second`, `firstCars`, `secondCars`) and `trainNaming` (`name`, `setName`, cancel). The same hooks are on the Java `RailEvents.Listener`.
- **Binding**: `getTrainName`, `setTrainName` and `getTrainSpeed`.
- KubeJS stays optional. Tested with and without it on both versions.
- The README has a full "For modpack makers" section listing every option, tag, data file, schema, event and binding with example scripts.

### Cleanup

- Fixed the GitHub Actions build: work block menus and furnaces on trains are named classes instead of anonymous subclasses of vanilla classes, which javac rejected on CI. No change in game.
- Removed six old flat item textures that the 3D vehicle and coupler models replaced, and three unused handbook text keys.
- Shortened a few handbook entry titles, and the titles of the sign and signal recipe pages, so they fit the page at GUI scale 3.


## New in 1.4

### Trains brake for what lies beyond a junction

- A train looking ahead for signals, stations and other trains used to stop looking at the first junction, so it ran at full speed towards a red signal just past one. It now looks along the way the junction will send it, and slows down in time. If the signal clears while it is braking, it speeds up again.
- Trains now roll onto the middle of a station or signal rail by themselves and stop there smoothly. Before, they were held as soon as they touched the rail and pulled up to half a block forward in one jump.

### Curves

- **Left-click cancels**: while laying a curve, left-click (on a block or into the air) to cancel it. Sneak and right-click the air still works too.
- **Fixed**: a curve ending on an empty spot made that end out of plain iron rail, whatever rail it was laid with. A copper curve now ends in copper rail. Ends that already exist keep their rail.

### Wider and taller built trains

- A car you build can now be a T: one block on the frame, then up to two rows of three blocks above it, reaching one block out on each side of the track. That is up to seven blocks per car, three wide and three high.
- The side blocks start two blocks above the rail, so they pass over signal posts and station signs. They do not stop at walls, so leave room beside the track.
- Every chest, barrel or other storage block on a car keeps its own items; right-click a block to open just that one. Hoppers still reach all of them.
- Built trains from earlier versions load as before.

### Faster to draw

- Train wheels are drawn with far fewer faces: about a third as many up close, and only 14 to 16 per wheel more than 12 blocks away (they used to have 400 to 1,000 each). A yard of trains now costs a fraction of what it did.
- Faces hidden inside a model (walls meeting at a corner, a floor under a wall) are no longer drawn, and wheels and rods are left out beyond 48 blocks, where they are only a few pixels.
- Fixed flickering (z-fighting) where the buffer beams met the floor, where the axle boxes touched the wheels, on the cargo wagon's iron straps, and wherever two parts of a model shared a face.

### The Railway Handbook

- The handbook now covers every block, item and feature, with a picture page and recipe for each. New entries: At a Glance, Redstone at Stations, Curve Ends, Coupling Trains, Naming Trains, Wide and Tall Cars, Work Blocks and Trains Far Away. Station Signs, Train Schedules (the schedule screen and every wait condition), Station Boards, Junctions (busy platforms), Signals, Curves, Steam Locomotives, Wagons and Coaches and Building a Train were rewritten and expanded.
- The signal tooltips describe the wood strips on the arms instead of the old painted colours.

### Station Boards and train names

- **Station Board**: a framed chalkboard (planks and black dye) that shows the nearest station, the trains on its line and where each is heading (trains coming to this station first, in green, with their distance), and every station on the line. Boards side by side and stacked join into one board, up to three by three; boards built in another shape (an L or a T) are split into neat boards that never overlap.
- **Train names**: use a renamed name tag on any car to name its train. The name shows while you drive and on Station Boards, and is kept when trains are coupled or split.
- Middle-click on the end of a curve now picks the rail it is made of.
- The Steam Locomotive item shows its boiler's copper (plain, exposed, weathered, oxidized) in the inventory and in your hand, and vehicles in hand sit a little higher. A vehicle no longer appears in the standard look for a moment when placed.
- The copper steam pipes now meet the firebox on brass flanges.
- New item looks: the Railway Handbook is a leather-bound handbook (and opens in a brown cover), the Train Schedule is a timetable in a small ring binder, the Coupler is a 3D screw coupling, and the Station Board shows its chalked front in the inventory and in your hand. Station Boards have a chalk ledge along the bottom.

### Work blocks, driving and coupling

- Work blocks on built trains do their job: crafting tables, anvils, smithing tables, grindstones, stonecutters, looms and cartography tables open their screens; furnaces, smokers and blast furnaces keep cooking while the train runs and glow while they burn; cauldrons take and give water and lava (buckets and bottles); composters compost and give bone meal.
- Driving: W drives forwards and S backwards. Pressing against the way the train is moving brakes it, and once it stands it sets off the other way. A and D choose left or right at the next junction.
- Built trains and ready-made vehicles couple in any mix, with the Coupler or by placing a vehicle against a train. Fixed: coupling a vehicle to a one-car train could make the train run away from its engine.
- Fixed: on a train of wide built cars, a click could open a chest or barrel on the car next to the one you were looking at.

### Steam locomotive and built trains

- The locomotive's cab now stands on two pairs of small wheels, each under a rounded copper cover, instead of one pair cutting into the floor. The regulator lever sits on top of the firebox, and a straight copper steam pipe joins each cylinder to the firebox (in the boiler's copper).
- Train Controls are now a driver's stand: a plank platform to stand on, with a control pedestal at the front (regulator lever, brake handle, gauge) and a rail behind the driver. The lever's knob no longer floats.
- The wheels of built trains run just outside the frame, so the blocks on a car no longer cut into them.
- Fixed: on a wide built car, right-clicking empty space opened a chest while right-clicking the chest did nothing. Clicks now go to the block you are looking at.

### Looks

- **Cargo Wagon**: a barrel now stands in the wagon, its lid just above the rim.
- **Locomotive boilers**: craft a Steam Locomotive with an exposed, weathered or oxidized copper block (waxed or not) for a boiler and firebox of that copper. A plain copper block turns it back.
- **Passenger Coach**: craft it with a dye for wool cushions of that colour, with planks for panels, roof and posts of that wood, or with shears for bare wooden benches (the shears stay in the grid).
- **Vehicle items** show the vehicle itself as a small 3D model, in the inventory and in your hand.
- Vehicles keep their look when picked up. The creative tab has the four locomotive boilers. A new handbook entry, Liveries, explains all of this.

## New in 1.3

### Signals of wood and iron

- **Wooden arms**: the semaphore arm is now a board of the signal's own wood, hung from an iron strap with an iron cap on its tip. Posts, caps and ladders use Minecraft's iron instead of dark steel.
- **Inlaid strips**: a strip of another wood near the tip of the arm tells the signal types apart: birch for the Block Signal, bamboo for the Entry Pre-Signal, cherry for the Exit Pre-Signal, bamboo and cherry for the Combo Pre-Signal, warped for the Path Signal, and warped with a birch arrow for the One-Way Path Signal.
- **Recipe change**: the Exit and Combo Pre-Signals now use pink dye instead of green dye, to match their cherry strip.

### Junction signs show the way they are set

- The plate on a Junction Sign now shows which way the junction is set: a black line joins the two tracks it connects. It is drawn as seen from where you stand, so it reads correctly from both sides of the sign. Before, the arrow was the same picture on both faces and pointed the wrong way from behind.

### Steam locomotive

- **Copper and iron**: the boiler is now copper framed with iron bands and rivets, and the chimney is iron.
- **Solid wheels**: every train wheel is now a solid, spoked wheel with depth instead of a flat picture. The thickest part is the iron tyre, then the wooden rim and the hub.
- **Recipe**: a blast furnace between two copper blocks, iron bars for the chimney, four iron ingots and a minecart.
- **Passenger Coach**: varnished wooden panels with iron mouldings instead of yellow paint.

### Rail types in the handbook and tooltips

- **Kinds of Rail**: a new handbook entry lists every rail type in the game, including any a modpack adds, with its smallest curve radius, steepest climb, longest curve piece and top speed.
- **Tooltips**: the same numbers show in the tooltip of every rail item.

### Modpack compatibility

- All recipes now ask for iron ingots and copper blocks by tag (`c:ingots/iron` and `c:storage_blocks/copper` on 1.21.1, `forge:ingots/iron` and `forge:storage_blocks/copper` on 1.20.1), so iron and copper from other mods work. Packs no longer need to rewrite the sign recipes.
- Planks and signs from mods that keep the wood name in a folder, such as TerraFirmaCraft's `tfc:wood/planks/oak`, now give a sign of that wood (oak) instead of spruce. Woods that have no vanilla match still give spruce.

### Handbook

- New entries: Kinds of Rail, Automatic Trains (schedules that wait until the cargo is full or empty) and Signs in Every Wood.
- Updated: the curve preview, signal types and junction plates.

## New in 1.2

### Early-railway trains

The ready-made trains now look like the first steam railways of 1825-1830: Locomotion No. 1, Rocket and the Liverpool and Manchester Railway.

- **Steam Locomotive**: a yellow boiler with a tall chimney, large spoked front wheels driven by inclined cylinders, a copper firebox and an open footplate. The fire glows while it burns.
- **Coal Tender**: a wooden wagon carrying a water barrel and a heap of coal.
- **Cargo Wagon**: a tapered wooden coal wagon with iron straps.
- **Passenger Coach**: an open yellow carriage with two benches and a roof on posts.
- **Turning wheels**: every wheel turns with the distance the train travels, and the locomotive's connecting rods follow its driving wheels.
- **Built trains**: a car built on Train Frames now stands on a wooden underframe with four spoked wheels, and its blocks sit on that deck.

### Signs in every wood

- **Eleven woods**: Station Signs, all six signals and Junction Signs can be made of any of the eleven vanilla woods: oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, bamboo, crimson and warped. The wood sets the post, frame and hood of the sign.
- **Recipes**: a Station Sign takes the wood of the wooden sign it is crafted from. Signals and Junction Signs now use planks instead of a stick (redstone torch + iron ingot + planks; compass + iron ingot + planks) and take the planks' wood. The other signal types keep the wood of the signal they are made from.
- **Changing wood**: craft any sign together with one plank to change its wood.
- **Older signs**: signs from earlier versions, and signs made with other mods' planks, are spruce.
- **New textures**: the enamel plaques, junction plates and semaphore arms have new, more detailed textures. Semaphore signals now stand on wooden posts with an iron cap and a ladder.

### Fixed

- Right-clicking a block on a built train that has no storage of its own (for example a lantern on a barrel) opened the storage of the other block on that car. It now does nothing.

## Fixed in 1.1.2

- A train that had finished its schedule, far from any player, kept its chunks loaded for good. It now lets them unload like any other chunk.
- A scheduled steam locomotive with no fuel left no longer keeps its chunks loaded while it stands still.
- Trains now keep the track further ahead loaded, so fast trains on fast rails never run into an unloaded chunk.

## New in 1.1


Traveler's Railways now has its own trains, for Minecraft 1.21.1 (NeoForge) and 1.20.1 (Forge). Everything from 1.0.0 works as before.

## Trains

Every car is one block long, one block wide and at most two blocks high, so trains fit any track a minecart fits. The front car follows the track with normal minecart rail physics, so stations, signals, junctions and curve pieces all work with it. Every car behind it is placed exactly on the path the front car took, so cars never drift apart, bunch up or come off the rails on corners and curves.

- **Steam Locomotive**: two cars, the boiler and the cab. It burns coal, charcoal or any other furnace fuel, taken first from its firebox (sneak and right-click the cab) and then from any Coal Tender in the train. Without fuel it slowly comes to a stop. It smokes while it runs.
- **Coal Tender**: a fuel store for the locomotive. Hoppers can fill it.
- **Cargo Wagon**: 27 slots, loaded and unloaded by hoppers. Station conditions such as "cargo full" and the station comparator count it.
- **Passenger Coach**: one seat.
- **Coupler**: use it on a car, then on a car of another train, to couple them. Their ends must be at most two rails apart. Sneak and use it on a car to uncouple behind it. A vehicle placed right next to the end of another train couples by itself.

Place a vehicle by holding it and right-clicking a straight rail. It faces the way you look. Hit a car a few times to pick its vehicle up again; anything in it drops.

## Build your own trains

- Use **Train Frames** on plain straight rails in a row, and build up to two blocks high on each frame.
- Put **Train Controls** on one of the frames, facing the way the train should drive, and right-click them. The frames and blocks become a train. Built trains need no fuel.
- A single plain rail between two frames makes two cars coupled with a gap.
- Chests, barrels, hoppers and other storage blocks keep their items. You can open them on the train and hoppers can load them. Stairs and slabs are seats.
- Sneak and right-click a built train with an empty hand to take it apart. It moves to the middle of its rails and turns back into blocks, with all items still in place. This needs plain straight rails with room above them.

## Driving

Right-click a locomotive cab, or the Train Controls of a built train.

- W speeds up, S brakes, and with no key pressed the train keeps its speed.
- Hold S while standing to reverse.
- A and D choose left or right at the next junction; otherwise the train goes straight on.
- Speed, fuel and the next junction are shown above the hotbar.
- Driving pauses the train's schedule until you get out.

## Automatic running

A train with a schedule and an engine drives itself. It looks ahead along the track and brakes in time for:

- its next station (it rolls onto the station rail instead of being stopped dead)
- a signal that would hold it
- another train ahead
- the end of the line

Scheduled trains keep the chunks around them and the track ahead loaded, so they keep running when no player is near, the same way Create trains do. This also works after the world is saved and loaded again. Once a train has finished its schedule, or a steam locomotive runs out of fuel, its chunks unload as normal. This can be turned off in the config.

## Handbook

The Railway Handbook has a new Trains chapter (Rolling Stock, Steam Locomotives, Wagons and Coaches, Driving, Building Your Own Train) and a new task, "Your Own Trains". Train Frames and the Coupler also work as the catalyst for crafting the handbook.

## For modpack makers

New config section `rollingStock` in `config/travelersrailways-common.toml`:

| Key | Default | Meaning |
| --- | --- | --- |
| `topSpeed` | 0.4 | Top speed of trains in blocks per tick (the rail's own top speed also applies) |
| `acceleration` | 0.005 | How fast built trains speed up |
| `steamAcceleration` | 0.004 | How fast steam locomotives speed up |
| `braking` | 0.01 | How fast trains brake |
| `maxBuiltLength` | 32 | Most cars in one built train |
| `loadChunks` | true | Keep chunks around running trains loaded |

Scripts can override the first five with `TravelersRailways.setSetting` (keys `trainTopSpeed`, `trainAcceleration`, `steamAcceleration`, `trainBraking`, `trainMaxLength`).

**Locomotive fuel.** Steam locomotives burn everything that burns in a furnace. Packs and mods can add more (or change how long a fuel lasts in a locomotive) with data files `data/<namespace>/locomotive_fuels/<name>.json`:

```json
{ "values": [ { "item": "tfc:ore/lignite", "burn_time": 1200 }, { "tag": "c:coal", "burn_time": 1600 } ] }
```

Entries for items or tags that don't exist are skipped. Anything in the item tag `travelersrailways:locomotive_fuels` burns for 1600 ticks unless a data file or the furnace says otherwise. TerraFirmaCraft's bituminous coal (1600) and lignite (1200) are included by default.

New recipes (all data files):

- Steam Locomotive: a blast furnace, iron bars, iron ingots and two minecarts.
- Coal Tender: a minecart and iron ingots.
- Cargo Wagon: a minecart, a chest, planks and iron.
- Passenger Coach: a minecart, glass panes, planks and slabs.
- Coupler: a chain, an iron ingot and an iron nugget.
- Train Frame (2): iron ingots and nuggets.
- Train Controls: a lever, redstone, gold nuggets, iron and planks.

The block tag `travelersrailways:not_train_movable` lists blocks that can't ride on a built train (beds, portals and pistons by default). Unbreakable blocks and rails never can.

## Limitations

- Scheduled trains only drive forwards; lines still need a loop or a turning loop at each end. Driven trains can reverse.
- Built trains are assembled and taken apart on plain straight rails.
- Minecarts from other mods can't be coupled to Traveler's Railways trains.
