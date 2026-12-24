{
  name: "Zenith Verdict",
  num: -493172,
  accuracy: 100,
  basePower: 90,
  category: "Special",
  pp: 10,
  priority: 0,
  flags: { protect: 1, mirror: 1 },
  onModifyMove(move, source, target) {
    if (target && target.getStat("def", false, true) < target.getStat("spd", false, true)) {
      move.overrideDefensiveStat = "def";
    }
  },
  target: "normal",
  type: "Psychic"
}
