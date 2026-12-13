// Recipes for the example locomotive and coach: the standard vehicle plus what makes it different.
ServerEvents.recipes(event => {
  event.shapeless('kubejs:gilded_engine', ['travelersrailways:steam_locomotive', 'minecraft:gold_block', 'minecraft:gold_block'])
  event.shapeless('kubejs:jungle_coach', ['travelersrailways:passenger_coach', 'minecraft:stripped_jungle_log'])
})
