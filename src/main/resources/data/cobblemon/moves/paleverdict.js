{
  name: "Pale Verdict",
  num: -493181,
  accuracy: 100,
  basePower: 94,
  category: "Special",
  pp: 10,
  priority: 0,
  flags: { protect: 1, mirror: 1, bypasssub: 1 },
  onModifyMove(move) {
    move.infiltrates = true;
  },
  target: "normal",
  type: "Ghost"
}
