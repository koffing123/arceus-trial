{
  onModifyMove(move) {
    if (move && move.category !== 'Status') {
      move.ignoreAbility = true;
    }
  },
  onBasePower(basePower, pokemon, target, move) {
    if (move && move.type === 'Fairy') {
      return this.chainModify([4915, 4096]);
    }
  },
  flags: {breakable: 1},
  name: 'Throne of Heaven',
  rating: 5,
  num: -35113
}
