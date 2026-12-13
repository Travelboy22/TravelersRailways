# KubeJS examples

Copy the `startup_scripts`, `server_scripts` and `assets` folders into your instance's `kubejs` folder and restart
the game. You get:

- **Copper Rail** (`copper_rail.js`): 6 copper ingots and a stick make 32, carts top out at 0.25 blocks per tick,
  curves must be at least 12 blocks wide and climb at most 1 block in 4, and curve pieces cost half a rail per block.
- **Gilded Engine** (`rolling_stock.js`): a steam locomotive with a gold boiler and cab that is faster (0.5 blocks
  per tick) and quicker off the mark. A locomotive and two gold blocks make one.
- **Jungle Coach** (`rolling_stock.js`): a passenger coach with stripped jungle log sides. A coach and a stripped
  jungle log make one.
- **A birch notice board** (`assets/travelersrailways/`): every Station Board gets a birch face, a spruce frame and
  dark ink instead of chalk. Leave this folder out to keep the standard slate boards.

The vehicles' models (`assets/kubejs/models/train/`) take a standard model as their parent and swap some of its
textures; the README's "Your own locomotives, tenders, wagons and coaches" lists the textures of each.
