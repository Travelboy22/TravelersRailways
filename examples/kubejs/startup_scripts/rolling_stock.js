// Your own locomotives and coaches. Each works like the standard vehicle it is based on, with its own item, name
// and look. The models are in assets/kubejs/models/train/: each takes a standard model as its parent and swaps
// some of its textures (a model of your own, made in Blockbench, works too).
StartupEvents.registry('item', event => {
  // a faster locomotive with a gold boiler and cab
  event.create('gilded_engine', 'travelersrailways:rolling_stock')
    .base('steam_locomotive')
    .displayName('Gilded Engine')
    .models('kubejs:train/gilded_engine_front', 'kubejs:train/gilded_engine_cab') // front, then cab
    .topSpeed(0.5)        // blocks per tick (the standard locomotive: the config's rollingStock.topSpeed, 0.4)
    .acceleration(0.006)  // blocks per tick per tick (standard: 0.004)
    .description('A gilded locomotive: quicker off the mark, and faster.')

  // a coach with stripped jungle log sides
  event.create('jungle_coach', 'travelersrailways:rolling_stock')
    .base('passenger_coach')
    .displayName('Jungle Coach')
    .model('kubejs:train/jungle_coach')
})
