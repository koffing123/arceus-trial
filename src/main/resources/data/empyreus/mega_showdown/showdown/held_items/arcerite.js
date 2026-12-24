{
  name: "Arcerite",
  spritenum: 577,
  megaStone: { "Arceus": "Arceus-Empyreus" },
  itemUser: ["Arceus"],
  onTakeItem(item, source) {
    return !item.megaStone?.[source.baseSpecies.baseSpecies];
  },
  num: -35101,
  gen: 6,
  isNonstandard: "Past",
}
