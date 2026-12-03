// Copper rail: 6 copper ingots + 1 stick make 32 (vanilla rail: 6 iron + 1 stick make 16).
ServerEvents.recipes(event => {
  event.shaped('32x kubejs:copper_rail', ['C C', 'CSC', 'C C'], { C: 'minecraft:copper_ingot', S: 'minecraft:stick' })
})
