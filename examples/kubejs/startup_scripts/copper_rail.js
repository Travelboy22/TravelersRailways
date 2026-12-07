// Example: a cheap, slow copper rail that can't take tight curves or steep slopes.
StartupEvents.registry('block', event => {
  event.create('copper_rail', 'travelersrailways:rail')
    .displayName('Copper Rail')
    .railTexture('kubejs:block/copper_rail')
    .cornerTexture('kubejs:block/copper_rail_corner')
    .maxSpeed(0.25)        // blocks per tick (vanilla rail: 0.4)
    .curveMinRadius(12)    // curves no tighter than 12 blocks (default 7)
    .curveMaxSlope(0.25)   // curves climb at most 1 block per 4 (default 0.5)
    .curveCost(0.5)        // curve pieces cost half a rail per block
})
